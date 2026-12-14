#!/usr/bin/env bash
# Manual Android build (no Gradle): aapt2 + javac + d8 + zipalign + apksigner.
set -euo pipefail
cd "$(dirname "$0")"

JAVA_HOME="$PWD/toolchain/jdk"
SDK="$PWD/toolchain/sdk"
BT="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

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
if [ ! -f nazamulti-release.keystore ]; then
  keytool -genkeypair -keystore nazamulti-release.keystore \
    -alias nazamulti -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass nazamulti -keypass nazamulti \
    -dname "CN=NazaMulti, O=NazaMulti, C=ID"
fi
"$BT/apksigner" sign --ks nazamulti-release.keystore \
  --ks-pass pass:nazamulti --key-pass pass:nazamulti \
  --out dist/AI-Experience-2.3.apk build/aligned.apk
"$BT/apksigner" verify --verbose dist/AI-Experience-2.3.apk | head -5
ls -lh dist/AI-Experience-2.3.apk
"$BT/aapt2" dump badging dist/AI-Experience-2.3.apk | head -8
