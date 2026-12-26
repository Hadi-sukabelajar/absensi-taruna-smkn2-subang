# Android — Absensi Taruna SMKN 2 Subang

Kotlin + Jetpack Compose. Taruna login dengan NIT + password, lalu absen
masuk/pulang dengan GPS asli + selfie kamera depan langsung. Status akhir
(tepat waktu, terlambat, perlu verifikasi, ditolak) selalu ditentukan
server.

## Yang sudah terhubung

- **Login NIT + password** ke `POST /auth/login`; token sesi dienkripsi
  AES-GCM dengan kunci Android Keystore dan disimpan di DataStore.
  Password tidak disimpan. Password awal yang wajib diganti diarahkan ke
  layar ganti password. Logout menghapus token dan profil lokal.
- **Beranda** memuat `GET /attendance/today`: status masuk/pulang hari
  ini, jam aturan, radius, dan peringatan bila titik koordinat sekolah
  belum diisi admin. Jam Asia/Jakarta ditampilkan dan diperbarui.
- **GPS asli** lewat Fused Location Provider: lokasi terbaru sekali ambil
  (timeout 15 detik), cadangan lokasi terakhir yang berumur ≤2 menit,
  menampilkan koordinat, akurasi, umur lokasi, indikator lokasi palsu
  (`Location.isMock` / `isFromMockProvider`), dan pratinjau dalam/luar
  radius bila titik sekolah lokal diisi di Pengaturan Server. Tidak ada
  pelacakan terus-menerus.
- **Kamera depan asli** lewat CameraX: pratinjau, ambil selfie, pratinjau
  hasil, ambil ulang. Tidak ada pilihan galeri. Foto diperbaiki
  orientasinya (EXIF), diperkecil ke sisi terpanjang ±1024 px, dikompres
  JPEG kualitas ±80, disimpan sementara di cache aplikasi (bukan galeri
  publik), dan dihapus setelah terkirim atau saat meninggalkan layar.
- **Kirim multipart** ke `POST /attendance/check-in` /
  `POST /attendance/check-out` dengan field `selfie` (JPEG),
  `latitude`, `longitude`, `accuracy_m`, `mock_location`, `captured_at`.
  Pesan server ditampilkan apa adanya; kegagalan jaringan dapat dicoba
  lagi dan aplikasi tidak mengklaim absensi tersimpan offline.
- **Izin runtime** lokasi dan kamera diminta hanya di layar absensi,
  dengan penjelasan Bahasa Indonesia, jalan ke Pengaturan Aplikasi bila
  ditolak permanen, dan jalan ke Pengaturan Lokasi bila GPS mati.

## Layar & fitur per peran (v0.3.0)

Navigasi bawah 5 tab sesuai peran; tanpa jadwal piket.

- **Taruna:** Beranda (sapaan, status masuk/pulang hari ini, statistik
  bulan ini hadir/terlambat/izin/sakit/alfa + persentase, pintasan
  absen/izin), Absen (GPS + selfie; info jarak ke titik absen, akurasi,
  koordinat perangkat & titik absen dari `GET /settings/location`,
  tombol Lihat di Peta dan Salin Info Lokasi), Riwayat (per tanggal,
  status berwarna, filter bulan ini/30 hari, statistik ringkas, unduh
  PDF rekap pribadi ke Downloads), Izin (pengajuan izin/sakit + status
  menunggu/disetujui/ditolak), Profil (data akun, ganti password,
  pengaturan server, keluar).
- **Guru/Admin:** Beranda (ringkasan hari ini dari
  `GET /dashboard/summary`: total, hadir, terlambat, izin, sakit, alfa,
  belum absen, izin menunggu), Absensi (daftar per tanggal/kelas, cari,
  lihat foto selfie terautentikasi, koreksi status), Izin (approval
  setujui/tolak + catatan), Rekap (pilih kelas + rentang, tabel per
  taruna, unduh PDF ke Downloads lalu buka/bagikan), Lainnya (Kelola
  Taruna; khusus admin: Kelola Akun guru/admin dan Pengaturan Lokasi
  titik/radius/jam; Profil). Guru hanya melihat kelasnya (server yang
  menegakkan).
- **Kelola taruna/akun:** daftar + cari, tambah (password awal dari
  server ditampilkan sekali, bisa disalin), ubah nama/kelas/jenis
  kelamin/aktif, reset password.
