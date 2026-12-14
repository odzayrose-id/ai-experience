# AI Experience 2.4

Aplikasi Android tidak resmi untuk multi-login akun Muse — maks. 9 akun
dengan sesi terisolasi, VPN WireGuard, tab monitor, dan antarmuka 17 bahasa.
Semua akun Muse Anda, satu tempat.

## Cara pasang

1. Unduh `AI-Experience-2.4.apk` ke HP Android (Android 9 / API 28 ke atas).
2. Ketuk berkasnya, izinkan "Pasang aplikasi dari sumber ini" bila diminta.
3. Buka AI Experience. Akun 1 sudah tersedia; ketuk kartu akun untuk membuka
   panelnya, lalu **Buka akun**, kemudian login di halaman muse.ai.
4. Tambah akun lain lewat kartu **Tambah**. Setiap akun login terpisah dan
   tidak saling mengganggu.

Tips: ketuk kartu = panel akun. Tekan lama kartu = langsung buka akun.

## Kenapa multi-login-nya beneran terpisah

Setiap slot akun berjalan di proses Android sendiri (`:acc1` … `:acc9`) dengan
direktori data WebView sendiri. Cookie, penyimpanan, dan sesi login tiap akun
tidak pernah tercampur.

## VPN

Tab **VPN** memakai protokol WireGuard asli (library resmi WireGuard):

1. Dapatkan berkas konfigurasi `.conf` dari penyedia VPN yang mendukung
   WireGuard, atau dari server WireGuard Anda sendiri.
2. Di tab VPN ketuk **Impor konfigurasi** → tempel teksnya atau pilih berkas.
3. Ketuk **Hubungkan VPN**, setujui izin VPN dari Android.

Konfigurasi (yang berisi private key) disimpan terenkripsi dengan kunci
AndroidKeyStore di HP Anda, tidak dikirim ke mana pun.

Tanpa konfigurasi, aplikasi tetap mendeteksi VPN lain yang sedang aktif di HP
dan menampilkan IP publik Anda di tab Monitor/VPN. Aplikasi ini tidak
menyediakan server VPN gratis — VPN tanpa server memang tidak ada; yang
mengaku gratis biasanya menjual data penggunanya.

## Bahasa

Pengaturan → Bahasa. Tersedia: Indonesia, English, Melayu, Español,
Português, Français, Deutsch, Italiano, العربية, हिन्दी, 日本語, 한국어,
简体中文, Русский, Türkçe, Tiếng Việt, ไทย.

Juga ada tema gelap/terang, mode desktop, dan alamat awal bawaan yang bisa
diganti (tiap akun juga bisa punya alamat awal sendiri lewat Ganti nama).

## Catatan login

Halaman akun dibuka di WebView dalam aplikasi. Login dengan email/kode atau
akun Meta umumnya lancar. Login "Lanjutkan dengan Google" kadang ditolak
Google di WebView aplikasi mana pun — itu kebijakan Google, bukan kerusakan
aplikasi. Gunakan cara login lain untuk akun tersebut.

## Build ulang dari source

Butuh JDK 17 + Android SDK (platform 34, build-tools 35) + library WireGuard
`com.wireguard.android:tunnel` versi 1.0.20250531 dari Maven Central.
Unduh berkas `.aar`-nya, ekstrak ke `libs/wg/` (berisi `classes.jar` dan
folder `jni/`), lalu jalankan build. Folder `libs/` tidak ikut di repository
karena isinya biner.

```bash
./build.sh
```

Hasil: `dist/AI-Experience-2.4.apk`.

Kunci penandatangan (`*.keystore`) tidak ikut di repository ini karena
sifatnya privat. `build.sh` akan membuat keystore baru otomatis bila belum
ada. Simpan keystore Anda baik-baik dan jangan dibagikan: update aplikasi
di masa depan harus ditandatangani kunci yang sama agar bisa dipasang
menimpa versi lama tanpa menghapus data.

## Lisensi pihak ketiga

Library WireGuard tunnel: Apache License 2.0, © WireGuard LLC.
