# Aplikasi Absensi Taruna — SMKN 2 Subang

Aplikasi absensi taruna dengan GPS + selfie kamera langsung.
Keputusan produk dan stack ada di [BLUEPRINT.md](BLUEPRINT.md).

- Masuk dibuka **06.10**, batas tepat waktu **07.30**, pulang dibuka **15.30** (Asia/Jakarta)
- Radius awal **150 m** dari titik sekolah, dapat diubah admin
- Login taruna memakai **NIT + password** (autentikasi backend sendiri, tanpa Clerk)
- Keputusan radius/jam/status dihitung ulang di server
- Data produksi: **Neon PostgreSQL**; selfie: **Backblaze B2 bucket privat**
  (bukan Cloudflare R2: R2 mewajibkan metode pembayaran untuk aktivasi,
  B2 memberi 10 GB pertama gratis tanpa kartu; API/dashboard tetap
  Cloudflare Workers + Pages yang gratis tanpa kartu)

## Struktur

```text
apps/
  android/     Kotlin + Jetpack Compose (GPS + kamera asli)
  api/         Cloudflare Workers TypeScript, adapter Neon + B2, migrasi SQL,
               script pemasangan (migrasi/admin/impor taruna)
  dashboard/   Web guru/admin untuk Cloudflare Pages (login ke API)
packages/
  shared/      Konfigurasi & tipe bersama
BLUEPRINT.md   Keputusan produk dan rencana
```

## Peran akun

Ada tiga peran. Role di database ditulis huruf kecil (`admin`, `guru`,
`taruna`), di aplikasi ditampilkan sebagai berikut:

| Peran | Nilai di database | Jangkauan |
| --- | --- | --- |
| **Admin** | `admin` | Semuanya: kelola akun & kelas, rekap, pengaturan, koreksi massal |
| **Wali Kelas** | `guru` | **Satu kelas** yang dipegangnya saja: absensi, koreksi status, persetujuan izin, daftar taruna kelasnya |
| **Taruna** | `taruna` | Data dirinya sendiri: absen masuk/pulang, riwayat, pengajuan izin |

Wali kelas **wajib** menempel pada satu kelas — ditolak (`400 VALIDATION`)
kalau akun `guru` dibuat atau diedit tanpa `className`.

## Menjalankan & menguji lokal (demo, tanpa akun)

Butuh Node.js 24. Dari folder ini:

```bash
npm install
npm test           # 38 tes logika + endpoint + adapter Neon/B2 (fake)
npm run typecheck  # pemeriksaan tipe TypeScript
npm run demo:api       # API demo in-memory di http://localhost:8787
npm run demo:dashboard # dashboard di http://localhost:5173
```

Akun demo lokal (bukan data asli, password semuanya `demo1234`):
taruna `2026001`/`2026002`, guru `guru01`, admin `admin01`.
Di dashboard, isi Alamat API `http://localhost:8787` lalu login guru/admin,
atau klik "Lihat data demo".

Catatan demo: koordinat sekolah demo memakai titik 0,0 agar tidak mengarang
koordinat SMKN 2 Subang. Mode demo jelas berlabel di `GET /health`
(`"mode":"demo"` + peringatan) dan **tidak pernah** dipakai bila
konfigurasi produksi setengah terpasang — API gagal keras
`500 CONFIG_ERROR` supaya data taruna tidak diam-diam masuk memori demo.

Menghubungkan Android ke API demo: emulator memakai bawaan
`http://10.0.2.2:8787`; HP asli memakai `http://IP-komputer:8787` lewat
layar Pengaturan Server di aplikasi (satu Wi-Fi, build debug). Detail di
[apps/android/README.md](apps/android/README.md).

## CI/CD & rilis otomatis (GitHub Actions)

Repo ini terhubung ke
https://github.com/Hadi-sukabelajar/absensi-taruna-smkn2-subang dan menjalankan
[`.github/workflows/ci.yml`](.github/workflows/ci.yml) pada setiap `git push`
ke `main`:

1. **Typecheck + test** — `npm ci`, `npm run typecheck`, `npm test` (38 tes).
2. **Build APK release** — `./gradlew assembleRelease`. Hasilnya bisa diunduh
   dari halaman **Actions → run terbaru → Artifacts**.

