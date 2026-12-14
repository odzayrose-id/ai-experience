## AI Experience v2.3

Aplikasi Android untuk mengelola banyak akun Muse dalam satu tempat, lengkap dengan VPN WireGuard dan antarmuka 17 bahasa.

### Fitur utama

- **Multi-login maks. 9 akun** — setiap akun berjalan di proses Android terpisah dengan data WebView sendiri, sehingga sesi login [muse.ai](https://muse.ai) tiap akun benar-benar terisolasi dan tidak saling mengganggu.
- **Panel akun** — buka akun, ganti nama, atur warna avatar, tandai login, hapus akun, dan hapus data sesi (logout) per akun. Ketuk kartu untuk panel, tekan lama untuk langsung membuka akun. Dilengkapi pencarian akun dan badge untuk akun terakhir dibuka.
- **VPN WireGuard asli** — impor konfigurasi `.conf` dari penyedia/server VPN Anda (tempel teks atau pilih berkas), hubungkan/putuskan, lihat server (endpoint), IP publik, dan statistik unduh/unggah. Konfigurasi yang berisi private key disimpan terenkripsi dengan AndroidKeyStore di perangkat Anda.
- **Tab Monitor** — total akun, akun tertanda login, status VPN, IP publik, latensi muse.ai, pemakaian penyimpanan sesi, dan aktivitas terakhir.
- **17 bahasa antarmuka** — Indonesia, English, Melayu, Español, Português, Français, Deutsch, Italiano, العربية, हिन्दी, 日本語, 한국어, 简体中文, Русский, Türkçe, Tiếng Việt, ไทย.
- **Tema gelap/terang**, mode desktop, dan alamat awal yang bisa diganti per akun maupun bawaan.
- Upload berkas, unduhan, serta izin mikrofon/kamera untuk panggilan suara/video di dalam halaman akun.

### Perbaikan di versi ini

- Memperbaiki crash saat aplikasi dibuka di perangkat HyperOS/MIUI (NullPointerException pada pengaturan status bar).
- Nama package resmi: `com.odzayrose.ai`.
- Penangkap laporan crash bawaan: bila aplikasi berhenti, pembukaan berikutnya menampilkan laporan error yang bisa disalin.

### Cara pasang

1. Unduh `AI-Experience-2.3.apk` dari aset release ini.
2. Ketuk berkasnya di HP Android (Android 9 / API 28 ke atas), izinkan pemasangan dari sumber ini bila diminta.
3. Buka **AI Experience**, ketuk kartu akun, lalu **Buka akun** dan login.
4. Tambah akun lain lewat kartu **Tambah**.

### Catatan

- Login "Lanjutkan dengan Google" kadang ditolak Google di WebView aplikasi mana pun; gunakan login email/kode atau akun Meta.
- VPN membutuhkan berkas konfigurasi WireGuard (`.conf`) dari penyedia/server Anda sendiri; aplikasi ini tidak menyediakan server VPN bawaan. Tanpa konfigurasi, aplikasi tetap mendeteksi VPN lain yang aktif dan menampilkan IP publik Anda.
- Source code tersedia di repository ini. Petunjuk build ada di [README](https://github.com/odzayrose-id/ai-experience#readme).

### Berkas

| Berkas | Ukuran | SHA-256 |
| --- | --- | --- |
| `AI-Experience-2.3.apk` | 14 MB | `7889c0ee42d2c33b9ce9376ed830cba77212cb5439efa408d590c7723fe9ca9d` |
