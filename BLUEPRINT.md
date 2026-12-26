# Blueprint Aplikasi Absensi Sekolah

Status: stack gabungan disetujui King pada 24 Desember 2026.
Platform utama: Android. Metode absensi: GPS + selfie kamera langsung.
Pengguna yang absen: siswa, disebut "taruna" di sekolah King. Istilah "taruna" dipakai di tampilan aplikasi; guru/admin mengawasi lewat dashboard.

## Konfigurasi sekolah

- Nama: SMKN 2 Subang
- Zona waktu: Asia/Jakarta
- Absensi masuk dibuka: 06.10
- Batas tepat waktu: 07.30 (setelah itu status terlambat)
- Absensi pulang dibuka: 15.30
- Radius: belum ditentukan King; nilai awal usulan 150 meter dari titik sekolah, dapat diubah admin
- Titik koordinat sekolah: diisi admin saat penyiapan awal

## Stack final

- Android: Kotlin + Jetpack Compose
- API backend: Cloudflare Workers (TypeScript)
- Database: Neon PostgreSQL
- Penyimpanan selfie: Backblaze B2 (bucket privat; diganti dari Cloudflare R2 pada 25 Des 2026 karena R2 mewajibkan metode pembayaran untuk aktivasi dan King belum punya kartu — B2 10 GB pertama gratis tanpa kartu, API kompatibel S3, egress gratis s.d. 3x data tersimpan dan gratis lewat Cloudflare. Workers + Pages tetap Cloudflare.)
- Dashboard guru/admin: web di Cloudflare Pages
- Email: Resend, ditambah belakangan hanya bila perlu notifikasi/reset password
- Autentikasi: NIT + password, dibuat di backend sendiri (Clerk tidak dipakai)
  - Akun taruna dibuat/diimpor admin; password awal wajib diganti saat login pertama
  - Password disimpan sebagai hash kuat, tidak pernah teks biasa
  - Login dibatasi percobaannya (rate limit) dan sesi/token berumur terbatas
  - Lupa password direset admin/guru, tercatat di audit log

## Alur absensi

1. Pengguna login.
2. Aplikasi meminta izin lokasi dan kamera.
3. Aplikasi mengambil lokasi GPS terbaru beserta akurasinya dan memeriksa indikator lokasi palsu.
4. Pengguna mengambil selfie dari kamera depan langsung; memilih dari galeri tidak disediakan.
5. Foto dikompres di perangkat sebelum diunggah.
6. API memeriksa sesi, peran, jam absensi, jarak ke titik sekolah, radius, akurasi GPS, dan absensi ganda pada hari yang sama.
7. API menyimpan foto ke B2 dan catatan absensi ke Neon dengan waktu server.
8. Aplikasi menampilkan status: hadir, terlambat, pulang tercatat, di luar radius, atau perlu verifikasi guru.

Catatan keamanan: pemeriksaan di aplikasi hanya lapisan pertama. Keputusan akhir radius, jam, dan status selalu dihitung ulang di API. Deteksi fake GPS tidak pernah 100%, jadi catatan mencurigakan ditandai untuk ditinjau guru, bukan diam-diam diterima.

## Data inti

- `schools`: nama, latitude, longitude, radius meter, zona waktu
- `users`: nama, nomor induk (NIT taruna/NIP guru), hash password, peran (taruna/guru/admin), kelas, status aktif, wajib ganti password
- `classes`: nama kelas, wali kelas
- `attendance_settings`: jam masuk, batas terlambat, jam pulang, hari sekolah
- `attendance_records`: pengguna, tanggal, jenis (masuk/pulang), waktu server, latitude, longitude, akurasi, jarak dari sekolah, kunci foto B2, status, tanda mencurigakan
- `leave_requests`: pengguna, tanggal, jenis izin/sakit, keterangan, bukti opsional, status persetujuan, peninjau
- `audit_logs`: aktor, aksi, objek, waktu (untuk perubahan data oleh guru/admin)

## API awal

- `POST /auth/login`
- `GET /me`
- `GET /attendance/today`
- `POST /attendance/check-in` (multipart: selfie + koordinat + akurasi)
- `POST /attendance/check-out` (multipart: selfie + koordinat + akurasi)
- `GET /attendance/history?from=&to=`
- `POST /leave-requests`
- `GET /admin/attendance?date=&class_id=`
- `PATCH /admin/attendance/:id`
- `GET /admin/reports/export?from=&to=&class_id=`
- `GET/PATCH /admin/settings`

## Privasi dan retensi

- Bucket B2 privat; foto tidak memakai URL publik permanen.
- Guru hanya melihat kelas yang menjadi tanggung jawabnya; admin melihat semua.
- Selfie dan koordinat hanya dikumpulkan saat absensi, bukan pelacakan terus-menerus.
- Masa simpan selfie ditetapkan sekolah (bawaan 45 hari menyesuaikan kuota gratis B2 10 GB; perkiraan selfie 100–200 KB, 500 taruna masuk+pulang ±100–200 MB/hari sekolah), setelah itu foto dihapus otomatis dan catatan teks tetap ada.
- Perubahan/koreksi absensi oleh guru/admin masuk audit log.

