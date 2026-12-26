-- Fitur pembuatan ulang STEMPERT (tanpa jadwal piket):
-- 1. users.gender ('L'/'P', hanya taruna; mengikuti referensi jenis_kelamin).
-- 2. leave_requests.review_note (reviewed_by/reviewed_at sudah ada sejak 0001).
-- 3. attendance_day_statuses: status harian izin/sakit/alfa, terpisah dari
--    attendance_records agar anti-duplikat masuk/pulang dan kewajiban
--    GPS+selfie tidak berubah. Satu baris per taruna+tanggal.
-- 4. Backfill status harian dari pengajuan izin/sakit yang sudah disetujui
--    sebelum fitur approval ada (hanya bila taruna tidak absen masuk hari itu).
-- Idempoten: aman dijalankan ulang. Tidak menghapus data/tabel lama.
-- school_days (hari sekolah untuk alfa) sudah ada sejak 0001, bawaan
-- Senin-Jumat ARRAY[1,2,3,4,5]; admin dapat menambah Sabtu (6) bila perlu.

BEGIN;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS gender TEXT
        CHECK (gender IS NULL OR gender IN ('L', 'P'));

ALTER TABLE leave_requests
    ADD COLUMN IF NOT EXISTS review_note TEXT;

CREATE TABLE IF NOT EXISTS attendance_day_statuses (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID NOT NULL REFERENCES users (id),
    -- Tanggal sekolah menurut Asia/Jakarta.
    attendance_date  DATE NOT NULL,
    status           TEXT NOT NULL CHECK (status IN ('izin', 'sakit', 'alfa')),
    -- Asal status: persetujuan izin, penandaan alfa, atau koreksi manual.
    source           TEXT NOT NULL DEFAULT 'manual'
                     CHECK (source IN ('leave_approval', 'mark_alpha', 'manual')),
    leave_request_id UUID REFERENCES leave_requests (id),
    note             TEXT,
    created_by       UUID REFERENCES users (id),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, attendance_date)
);

CREATE INDEX IF NOT EXISTS idx_day_status_date
    ON attendance_day_statuses (attendance_date);
CREATE INDEX IF NOT EXISTS idx_day_status_user_date
    ON attendance_day_statuses (user_id, attendance_date DESC);
CREATE INDEX IF NOT EXISTS idx_users_school_role_active
    ON users (school_id, role, is_active);

-- Backfill izin/sakit yang sudah disetujui tetapi belum punya status
-- harian, kecuali taruna ternyata absen masuk pada hari itu.
INSERT INTO attendance_day_statuses
    (user_id, attendance_date, status, source, leave_request_id, note,
     created_by, created_at, updated_at)
SELECT l.user_id, l.leave_date, l.kind, 'leave_approval', l.id, l.reason,
       l.reviewed_by, COALESCE(l.reviewed_at, l.created_at),
       COALESCE(l.reviewed_at, l.created_at)
  FROM leave_requests l
 WHERE l.status = 'disetujui'
   AND NOT EXISTS (
       SELECT 1 FROM attendance_records a
        WHERE a.user_id = l.user_id
          AND a.attendance_date = l.leave_date
          AND a.type = 'masuk'
   )
ON CONFLICT (user_id, attendance_date) DO NOTHING;

COMMIT;
