#!/usr/bin/env bash
# Manual Android build (no Gradle): aapt2 + javac + d8 + zipalign + apksigner.
set -euo pipefail
cd "$(dirname "$0")"

# Works locally (toolchain/ next to this script) and in CI
# (JAVA_HOME / ANDROID_HOME provided by the runner).
if [ -d "$PWD/toolchain/jdk" ]; then JAVA_HOME="$PWD/toolchain/jdk"; fi
export JAVA_HOME="${JAVA_HOME:?JAVA_HOME is not set}"
export PATH="$JAVA_HOME/bin:$PATH"
if [ -d "$PWD/toolchain/sdk" ]; then
  SDK="$PWD/toolchain/sdk"
else
  SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?ANDROID_HOME is not set}}"
fi
if [ -d "$SDK/build-tools/35.0.0" ]; then
  BT="$SDK/build-tools/35.0.0"
else
  BT="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)"
  BT="${BT%/}"
fi
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
if [ ! -f "$ANDROID_JAR" ]; then
  ANDROID_JAR="$(ls "$SDK"/platforms/*/android.jar | sort -V | tail -1)"
fi
VERSION="$(grep -o 'android:versionName="[^"]*"' app/AndroidManifest.xml | head -1 | cut -d'"' -f2)"
APK_NAME="AI-Experience-$VERSION.apk"

# WireGuard tunnel library (binary dependency, not stored in git)
if [ ! -f libs/wg/classes.jar ]; then
  echo "== download WireGuard tunnel library =="
  mkdir -p libs/wg
  curl -sL -o libs/wg/tunnel.aar \
    https://repo1.maven.org/maven2/com/wireguard/android/tunnel/1.0.20250531/tunnel-1.0.20250531.aar
  (cd libs/wg && unzip -o -q tunnel.aar)
fi

rm -rf build && mkdir -p build/gen build/classes build/dex dist

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir app/res -o build/res.zip

echo "== aapt2 link =="
"$BT/aapt2" link -I "$ANDROID_JAR" \
  --manifest app/AndroidManifest.xml \
  --min-sdk-version 28 --target-sdk-version 34 \
  --java build/gen \
  -o build/unsigned.apk \
  build/res.zip

echo "== javac =="
find app/src build/gen -name '*.java' > build/sources.txt
javac --release 11 -encoding UTF-8 \
  -classpath "$ANDROID_JAR:libs/wg/classes.jar" \
  -d build/classes @build/sources.txt

echo "== d8 =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 28 --output build/dex \
  $(find build/classes -name '*.class') libs/wg/classes.jar

echo "== package =="
cp build/unsigned.apk build/packaged.apk
(cd build/dex && zip -q ../packaged.apk classes*.dex)
# native WireGuard libraries (stored uncompressed, page-aligned by zipalign -p)
mkdir -p build/native/lib
cp -r libs/wg/jni/* build/native/lib/
(cd build/native && zip -q -0 -r ../packaged.apk lib)

echo "== zipalign + sign =="
"$BT/zipalign" -f -p 4 build/packaged.apk build/aligned.apk
# Signing key: use SIGNING_KEYSTORE_BASE64 secret in CI when provided,
# otherwise generate a local keystore (never commit it).
if [ ! -f nazamulti-release.keystore ] && [ -n "${SIGNING_KEYSTORE_BASE64:-}" ]; then
  echo "$SIGNING_KEYSTORE_BASE64" | base64 -d > nazamulti-release.keystore
fi
KEYSTORE_PASS="${KEYSTORE_PASSWORD:-nazamulti}"
if [ ! -f nazamulti-release.keystore ]; then
  keytool -genkeypair -keystore nazamulti-release.keystore \
    -alias nazamulti -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
    -dname "CN=AI Experience, O=AI Experience, C=ID"
fi
"$BT/apksigner" sign --ks nazamulti-release.keystore \
  --ks-pass "pass:$KEYSTORE_PASS" --key-pass "pass:$KEYSTORE_PASS" \
  --out "dist/$APK_NAME" build/aligned.apk
"$BT/apksigner" verify --verbose "dist/$APK_NAME" | head -5
ls -lh "dist/$APK_NAME"
"$BT/aapt2" dump badging "dist/$APK_NAME" | head -8
