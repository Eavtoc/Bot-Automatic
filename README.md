# Bot Kontrol HP

Aplikasi Android untuk mengendalikan HP **sendiri** setelah pemiliknya memberi izin
eksplisit di perangkat. Dibuat untuk Raja (GitHub: Eavtoc).

## Fitur

- **Accessibility Service**: klik (tengah layar / berdasarkan teks), scroll atas-bawah,
  Kembali, Home, Recents, panel notifikasi, dan membaca teks layar.
  Kolom kata sandi **tidak pernah** dibaca; bot tidak mengambil kata sandi/OTP.
- **Membuka aplikasi lain** berdasarkan nama atau nama paket yang dipilih Raja,
  termasuk pemilih dari daftar aplikasi terpasang.
- **Panel tombol melayang (overlay)** yang terlihat jelas dan dapat digeser:
  Kembali, Home, Scroll, dan tombol **OFF** besar.
- **Tombol OFF** di layar utama dan overlay: menghentikan urutan perintah dan
  menutup overlay kapan saja, sehingga Raja dapat memakai HP sendiri.
- **Perencana perintah bahasa Indonesia lokal** (tanpa internet, tanpa API key):
  memahami perintah multi-langkah seperti
  `buka Instagram lalu scroll 3 kali lalu tunggu 2 detik lalu klik Masuk lalu kembali`.
  Rencana selalu ditampilkan dulu; bot hanya jalan setelah Raja menekan
  "Jalankan rencana".
- **Arsitektur agen**: memahami tujuan → membuat rencana → membaca keadaan layar →
  menjalankan langkah satu per satu → memeriksa hasil (mis. aplikasi yang terbuka
  benar-benar berubah) → berhenti dan bertanya bila terhalang.
- **Status izin** ditampilkan di layar utama.
- Ikon aplikasi **tidak disembunyikan**, tidak ada akses jarak jauh tersembunyi,
  dan tidak ada data yang dikirim ke server mana pun pada mode lokal.

## Tentang kecerdasan bot (jujur)

Mode bawaan adalah **perencana lokal berbasis aturan**, bukan model AI setara Muse.
Ia memahami pola perintah yang didukung (buka aplikasi, scroll, klik teks, kembali,
home, recents, notifikasi, tunggu, baca layar) dan urutan multi-langkah, tetapi tidak
memahami bahasa sebebas manusia.

Untuk kecerdasan setara asisten AI, tersedia **konektor model opsional**
(format OpenAI-compatible `/chat/completions`):

1. Di aplikasi, buka "Pengaturan konektor model AI (opsional)".
2. Isi alamat penyedia, **kunci API milik Raja sendiri**, dan nama model.
3. Kunci hanya disimpan di penyimpanan privat aplikasi di HP ini dan hanya dikirim
   ke penyedia yang Raja pilih. Tidak ada kunci di dalam kode/repo ini.
4. Tombol "Tanya model AI" mengirim tujuan Raja + teks layar saat ini ke penyedia
   itu, menerima usulan perintah, lalu menampilkannya sebagai rencana untuk
   disetujui Raja sebelum dijalankan.

Catatan: teks layar yang dikirim ke model dapat berisi isi aplikasi yang sedang
terbuka (selain kolom kata sandi). Aktifkan hanya bila Raja setuju.

## Cara pasang

1. Unduh `bot-kontrol-hp-debug.apk` (hasil build debug) ke HP.
2. Ketuk berkas APK, izinkan "pasang aplikasi tidak dikenal" bila diminta Android,
   lalu pasang. Ini APK debug untuk pemakaian sendiri, bukan dari Play Store.
3. Buka aplikasi **Bot Kontrol HP**.
4. Tekan **"1. Aktifkan Accessibility"** → di Pengaturan, pilih
   **Bot Kontrol HP** → aktifkan → setujui peringatan Android.
   (Pada sebagian HP, aplikasi sideload harus diizinkan dulu:
   Pengaturan aplikasi > Bot Kontrol HP > ⋮ > "Izinkan pengaturan terbatas".)
5. Tekan **"2. Izinkan tombol melayang"** → aktifkan izin tampil di atas aplikasi lain.
6. Tekan **"Tampilkan panel kontrol melayang"** untuk memunculkan panel kontrol,
   atau langsung tulis perintah bahasa Indonesia dan buat rencana.

## Cara mematikan bot

Tekan tombol merah **OFF** di layar utama atau pada panel melayang. Urutan perintah
berhenti, overlay tertutup, dan HP sepenuhnya kembali ke tangan Raja. Untuk mematikan
total, nonaktifkan juga Accessibility di Pengaturan dan/atau hapus aplikasinya.

## Batasan Android

- Accessibility harus diaktifkan manual oleh pemilik HP; aplikasi tidak dapat
  mengaktifkannya sendiri.
- Sebagian aplikasi (perbankan, DRM, layar aman/`FLAG_SECURE`) dapat menolak dibaca
  atau diklik oleh layanan aksesibilitas.
- Gesture klik/scroll meniru sentuhan pada koordinat layar; tata letak aplikasi lain
  yang berubah dapat membuat klik teks gagal — bot akan berhenti dan melapor.
- Panel melayang memerlukan izin "tampil di atas aplikasi lain".
- Android dapat membunuh proses latar; panel memakai foreground service dengan
  notifikasi yang terlihat agar tetap hidup selama Raja mengaktifkannya.
- Bot tidak dapat melewati kunci layar, sidik jari/wajah, CAPTCHA, atau verifikasi
  keamanan aplikasi lain, dan memang tidak dirancang untuk itu.

## Build dari sumber

Butuh JDK 17 dan Android SDK (platform 34, build-tools 34).

```bash
./gradlew assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
```

## Keamanan & privasi

- Tidak ada kredensial/token di repo ini.
- Tidak ada telemetri, iklan, atau pengiriman data pada mode lokal.
- Kunci API opsional milik Raja disimpan hanya di perangkat dan dapat dihapus
  kapan saja dari pengaturan konektor.