## Tahap pengerjaan

1. Keputusan produk: nama sekolah, jam masuk/pulang, dan radius. (Pengguna dan login sudah diputuskan: taruna absen dengan NIT + password, guru/admin mengawasi.)
2. Fondasi: struktur repo Android + Workers + dashboard, skema Neon, konfigurasi lingkungan.
3. Autentikasi dan peran.
4. Absensi GPS + selfie ujung ke ujung.
5. Riwayat, izin/sakit, dashboard guru/admin, export laporan.
6. Pengujian di HP asli (GPS di dalam gedung, fake GPS, internet lambat/offline), APK uji, lalu rilis.

## Catatan lingkungan build

Per 24 Desember 2026, VM Muse memiliki Node.js 24 untuk backend/dashboard, tetapi belum memiliki Java/Android SDK untuk membangun APK. APK dibangun setelah JDK + Android SDK dipasang di VM atau lewat Android Studio di komputer King.

## Catatan implementasi fondasi (25 Desember 2026)

- Struktur repo: `apps/android`, `apps/api`, `apps/dashboard`,
  `packages/shared`. Cara jalan & tes ada di `README.md`.
- API fondasi memakai antarmuka `Store`/`PhotoStore` dengan implementasi
  in-memory demo; adapter Neon/R2 belum dipasang dan belum ada deploy.
- Password di-hash PBKDF2-HMAC-SHA256 (WebCrypto), token sesi HMAC
  berumur 12 jam, login dibatasi 5 kegagalan per 10 menit per NIT.
  Secret demo tidak boleh dipakai produksi.
- Aturan akurasi GPS awal: akurasi >100 m ditolak; >50 m atau indikator
  lokasi palsu atau posisi dekat batas radius ditandai mencurigakan dan
  status masuk menjadi `perlu_verifikasi` untuk ditinjau guru.
- Selfie fondasi diterima sebagai metadata JSON agar teruji lokal;
  produksi memakai multipart dari Android ke bucket R2 privat.
- Skema Neon ada di `apps/api/migrations/0001_init.sql` dengan seed
  konfigurasi SMKN 2 Subang; koordinat sekolah tetap NULL sampai admin
  mengisinya.
- Android masih kerangka UI/state; GPS, kamera, dan koneksi API belum
  diimplementasikan, dan APK menunggu JDK/Android SDK.

## Catatan implementasi Android GPS + kamera (25 Desember 2026)

- Android kini terhubung API: login NIT dengan token terenkripsi
  Android Keystore (DataStore), beranda status hari ini, ganti password
  awal, logout, dan pengaturan alamat server lokal.
- GPS asli memakai Fused Location Provider sekali ambil (timeout 15
  detik, cadangan lokasi terakhir ≤2 menit), menampilkan koordinat,
  akurasi, umur lokasi, indikator lokasi palsu, dan pratinjau radius
  bila titik sekolah lokal diisi. Izin lokasi/kamera diminta hanya di
  layar absensi dengan penjelasan Bahasa Indonesia dan jalan ke
  pengaturan bila ditolak permanen/GPS mati.
- Selfie memakai CameraX kamera depan langsung (tanpa galeri),
  orientasi EXIF diperbaiki, diperkecil ke ±1024 px, JPEG kualitas ±80,
  berkas sementara di cache dihapus setelah terkirim/gagal alur.
- Kontrak kirim absensi adalah multipart/form-data (`selfie` JPEG +
  `latitude`, `longitude`, `accuracy_m`, `mock_location`,
  `captured_at`); API memvalidasi JPEG dan batas 2 MB, menyimpan lewat
  `PhotoStore` (demo in-memory hanya metadata ukuran/hash, belum R2),
  dan format JSON lama tetap diterima untuk tes/demo. Tes API kini
  mencakup multipart valid/bukan JPEG/terlalu besar/tanpa berkas.
- Alamat API bawaan emulator `http://10.0.2.2:8787`, dapat diubah di
  aplikasi atau lewat `-PapiBaseUrl=...`; HTTP lokal hanya pada build
  debug, release tetap HTTPS.
- APK belum dibangun di VM (tidak ada JDK/Android SDK) sehingga perilaku
  kamera/GPS di HP asli belum terverifikasi; koordinat sekolah tetap
  belum diisi admin dan belum ada antrean offline.

## Catatan implementasi Neon + R2 (25 Desember 2026)