Perubahan pada kode API (`apps/api/`, `packages/`, `package.json`,
`tsconfig.json`) juga memicu [`.github/workflows/deploy-api.yml`](.github/workflows/deploy-api.yml):
setelah test lolos, Worker otomatis di-deploy ke Cloudflare. Perubahan
dokumentasi saja (README) tidak menyentuh produksi.

Arti kegagalan di Actions: kode belum layak digabung. Baca log job yang merah
sebelum push ulang.

### Menerbitkan rilis (APK muncul di halaman Releases)

1. Naikkan `versionCode` **dan** `versionName` di
   `apps/android/app/build.gradle.kts`.
2. Commit, beri tag, lalu dorong:

```bash
git commit -am "Rilis 0.3.1"
git tag -a v0.3.1 -m "Rilis 0.3.1"
git push && git push --tags
```

Workflow otomatis membuat GitHub Release berjudul `v0.3.1` dan mengunggah
`app-release.apk`. Unduh dari halaman **Releases**.

### Rahasia diatur di GitHub → Settings → Secrets and variables → Actions

| Secret | Cara mengisi |
| --- | --- |
| `RELEASE_KEYSTORE_B64` | `base64 -w0 apps/android/app/release.keystore` |
| `RELEASE_STORE_PASSWORD` | isi `storePassword` pada `release-credentials.txt` |
| `RELEASE_KEY_ALIAS` | `release` |
| `RELEASE_KEY_PASSWORD` | isi `keyPassword` pada `release-credentials.txt` |
| `CLOUDFLARE_API_TOKEN` | token dari https://dash.cloudflare.com/profile/api-tokens (template `Edit Cloudflare Workers`) |
| `CLOUDFLARE_ACCOUNT_ID` | ID account Cloudflare (halaman Workers → right sidebar, atau `npx wrangler whoami`) |

`release.keystore` dan `release-credentials.txt` **tidak pernah masuk repo**
(keduanya sudah di `.gitignore`); di CI keduanya ditulis ulang dari secret lalu
langsung dipakai untuk build. Jangan sampai hilang — tanpa keduanya, aplikasi
yang sudah terpasang di HP tidak bisa di-update lagi (signature tidak cocok).

### Yang tidak boleh masuk repo

`.env`, `local.properties`, `*.hprof` (bisa ratusan MB), `node_modules/`,
`.wrangler/`, `build/`, `.idea/`. Semuanya sudah dijaga `.gitignore` — jangan
dihapus dari daftar itu.

## Yang sudah berfungsi

- Logika teruji: haversine, radius + akurasi GPS, tanda mencurigakan
  (akurasi rendah, indikator lokasi palsu, dekat batas radius), status
  tepat waktu/terlambat/pulang, pencegahan absensi ganda.
- Endpoint: `GET /health`, `POST /auth/login` (PBKDF2, token HMAC 12 jam,
  rate limit login), `POST /auth/change-password`, `GET /me`,
  `GET /attendance/today`, `POST /attendance/check-in|check-out`
  (multipart selfie JPEG maks 2 MB), `GET /attendance/history`,
  `POST/GET /leave-requests`, area guru/admin `GET /admin/attendance`,
  `PATCH /admin/attendance/:id`, `GET /admin/attendance/:id/photo`,
  `GET/PATCH /admin/settings`, `GET /admin/reports/export`,
  `POST /admin/users`, `POST /admin/users/:nit/reset-password`,
  `POST /admin/maintenance/photo-retention`.
- **Adapter Neon** (`apps/api/src/neon-store.ts`): driver resmi
  `@neondatabase/serverless` mode HTTP, semua query berparameter,
  anti-duplikat mengandalkan unique constraint database, guru hanya
  melihat/mengoreksi/mengunduh foto kelas tanggung jawabnya.
- **Adapter B2** (`apps/api/src/b2-photo-store.ts`): S3-compatible API
  Backblaze B2 dari Workers lewat fetch + Signature V4 WebCrypto (tanpa
  SDK), alamat virtual-hosted
  `https://<bucket>.s3.<region>.backblazeb2.com/<key>`, kunci foto acak
  `selfie/<tahun>/<bulan>/<uuid>.jpg`, bucket privat tanpa URL publik;
  foto hanya di-stream endpoint terautentikasi guru/admin dengan header
  `Cache-Control: private, no-store` + `nosniff`. Insert gagal =
  foto dihapus kembali (tidak ada berkas yatim).