- **Splash** berlogo STEMPERT; sesi tersimpan langsung masuk (profil
  disegarkan lewat `GET /me`), password awal tetap wajib diganti.
- PDF dibuat di Android dengan `android.graphics.pdf.PdfDocument`
  (tanpa library baru) dan disimpan ke Downloads via MediaStore.
- Parsing JSON klien API toleran terhadap variasi nama field
  (camelCase/snake_case) dan bungkus daftar (`items`/`data`/`records`).

## Dependensi (konservatif, sezaman akhir 2024)

AGP 8.7.3, Kotlin 2.0.21, Gradle 8.9, compileSdk/targetSdk 35, minSdk 26.
Compose BOM 2024.12.01, activity-compose 1.9.3, lifecycle 2.8.7,
kotlinx-coroutines-android 1.9.0, Play Services Location 21.3.0,
CameraX 1.4.1 (core/camera2/lifecycle/view), exifinterface 1.3.7,
DataStore Preferences 1.1.1. Klien HTTP memakai `HttpURLConnection`
bawaan agar tidak menambah dependensi jaringan.

## Membuka & menjalankan di Android Studio

1. Buka folder `apps/android` di Android Studio, biarkan Gradle sync
   mengunduh dependensi. Berkas `gradlew`/`gradle-wrapper.jar` dibuat
   Android Studio/Gradle saat project pertama dibuka bila belum ada.
2. API produksi sudah online di
   `https://absensi-taruna-api.absensi-taruna-smkn2-subang.workers.dev`
   dan menjadi alamat bawaan aplikasi. Untuk demo lokal, jalankan
   `npm run demo:api` dari root repo (http://localhost:8787).
3. Atur alamat API bila perlu:
   - **Produksi:** bawaan sudah menunjuk API online, tidak perlu diubah.
   - **Emulator demo lokal:** isi `http://10.0.2.2:8787` di Pengaturan
     Server atau lewat `-PapiBaseUrl=http://10.0.2.2:8787`.
   - **HP asli (uji lokal):** HP dan komputer harus satu Wi-Fi. Buka
     **Pengaturan Server** di aplikasi dan isi
     `http://IP-komputer:8787` (contoh `http://192.168.1.10:8787`).
     HTTP lokal hanya diizinkan pada build **debug**; build release
     tetap HTTPS. Alternatif saat build:
     `./gradlew assembleDebug -PapiBaseUrl=http://192.168.1.10:8787`.
   - **Produksi:** isi alamat HTTPS API online di Pengaturan Server atau
     lewat `-PapiBaseUrl=https://...` saat build.
4. Akun demo lokal (bukan data asli): taruna `2026001` / `demo1234`
   (akan diminta ganti password), taruna `2026002` / `demo1234`,
   guru `guru01`, admin `admin01`.
5. Izinkan lokasi dan kamera saat diminta di layar absensi. Uji di luar
   ruangan agar akurasi GPS baik; akurasi >100 m ditolak server,
   >50 m/indikator lokasi palsu ditandai perlu verifikasi.

Catatan demo: API demo memakai titik sekolah 0,0 agar tidak mengarang
koordinat SMKN 2 Subang, jadi absensi dari lokasi asli akan ditolak
"di luar radius" kecuali `DEMO_COORDINATES` diatur lain di sisi API.
Untuk uji alur penuh di sekolah, admin harus mengisi koordinat asli di
server. Pratinjau radius di HP dapat diisi manual di Pengaturan Server
(latitude/longitude lokal), tetapi keputusan resmi tetap dari server.

## Batasan yang masih ada

- APK belum dibangun/dijalankan di VM Muse (tidak ada JDK/Android SDK);
  kode diverifikasi statis, build pertama dilakukan di Android Studio.
- API produksi (Neon + Backblaze B2) dan dashboard sudah ter-deploy;
  koordinat sekolah -6.548012, 107.735445 dan radius 150 m sudah
  disimpan admin. Koneksi B2 asli terverifikasi setelah selfie pertama
  benar-benar terunggah dan dapat dibuka guru/admin di dashboard.
- Belum ada antrean offline: tanpa internet absensi tidak tersimpan dan
  harus dikirim ulang saat jaringan kembali.
- Belum ada pengenalan wajah/liveness; selfie adalah bukti foto yang
  dapat ditinjau guru, terutama yang ditandai perlu verifikasi.