- Adapter produksi selesai di source, belum deploy dan belum terhubung
  akun asli: `NeonStore` memakai `@neondatabase/serverless` mode HTTP
  dengan query berparameter; anti-duplikat mengandalkan unique
  constraint; `R2PhotoStore` memakai bucket privat
  `absensi-taruna-selfie` dengan kunci acak
  `selfie/<tahun>/<bulan>/<uuid>.jpg`.
- Foto selfie tidak memakai URL publik/bertanda tangan: disajikan hanya
  lewat `GET /admin/attendance/:id/photo` terautentikasi, guru dibatasi
  kelas tanggung jawabnya, header `private, no-store` + `nosniff`.
  Alur absensi: validasi -> unggah foto -> insert; insert gagal
  menghapus kembali foto (tanpa berkas yatim).
- Retensi selfie 90 hari (dapat dikonfigurasi) lewat cron Workers
  harian 02.00 WIB + pemicu manual admin dengan dry-run; catatan teks
  tetap ada, `photo_deleted_at` ditandai.
- Pemilihan mode di entry Workers: produksi bila `DATABASE_URL` +
  binding R2 + `AUTH_SECRET` kuat tersedia; demo in-memory hanya bila
  tidak ada konfigurasi produksi sama sekali dan berlabel di `/health`;
  `APP_ENV=production` atau konfigurasi setengah jadi gagal keras
  `CONFIG_ERROR`, tidak jatuh ke demo. CORS dibatasi origin dashboard
  (`DASHBOARD_ORIGIN`); rate limit login masih per-isolate.
- Perkakas pemasangan lokal: `npm run db:migrate` (idempoten, tercatat
  di `schema_migrations`), `npm run db:create-admin` (menolak bila admin
  sudah ada kecuali `--force`), `npm run db:import-taruna` (CSV
  nit,nama,kelas; password awal acak ke berkas lokal di-gitignore).
  Migrasi `0002_photo_metadata.sql` menambah metadata foto + indikator
  lokasi palsu. Panduan langkah demi langkah ada di README.md.
- Dashboard Pages kini login guru/admin ke API (token sessionStorage),
  tabel dari API, lihat foto, simpan pengaturan/koordinat, export CSV;
  mode demo berlabel tetap ada.
- Tes naik menjadi 27 (pemetaan DB, konflik unik, otorisasi foto,
  konfigurasi gagal keras, retensi, rollback, CORS, R2 fake, splitter
  SQL). Belum terverifikasi: koneksi Neon/R2 asli, deploy, build Android.

## Catatan implementasi ganti R2 -> Backblaze B2 (25 Desember 2026)

- Alasan: King belum punya kartu pembayaran; Cloudflare R2 mewajibkan
  metode pembayaran untuk aktivasi walau kuota gratis. Workers (API) +
  Pages (dashboard) tetap Cloudflare karena gratis tanpa kartu; Neon
  tetap database. Adapter R2 dihapus bersih agar tidak membingungkan.
- `B2PhotoStore` (`apps/api/src/b2-photo-store.ts`): S3-compatible API
  B2 dari Workers lewat fetch + AWS Signature V4 WebCrypto (tanpa SDK),
  alamat virtual-hosted
  `https://<bucket>.s3.<region>.backblazeb2.com/<key>`, region diambil
  dari `B2_ENDPOINT` (atau `B2_REGION`), kredensial Application Key
  biasa yang dibatasi ke bucket privat `absensi-taruna-selfie` (bukan
  master key). Error B2 diteruskan sebagai pesan umum berkode status
  tanpa membocorkan kunci objek/secret.
- Mode produksi kini: `DATABASE_URL` + `AUTH_SECRET` kuat + konfigurasi
  B2 lengkap (`B2_BUCKET`, `B2_KEY_ID`, `B2_APPLICATION_KEY`, dan
  `B2_ENDPOINT`/`B2_REGION`); setengah jadi gagal keras menyebut
  variabel yang kurang. `wrangler.toml` tidak lagi punya binding R2,
  jadi deploy tidak memicu aktivasi R2/kartu.
- Alur tetap: validasi JPEG maks 2 MB -> unggah B2 -> insert Neon;
  insert gagal menghapus foto; foto hanya lewat endpoint terautentikasi
  guru kelasnya/admin; retensi cron menghapus lewat B2 delete.
- Masa simpan bawaan 90 -> 45 hari (kode, seed migrasi, migrasi
  `0003_retention_45_hari.sql` untuk baris yang masih 90, dan
  `SELFIE_RETENTION_DAYS` di wrangler.toml) karena kuota gratis B2
  10 GB; hitungannya dicatat di README dan mudah diubah admin.
- Tes naik menjadi 29: adapter B2 dengan fetch mock (put/get/delete,
  URL+method benar), tanda tangan SigV4 diverifikasi hitungan
  independen node:crypto, error B2 aman, konfigurasi B2 setengah jadi
  dan endpoint/region tidak cocok gagal keras. Belum terverifikasi:
  koneksi B2/Neon asli, deploy, build/GPS/kamera Android.