- **Retensi selfie**: cron Workers harian 02.00 WIB menghapus foto
  (lewat B2 delete) yang lebih tua dari masa simpan, catatan teks tetap
  ada. **Bawaan sekarang 45 hari** (sebelumnya 90), menyesuaikan kuota
  gratis B2 10 GB: selfie terkompres diperkirakan 100–200 KB, dan
  500 taruna absen masuk+pulang menghasilkan ±100–200 MB per hari
  sekolah, jadi 10 GB hanya cukup kira-kira 50–100 hari sekolah.
  Ubah lewat `SELFIE_RETENTION_DAYS` di `apps/api/wrangler.toml`
  (menimpa pengaturan sekolah) atau pengaturan retensi di dashboard. Uji manual aman:
  `POST /admin/maintenance/photo-retention` sebagai admin dengan
  `{"dryRun": true}` untuk menghitung kandidat tanpa menghapus.
- **CORS** hanya origin dashboard yang dikonfigurasi
  (`DASHBOARD_ORIGIN`), bukan wildcard. Rate limit login masih
  per-isolate Workers (5 kegagalan/10 menit per NIT); untuk skala
  sekolah ini cukup sebagai lapisan awal, catat sebagai batasan.
- Dashboard Pages: login guru/admin ke API (token di sessionStorage,
  hilang saat tab ditutup; alamat API diingat di localStorage), tabel
  absensi, lihat foto, simpan pengaturan + koordinat sekolah (admin),
  export CSV. Mode demo tetap tersedia dan berlabel.
- Android terhubung API: login NIT (token terenkripsi Keystore), GPS
  asli + indikator lokasi palsu, selfie CameraX tanpa galeri, kirim
  multipart. Lihat [apps/android/README.md](apps/android/README.md).

## Panduan pemasangan produksi (untuk King)

Kode produksi sudah siap pasang; yang belum ada hanya akun/secret/deploy
milik King. **Jangan pernah membagikan `DATABASE_URL`, `AUTH_SECRET`,
`B2_APPLICATION_KEY`, password admin, atau isi `.env`** ke siapa pun,
termasuk screenshot/chat. Secret hanya dipasang lewat
`wrangler secret put` dan file `.env` lokal (sudah di-gitignore).
Tidak ada langkah yang meminta kartu pembayaran: Neon, Backblaze B2
(10 GB pertama), Cloudflare Workers, dan Pages semuanya gratis tanpa
kartu untuk skala ini.

