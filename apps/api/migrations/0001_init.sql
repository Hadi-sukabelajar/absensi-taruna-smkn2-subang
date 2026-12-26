-- Migrasi awal aplikasi absensi taruna SMKN 2 Subang (Neon PostgreSQL).
-- Idempoten: aman dijalankan ulang oleh script migrasi. Tidak berisi data pribadi asli
-- dan tidak berisi koordinat palsu: titik sekolah diisi admin kemudian.

BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS schools (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            TEXT NOT NULL,
    latitude        DOUBLE PRECISION CHECK (latitude BETWEEN -90 AND 90),
    longitude       DOUBLE PRECISION CHECK (longitude BETWEEN -180 AND 180),
    timezone        TEXT NOT NULL DEFAULT 'Asia/Jakarta',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS classes (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id       UUID NOT NULL REFERENCES schools (id),
    name            TEXT NOT NULL,
    homeroom_teacher_id UUID,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (school_id, name)
);

CREATE TABLE IF NOT EXISTS users (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id           UUID NOT NULL REFERENCES schools (id),
    -- NIT untuk taruna, NIP/username untuk guru & admin. Unik per sekolah.
    nit                 TEXT NOT NULL,
    name                TEXT NOT NULL,
    role                TEXT NOT NULL CHECK (role IN ('taruna', 'guru', 'admin')),
    class_id            UUID REFERENCES classes (id),
    -- Hash PBKDF2/Argon2id, tidak pernah password teks biasa.
    password_hash       TEXT NOT NULL,
    must_change_password BOOLEAN NOT NULL DEFAULT TRUE,
    is_active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (school_id, nit),
    CHECK (role <> 'taruna' OR class_id IS NOT NULL)
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'classes_homeroom_teacher_fk'
    ) THEN
        ALTER TABLE classes
            ADD CONSTRAINT classes_homeroom_teacher_fk
            FOREIGN KEY (homeroom_teacher_id) REFERENCES users (id);
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS attendance_settings (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id               UUID NOT NULL UNIQUE REFERENCES schools (id),
    check_in_opens_at       TIME NOT NULL DEFAULT '06:10',
    on_time_until           TIME NOT NULL DEFAULT '07:30',
    check_out_opens_at      TIME NOT NULL DEFAULT '15:30',
    radius_meters           INTEGER NOT NULL DEFAULT 150
                            CHECK (radius_meters BETWEEN 25 AND 2000),
    suspicious_accuracy_meters INTEGER NOT NULL DEFAULT 50,
    max_accuracy_meters     INTEGER NOT NULL DEFAULT 100,
    selfie_retention_days   INTEGER NOT NULL DEFAULT 45
                            CHECK (selfie_retention_days BETWEEN 7 AND 730),
    -- Hari sekolah ISO: 1=Senin .. 7=Minggu.
    school_days             INTEGER[] NOT NULL DEFAULT ARRAY[1, 2, 3, 4, 5],
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS attendance_records (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES users (id),
    -- Tanggal sekolah menurut Asia/Jakarta.
    attendance_date     DATE NOT NULL,
    type                TEXT NOT NULL CHECK (type IN ('masuk', 'pulang')),
    recorded_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    latitude            DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude           DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    accuracy_meters     DOUBLE PRECISION NOT NULL CHECK (accuracy_meters >= 0),
    distance_meters     DOUBLE PRECISION NOT NULL CHECK (distance_meters >= 0),
    -- Kunci objek di bucket B2 privat; bukan URL publik.
    photo_key           TEXT,
    photo_deleted_at    TIMESTAMPTZ,
    status              TEXT NOT NULL
                        CHECK (status IN ('tepat_waktu', 'terlambat', 'pulang', 'perlu_verifikasi')),
    is_suspicious       BOOLEAN NOT NULL DEFAULT FALSE,
    suspicious_reasons  TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
    note                TEXT,
    reviewed_by         UUID REFERENCES users (id),
    reviewed_at         TIMESTAMPTZ,
    -- Pencegahan absensi ganda di level database.
    UNIQUE (user_id, attendance_date, type)
);

CREATE TABLE IF NOT EXISTS leave_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users (id),
    leave_date      DATE NOT NULL,
    kind            TEXT NOT NULL CHECK (kind IN ('izin', 'sakit')),
    reason          TEXT NOT NULL,
    evidence_key    TEXT,
    status          TEXT NOT NULL DEFAULT 'menunggu'
                    CHECK (status IN ('menunggu', 'disetujui', 'ditolak')),
    reviewed_by     UUID REFERENCES users (id),
    reviewed_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, leave_date)
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id        UUID NOT NULL REFERENCES users (id),
    action          TEXT NOT NULL,
    object_type     TEXT NOT NULL,
    object_id       TEXT NOT NULL,
    detail          JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_users_school_role ON users (school_id, role);
CREATE INDEX IF NOT EXISTS idx_users_class ON users (class_id);
CREATE INDEX IF NOT EXISTS idx_attendance_date ON attendance_records (attendance_date);
CREATE INDEX IF NOT EXISTS idx_attendance_user_date ON attendance_records (user_id, attendance_date DESC);
CREATE INDEX IF NOT EXISTS idx_attendance_suspicious
    ON attendance_records (attendance_date)
    WHERE is_suspicious;
CREATE INDEX IF NOT EXISTS idx_attendance_photo_retention
    ON attendance_records (attendance_date)
    WHERE photo_key IS NOT NULL AND photo_deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_leave_status_date ON leave_requests (status, leave_date);
CREATE INDEX IF NOT EXISTS idx_audit_actor_time ON audit_logs (actor_id, created_at DESC);

-- Seed konfigurasi SMKN 2 Subang. Koordinat sengaja NULL sampai admin
-- mengisinya dari titik sekolah yang sebenarnya.
INSERT INTO schools (name, latitude, longitude, timezone)
SELECT 'SMKN 2 Subang', NULL, NULL, 'Asia/Jakarta'
WHERE NOT EXISTS (SELECT 1 FROM schools WHERE name = 'SMKN 2 Subang');

INSERT INTO attendance_settings (
    school_id, check_in_opens_at, on_time_until, check_out_opens_at,
    radius_meters, selfie_retention_days
)
SELECT id, '06:10', '07:30', '15:30', 150, 45 FROM schools
WHERE name = 'SMKN 2 Subang'
ON CONFLICT (school_id) DO NOTHING;

COMMIT;
