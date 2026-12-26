-- Masa simpan selfie bawaan 90 -> 45 hari.
--
-- Alasan: selfie disimpan di Backblaze B2 kuota gratis 10 GB (tanpa
-- kartu), bukan Cloudflare R2. Perkiraan selfie terkompres 100-200 KB;
-- 500 taruna absen masuk+pulang menghasilkan ±100-200 MB per hari
-- sekolah, jadi 10 GB hanya cukup kira-kira 50-100 hari sekolah.
-- Bawaan 45 hari memberi ruang aman; admin dapat mengubahnya lewat
-- pengaturan dashboard atau SELFIE_RETENTION_DAYS di wrangler.toml.
--
-- Hanya baris yang masih memakai bawaan lama (90) yang diubah;
-- nilai lain yang sudah diatur admin tidak disentuh. Idempoten.

BEGIN;

ALTER TABLE attendance_settings
    ALTER COLUMN selfie_retention_days SET DEFAULT 45;

UPDATE attendance_settings
SET selfie_retention_days = 45
WHERE selfie_retention_days = 90;

COMMIT;