1. **Akun** — buat akun [Neon](https://neon.tech),
   [Cloudflare](https://dash.cloudflare.com), dan
   [Backblaze](https://www.backblaze.com) (B2 Cloud Storage) bila belum
   punya. (Sudah punya? Lanjut langkah 2.)
2. **Project Neon + connection string** — buat project, misalnya
   `absensi-taruna`, region terdekat (mis. Singapore). Ambil connection
   string-nya: buka [console.neon.tech](https://console.neon.tech) ->
   klik project -> tombol **Connect** -> pastikan **Connection pooling**
   aktif -> salin connection string (host mengandung `-pooler`,
   `sslmode=require`). Itu nilai `DATABASE_URL`. Di dalamnya ada
   password database; simpan aman, jangan kirim ke chat.
3. **Bucket B2 privat** — di dashboard Backblaze: **B2 Cloud Storage ->
   Buckets -> Create a Bucket**, nama persis `absensi-taruna-selfie`,
   pilihan **Private**. Jangan buat bucket publik. Setelah jadi, catat
   **endpoint S3** yang tampil di halaman bucket, bentuknya
   `s3.<region>.backblazeb2.com` (mis. `s3.us-west-004.backblazeb2.com`).
4. **Application Key B2** — di Backblaze: **Account -> Application Keys
   -> Add a New Application Key**. Batasi key ini **hanya ke bucket
   `absensi-taruna-selfie`** dengan izin baca+tulis (read and write).
   Jangan pakai master key. Setelah dibuat, `keyID` dan
   `applicationKey` hanya tampil **sekali**; simpan di password manager.
   Itu nilai `B2_KEY_ID` dan `B2_APPLICATION_KEY`.
5. **File `.env` lokal** — dari root repo:
   `cp .env.example .env`, lalu isi `DATABASE_URL` dari langkah 2 dan
   `ADMIN_NIT`/`ADMIN_NAME`/`ADMIN_PASSWORD` (kuat, minimal 10 karakter).
6. **Migrasi database**:
   ```bash
   npm install
   npm run db:migrate
   ```
   Membuat tabel + seed SMKN 2 Subang (koordinat masih kosong, retensi
   selfie bawaan 45 hari). Aman dijalankan ulang.
7. **Admin pertama**:
   ```bash
   npm run db:create-admin
   ```
   Setelah berhasil, hapus `ADMIN_PASSWORD` dari `.env`.
8. **Impor taruna** — siapkan CSV `nit,nama,kelas`
   (contoh: `apps/api/scripts/contoh-taruna.csv`), cek dulu tanpa menulis:
   ```bash
   npm run db:import-taruna -- taruna.csv --dry-run
   npm run db:import-taruna -- taruna.csv
   ```
   Password awal acak ditulis sekali ke `password-awal-taruna.csv`
   (di-gitignore). Bagikan langsung ke taruna, lalu **hapus berkas itu**.
   Akun wali kelas dibuat admin lewat `POST /admin/users` (role `guru` +
   `className`); kelasnya wajib — satu wali kelas menempel pada satu kelas.
9. **Sesuaikan `apps/api/wrangler.toml`** — isi `B2_ENDPOINT` dengan
   endpoint dari langkah 3 (region tanda tangan diambil dari situ) dan
   pastikan `B2_BUCKET = "absensi-taruna-selfie"`. Tidak ada binding R2
   di file ini, jadi deploy tidak memicu aktivasi R2/kartu.
10. **Pasang secret Workers** — buat `AUTH_SECRET` acak minimal 32
    karakter (mis. dari password manager), lalu dari folder `apps/api`:
    ```bash
    npx wrangler login
    npx wrangler secret put DATABASE_URL
    npx wrangler secret put AUTH_SECRET
    npx wrangler secret put B2_KEY_ID
    npx wrangler secret put B2_APPLICATION_KEY
    ```
    Tempel nilainya saat diminta; jangan tulis di file mana pun.
11. **Deploy API**:
    ```bash
    cd apps/api && npx wrangler deploy
    ```
    Catat URL-nya, mis. `https://absensi-taruna-api.<akun>.workers.dev`,
    lalu cek `GET /health` harus menunjukkan `"mode":"production"`.
    Bila `500 CONFIG_ERROR`, pesan error menyebut variabel yang kurang.
12. **Deploy dashboard Pages** — dari root repo:
    ```bash
    npx wrangler pages deploy apps/dashboard --project-name absensi-taruna-dashboard
    ```
    Catat origin-nya, mis. `https://absensi-taruna-dashboard.pages.dev`.
13. **Samakan CORS** — isi `DASHBOARD_ORIGIN` di `apps/api/wrangler.toml`
    dengan origin langkah 12, lalu `npx wrangler deploy` lagi dari
    `apps/api`. (Sampai langkah ini cocok, dashboard belum bisa login
    dari browser — itu disengaja.)
14. **Login dashboard + isi koordinat sekolah** — buka dashboard, isi
    Alamat API dari langkah 11, login admin, ganti password bila diminta,
    lalu di Pengaturan Absensi isi latitude/longitude titik SMKN 2
    Subang dan radius. Tanpa koordinat ini absensi ditolak server.
15. **Arahkan Android ke API produksi** — build release dengan
    `-PapiBaseUrl=https://absensi-taruna-api.<akun>.workers.dev`
    atau isi alamat itu di Pengaturan Server aplikasi (HTTPS).
16. **Uji ujung ke ujung** — login taruna hasil impor (ganti password
    awal), absen masuk pada jamnya di dalam radius, lalu guru kelasnya
    membuka dashboard dan melihat foto; guru kelas lain harus ditolak.
    Uji retensi aman: `POST /admin/maintenance/photo-retention`
    dengan `{"dryRun": true}` sebagai admin.

## Yang belum terverifikasi / batasan

- Koneksi Neon/B2 **asli** dan deploy belum dilakukan (menunggu akun +
  secret King); adapter teruji dengan fake SQL dan fetch mock B2
  (termasuk tanda tangan SigV4), bukan layanan asli.
- APK belum dibangun (VM tanpa JDK/Android SDK); GPS/kamera HP asli
  belum terverifikasi. Belum ada antrean offline di Android.
- Rate limit login per-isolate; token belum bisa dicabut sebelum
  kedaluwarsa 12 jam. Tinjau lagi sebelum dipakai satu sekolah penuh.
- Bukti izin belum diunggah. Dashboard web belum ada halaman kelola
  pengguna/approval izin (keduanya ada di aplikasi Android guru/admin;
  dashboard web tetap untuk pantau absensi, foto, pengaturan, export).

## Pembaruan STEMPERT lengkap (25 Des 2026)

Aplikasi dibuat ulang mengikuti UI/fitur referensi ZIP King (Flutter +
Laravel) di stack kita sendiri (Kotlin Compose + Workers + Neon + B2),
**tanpa jadwal piket** atas permintaan King.

Fitur Android per peran (navigasi bawah 5 tab, splash berlogo):

- Taruna: Beranda (status hari ini + statistik bulan ini), Absen
  GPS+selfie (jarak/akurasi/koordinat/titik absen, Lihat di Peta, Salin
  Info Lokasi), Riwayat + PDF rekap pribadi, Pengajuan Izin, Profil.
- Guru/Admin: Beranda ringkasan hari ini, Absensi per tanggal/kelas
  (lihat foto selfie, koreksi status), Approval Izin, Rekap Kelas +
  PDF, Lainnya (Kelola Taruna; admin juga Kelola Akun + Pengaturan
  Lokasi), Profil.

Endpoint baru API: `GET /attendance/statistics`, `GET
/dashboard/summary`, `GET/PATCH /admin/leave-requests[/:id]`,
`GET/PATCH /admin/users[/:id]`, `GET /admin/classes`,
`GET /admin/reports/class`, `GET /settings/location`,
`POST /admin/maintenance/mark-alpha`. Riwayat kini menggabungkan
status harian izin/sakit/alfa (tabel `attendance_day_statuses`,
migrasi `0004_status_harian_gender_review_izin.sql`, idempoten).
Cron Workers: 17.00 WIB tandai alfa hari ini; 02.00 WIB retensi
selfie + susulan alfa kemarin. Hari sekolah bawaan Senin–Jumat
(`schoolDays`; aktifkan Sabtu lewat `PATCH /admin/settings` hanya
bila sekolah memang masuk Sabtu). Toleransi GPS referensi tidak
diadopsi: radius 150 m tegas, akurasi >100 m ditolak, mock location
ditandai, selfie tetap privat di B2.

Urutan deploy ulang setelah pembaruan ini:

1. Migrasi Neon: `cd apps/api && npm run db:migrate`
   (menjalankan 0004; aman diulang).
2. Deploy API: `npx wrangler deploy` (endpoint + cron baru aktif).
3. Deploy dashboard (tidak wajib berubah; deploy ulang hanya bila
   ingin menyamakan versi): `npx wrangler pages deploy
   ../dashboard --project-name absensi-taruna-dashboard`.
4. Build + pasang APK Android (prompt OpenCode di bawah).

Prompt OpenCode siap salin untuk build + install APK:

```text
Tolong build ulang APK debug aplikasi STEMPERT saya versi lengkap.
Project: ~/TUGAS/OTODIDAK/CODING/absensi-sekolah
ZIP terbaru: ~/Downloads/absensi-taruna-stempert-lengkap.zip
1. Masuk folder project, unzip -o ZIP itu menimpa file lama.
   Kalau ZIP tidak ada di Downloads, berhenti dan beri tahu saya.
2. Build APK debug dari apps/android memakai Gradle/Android SDK
   yang sudah terpasang (build debug sebelumnya berhasil).
3. Error compile perbaiki seperlunya saja. Jangan mengubah logika
   API/GPS/kamera/sesi/alamat API produksi. Jangan sentuh .env,
   jangan tampilkan secret.
4. Bila HP terdeteksi adb, pasang dengan adb install -r.
5. Laporkan: build berhasil/gagal, error yang diperbaiki, path +
   ukuran APK, dan apakah sudah terpasang di HP.
```
