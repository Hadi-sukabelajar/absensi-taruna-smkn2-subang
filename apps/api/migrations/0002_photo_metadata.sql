-- Metadata foto B2 + indikator lokasi palsu pada catatan absensi.
-- Idempoten: aman dijalankan ulang. photo_key/photo_deleted_at sudah ada
-- sejak 0001; kolom di sini melengkapi yang dibutuhkan adapter Neon/B2.

BEGIN;

ALTER TABLE attendance_records
    ADD COLUMN IF NOT EXISTS photo_content_type TEXT,
    ADD COLUMN IF NOT EXISTS photo_size_bytes INTEGER
        CHECK (photo_size_bytes IS NULL OR photo_size_bytes >= 0),
    ADD COLUMN IF NOT EXISTS photo_sha256 TEXT,
    ADD COLUMN IF NOT EXISTS mock_location BOOLEAN NOT NULL DEFAULT FALSE;

-- Satu berkas foto hanya untuk satu catatan absensi.
CREATE UNIQUE INDEX IF NOT EXISTS idx_attendance_photo_key_unique
    ON attendance_records (photo_key)
    WHERE photo_key IS NOT NULL;

-- Retensi memindai foto lama yang belum dihapus.
CREATE INDEX IF NOT EXISTS idx_attendance_photo_retention_time
    ON attendance_records (recorded_at)
    WHERE photo_key IS NOT NULL AND photo_deleted_at IS NULL;

COMMIT;
