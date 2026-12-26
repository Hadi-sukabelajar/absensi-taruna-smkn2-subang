// Adapter produksi Store di atas Neon PostgreSQL.
//
// Memakai driver resmi @neondatabase/serverless mode HTTP (`neon()`),
// yang cocok untuk Cloudflare Workers karena tidak butuh koneksi TCP
// persisten. Semua nilai pengguna dikirim sebagai parameter ($1, $2, ...)
// lewat sql.query(text, params) — tidak pernah diinterpolasi ke string SQL.
//
// Catatan atomisitas: mode HTTP tidak mendukung transaksi interaktif.
// Alur kritis absensi dijaga di app.ts dengan urutan validasi -> unggah
// foto ke B2 -> insert; bila insert gagal (termasuk konflik unik
// duplikat), foto dihapus kembali. Unique constraint database adalah
// penjaga terakhir anti-duplikat.

import { neon } from "@neondatabase/serverless";
import { DEFAULT_SETTINGS } from "../../../packages/shared/src/index.ts";
import {
  DuplicateAttendanceError,
  DuplicateLeaveError,
  DuplicateUserError,
} from "./store.ts";
import type {
  AttendanceRecord,
  AttendanceType,
  AttendanceWithUser,
  AuditLog,
  ClassInfo,
  CreateUserInput,
  DayAttendanceStatus,
  DayStatus,
  DayStatusWithUser,
  Gender,
  LeaveRequest,
  LeaveRequestWithUser,
  LeaveStatus,
  Role,
  SchoolSettings,
  Store,
  UpdateUserInput,
  User,
} from "./types.ts";

/** Eksekutor SQL berparameter; diganti fake saat tes unit. */
export type SqlExecutor = (
  text: string,
  params?: unknown[],
) => Promise<Array<Record<string, unknown>>>;

/** Buat eksekutor dari DATABASE_URL Neon. URL tidak pernah dicetak. */
export function createNeonSql(databaseUrl: string): SqlExecutor {
  const sql = neon(databaseUrl);
  return async (text, params = []) => {
    const rows = await sql.query(text, params as never[]);
    return rows as Array<Record<string, unknown>>;
  };
}

const UUID_RE =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function isUniqueViolation(err: unknown): boolean {
  if (!err || typeof err !== "object") return false;
  const code = (err as { code?: unknown }).code;
  if (code === "23505") return true;
  const message = err instanceof Error ? err.message : String(err);
  return /duplicate key|unique constraint/i.test(message);
}

// --- Pemetaan baris DB -> domain (toleran terhadap format driver) ---

function toNumber(value: unknown): number {
  return typeof value === "number" ? value : Number(value);
}

function toNumberOrNull(value: unknown): number | null {
  return value === null || value === undefined ? null : toNumber(value);
}

function toBool(value: unknown): boolean {
  return value === true || value === "t" || value === "true";
}

function toIso(value: unknown): string {
  if (value instanceof Date) return value.toISOString();
  return new Date(String(value)).toISOString();
}

function toIsoOrNull(value: unknown): string | null {
  return value === null || value === undefined ? null : toIso(value);
}

function toDateString(value: unknown): string {
  if (value instanceof Date) return value.toISOString().slice(0, 10);
  return String(value).slice(0, 10);
}

function toTimeHhMm(value: unknown): string {
  return String(value).slice(0, 5);
}

function toStringArray(value: unknown): string[] {
  if (Array.isArray(value)) return value.map(String);
  if (typeof value === "string" && value.startsWith("{") && value.endsWith("}")) {
    const inner = value.slice(1, -1);
    return inner === "" ? [] : inner.split(",").map((s) => s.replace(/^"|"$/g, ""));
  }
  return [];
}

export function mapUserRow(row: Record<string, unknown>): User {
  return {
    id: String(row.id),
    nit: String(row.nit),
    name: String(row.name),
    role: row.role as User["role"],
    classId: row.class_id ? String(row.class_id) : null,
    className: row.class_name ? String(row.class_name) : null,
    gender:
      row.gender === "L" || row.gender === "P" ? (row.gender as Gender) : null,
    passwordHash: String(row.password_hash),
    mustChangePassword: toBool(row.must_change_password),
    isActive: toBool(row.is_active),
  };
}

export function mapSettingsRow(row: Record<string, unknown>): SchoolSettings {
  return {
    schoolName: String(row.school_name ?? DEFAULT_SETTINGS.schoolName),
    timezone: String(row.timezone ?? DEFAULT_SETTINGS.timezone),
    checkInOpensAt: toTimeHhMm(row.check_in_opens_at),
    onTimeUntil: toTimeHhMm(row.on_time_until),
    checkOutOpensAt: toTimeHhMm(row.check_out_opens_at),
    radiusMeters: toNumber(row.radius_meters),
    schoolLatitude: toNumberOrNull(row.latitude),
    schoolLongitude: toNumberOrNull(row.longitude),
    suspiciousAccuracyMeters: toNumber(row.suspicious_accuracy_meters),
    maxAccuracyMeters: toNumber(row.max_accuracy_meters),
    selfieRetentionDays: toNumber(row.selfie_retention_days),
    schoolDays: toSchoolDays(row.school_days),
  };
}

function toSchoolDays(value: unknown): number[] {
  const raw = Array.isArray(value)
    ? value.map(Number)
    : typeof value === "string" && value.startsWith("{") && value.endsWith("}")
      ? value
          .slice(1, -1)
          .split(",")
          .filter((part) => part !== "")
          .map(Number)
      : [];
  const days = [...new Set(raw.filter((d) => Number.isInteger(d) && d >= 1 && d <= 7))].sort(
    (a, b) => a - b,
  );
  return days.length > 0 ? days : [...DEFAULT_SETTINGS.schoolDays];
}

export function mapAttendanceRow(
  row: Record<string, unknown>,
): AttendanceWithUser {
  return {
    id: String(row.id),
    userId: String(row.user_id),
    date: toDateString(row.attendance_date),
    type: row.type as AttendanceType,
    recordedAt: toIso(row.recorded_at),
    latitude: toNumber(row.latitude),
    longitude: toNumber(row.longitude),
    accuracyMeters: toNumber(row.accuracy_meters),
    distanceMeters: toNumber(row.distance_meters),
    photoKey: row.photo_key ? String(row.photo_key) : null,
    photoContentType: row.photo_content_type ? String(row.photo_content_type) : null,
    photoSizeBytes: toNumberOrNull(row.photo_size_bytes),
    photoSha256: row.photo_sha256 ? String(row.photo_sha256) : null,
    photoDeletedAt: toIsoOrNull(row.photo_deleted_at),
    mockLocation: toBool(row.mock_location),
    status: row.status as AttendanceRecord["status"],
    isSuspicious: toBool(row.is_suspicious),
    suspiciousReasons: toStringArray(row.suspicious_reasons),
    note: row.note ? String(row.note) : null,
    userName: row.user_name ? String(row.user_name) : "(tidak dikenal)",
    nit: row.nit ? String(row.nit) : "",
    classId: row.class_id ? String(row.class_id) : null,
    className: row.class_name ? String(row.class_name) : null,
  };
}

export function mapLeaveRow(row: Record<string, unknown>): LeaveRequestWithUser {
  return {
    id: String(row.id),
    userId: String(row.user_id),
    date: toDateString(row.leave_date),
    kind: row.kind as LeaveRequest["kind"],
    reason: String(row.reason),
    status: row.status as LeaveRequest["status"],
    createdAt: toIso(row.created_at),
    reviewedBy: row.reviewed_by ? String(row.reviewed_by) : null,
    reviewedAt: toIsoOrNull(row.reviewed_at),
    reviewNote: row.review_note ? String(row.review_note) : null,
    userName: row.user_name ? String(row.user_name) : "(tidak dikenal)",
    nit: row.nit ? String(row.nit) : "",
    classId: row.class_id ? String(row.class_id) : null,
    className: row.class_name ? String(row.class_name) : null,
  };
}

export function mapDayStatusRow(row: Record<string, unknown>): DayStatusWithUser {
  return {
    id: String(row.id),
    userId: String(row.user_id),
    date: toDateString(row.attendance_date),
    status: row.status as DayAttendanceStatus,
    source: row.source as DayStatus["source"],
    leaveRequestId: row.leave_request_id ? String(row.leave_request_id) : null,
    note: row.note ? String(row.note) : null,
    createdBy: row.created_by ? String(row.created_by) : null,
    createdAt: toIso(row.created_at),
    updatedAt: toIso(row.updated_at),
    userName: row.user_name ? String(row.user_name) : "(tidak dikenal)",
    nit: row.nit ? String(row.nit) : "",
    classId: row.class_id ? String(row.class_id) : null,
    className: row.class_name ? String(row.class_name) : null,
  };
}

export function mapAuditRow(row: Record<string, unknown>): AuditLog {
  const detail =
    typeof row.detail === "string" ? row.detail : JSON.stringify(row.detail ?? {});
  return {
    id: String(row.id),
    actorId: String(row.actor_id),
    action: String(row.action),
    objectType: String(row.object_type),
    objectId: String(row.object_id),
    detail,
    createdAt: toIso(row.created_at),
  };
}

const USER_COLUMNS = `
  u.id, u.nit, u.name, u.role, u.class_id, c.name AS class_name, u.gender,
  u.password_hash, u.must_change_password, u.is_active`;

const LEAVE_COLUMNS = `
  l.id, l.user_id, l.leave_date, l.kind, l.reason, l.status, l.created_at,
  l.reviewed_by, l.reviewed_at, l.review_note,
  u.name AS user_name, u.nit, u.class_id, c.name AS class_name`;

const DAY_STATUS_COLUMNS = `
  d.id, d.user_id, d.attendance_date, d.status, d.source,
  d.leave_request_id, d.note, d.created_by, d.created_at, d.updated_at,
  u.name AS user_name, u.nit, u.class_id, c.name AS class_name`;

const ATTENDANCE_COLUMNS = `
  a.id, a.user_id, a.attendance_date, a.type, a.recorded_at,
  a.latitude, a.longitude, a.accuracy_meters, a.distance_meters,
  a.photo_key, a.photo_content_type, a.photo_size_bytes, a.photo_sha256,
  a.photo_deleted_at, a.mock_location, a.status, a.is_suspicious,
  a.suspicious_reasons, a.note,
  u.name AS user_name, u.nit, u.class_id, c.name AS class_name`;

export class NeonStore implements Store {
  private schoolIdPromise: Promise<string> | null = null;

  private readonly sql: SqlExecutor;
  private readonly schoolName: string;

  constructor(sql: SqlExecutor, schoolName: string = DEFAULT_SETTINGS.schoolName) {
    this.sql = sql;
    this.schoolName = schoolName;
  }

  private schoolId(): Promise<string> {
    if (!this.schoolIdPromise) {
      this.schoolIdPromise = (async () => {
        const rows = await this.sql(
          "SELECT id FROM schools WHERE name = $1 ORDER BY created_at LIMIT 1",
          [this.schoolName],
        );
        const id = rows[0]?.id;
        if (!id) {
          throw new Error(
            `Sekolah "${this.schoolName}" belum ada di database. ` +
              "Jalankan migrasi dulu (npm run db:migrate).",
          );
        }
        return String(id);
      })();
      // Jangan cache kegagalan selamanya (mis. migrasi baru dijalankan).
      this.schoolIdPromise.catch(() => {
        this.schoolIdPromise = null;
      });
    }
    return this.schoolIdPromise;
  }

  async getSettings(): Promise<SchoolSettings> {
    const schoolId = await this.schoolId();
    const rows = await this.sql(
      `SELECT s.name AS school_name, s.timezone, s.latitude, s.longitude,
              t.check_in_opens_at, t.on_time_until, t.check_out_opens_at,
              t.radius_meters, t.suspicious_accuracy_meters,
              t.max_accuracy_meters, t.selfie_retention_days, t.school_days
         FROM schools s
         JOIN attendance_settings t ON t.school_id = s.id
        WHERE s.id = $1`,
      [schoolId],
    );
    if (!rows[0]) {
      throw new Error(
        "Pengaturan absensi belum ada di database. Jalankan migrasi dulu (npm run db:migrate).",
      );
    }
    return mapSettingsRow(rows[0]);
  }

  async updateSettings(patch: Partial<SchoolSettings>): Promise<SchoolSettings> {
    const schoolId = await this.schoolId();
    // Dua UPDATE berurutan (sekolah + pengaturan). Keduanya idempoten;
    // kegagalan di tengah dapat diulang admin tanpa merusak data.
    const schoolSets: string[] = [];
    const schoolParams: unknown[] = [];
    const addSchool = (column: string, value: unknown) => {
      schoolParams.push(value);
      schoolSets.push(`${column} = $${schoolParams.length}`);
    };
    if (patch.schoolName !== undefined) addSchool("name", patch.schoolName);
    if (patch.timezone !== undefined) addSchool("timezone", patch.timezone);
    if (patch.schoolLatitude !== undefined) addSchool("latitude", patch.schoolLatitude);
    if (patch.schoolLongitude !== undefined) addSchool("longitude", patch.schoolLongitude);
    if (schoolSets.length > 0) {
      schoolParams.push(schoolId);
      await this.sql(
        `UPDATE schools SET ${schoolSets.join(", ")}, updated_at = now()
          WHERE id = $${schoolParams.length}`,
        schoolParams,
      );
    }

    const settingSets: string[] = [];
    const settingParams: unknown[] = [];
    const addSetting = (column: string, value: unknown) => {
      settingParams.push(value);
      settingSets.push(`${column} = $${settingParams.length}`);
    };
    if (patch.checkInOpensAt !== undefined) addSetting("check_in_opens_at", patch.checkInOpensAt);
    if (patch.onTimeUntil !== undefined) addSetting("on_time_until", patch.onTimeUntil);
    if (patch.checkOutOpensAt !== undefined) addSetting("check_out_opens_at", patch.checkOutOpensAt);
    if (patch.radiusMeters !== undefined) addSetting("radius_meters", patch.radiusMeters);
    if (patch.suspiciousAccuracyMeters !== undefined) {
      addSetting("suspicious_accuracy_meters", patch.suspiciousAccuracyMeters);
    }
    if (patch.maxAccuracyMeters !== undefined) {
      addSetting("max_accuracy_meters", patch.maxAccuracyMeters);
    }
    if (patch.selfieRetentionDays !== undefined) {
      addSetting("selfie_retention_days", patch.selfieRetentionDays);
    }
    if (patch.schoolDays !== undefined) addSetting("school_days", patch.schoolDays);
    if (settingSets.length > 0) {
      settingParams.push(schoolId);
      await this.sql(
        `UPDATE attendance_settings SET ${settingSets.join(", ")}, updated_at = now()
          WHERE school_id = $${settingParams.length}`,
        settingParams,
      );
    }
    return this.getSettings();
  }

  async getUserByNit(nit: string): Promise<User | null> {
    const schoolId = await this.schoolId();
    const rows = await this.sql(
      `SELECT ${USER_COLUMNS}
         FROM users u LEFT JOIN classes c ON c.id = u.class_id
        WHERE u.school_id = $1 AND u.nit = $2`,
      [schoolId, nit],
    );
    return rows[0] ? mapUserRow(rows[0]) : null;
  }

  async getUserById(id: string): Promise<User | null> {
    if (!UUID_RE.test(id)) return null;
    const rows = await this.sql(
      `SELECT ${USER_COLUMNS}
         FROM users u LEFT JOIN classes c ON c.id = u.class_id
        WHERE u.id = $1`,
      [id],
    );
    return rows[0] ? mapUserRow(rows[0]) : null;
  }

  async updateUserPassword(
    id: string,
    passwordHash: string,
    mustChangePassword = false,
  ): Promise<void> {
    await this.sql(
      `UPDATE users
          SET password_hash = $1, must_change_password = $2, updated_at = now()
        WHERE id = $3`,
      [passwordHash, mustChangePassword, id],
    );
  }

  private async ensureClassId(className: string): Promise<string> {
    const schoolId = await this.schoolId();
    const rows = await this.sql(
      `INSERT INTO classes (school_id, name) VALUES ($1, $2)
       ON CONFLICT (school_id, name) DO UPDATE SET name = EXCLUDED.name
       RETURNING id`,
      [schoolId, className],
    );
    return String(rows[0]?.id);
  }

  async createUser(input: CreateUserInput): Promise<User> {
    const schoolId = await this.schoolId();
    const className = input.className?.trim() ? input.className.trim() : null;
    const classId = className ? await this.ensureClassId(className) : null;
    try {
      const rows = await this.sql(
        `INSERT INTO users
           (school_id, nit, name, role, class_id, gender, password_hash,
            must_change_password)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
         RETURNING id`,
        [
          schoolId,
          input.nit,
          input.name,
          input.role,
          classId,
          input.role === "taruna" ? (input.gender ?? null) : null,
          input.passwordHash,
          input.mustChangePassword,
        ],
      );
      const created = await this.getUserById(String(rows[0]?.id));
      if (!created) throw new Error("Pengguna baru tidak dapat dibaca kembali.");
      return created;
    } catch (err) {
      if (isUniqueViolation(err)) throw new DuplicateUserError(input.nit);
      throw err;
    }
  }


  async listUsers(filter: {
    role?: Role;
    classId?: string;
    q?: string;
  }): Promise<User[]> {
    const schoolId = await this.schoolId();
    const conditions: string[] = ["u.school_id = $1"];
    const params: unknown[] = [schoolId];
    const add = (condition: (placeholder: string) => string, value: unknown) => {
      params.push(value);
      conditions.push(condition(`$${params.length}`));
    };
    if (filter.role) add((p) => `u.role = ${p}`, filter.role);
    if (filter.classId) {
      if (UUID_RE.test(filter.classId)) add((p) => `u.class_id = ${p}`, filter.classId);
      else add((p) => `c.name = ${p}`, filter.classId);
    }
    const q = filter.q?.trim();
    if (q) {
      params.push(`%${q.replace(/[%_\\]/g, "\\$&")}%`);
      conditions.push(
        `(u.name ILIKE $${params.length} OR u.nit ILIKE $${params.length})`,
      );
    }
    const rows = await this.sql(
      `SELECT ${USER_COLUMNS}
         FROM users u LEFT JOIN classes c ON c.id = u.class_id
        WHERE ${conditions.join(" AND ")}
        ORDER BY u.role ASC, u.name ASC
        LIMIT 5000`,
      params,
    );
    return rows.map(mapUserRow);
  }

  async updateUser(id: string, patch: UpdateUserInput): Promise<User | null> {
    if (!UUID_RE.test(id)) return null;
    const current = await this.getUserById(id);
    if (!current) return null;
    const sets: string[] = [];
    const params: unknown[] = [];
    const add = (column: string, value: unknown) => {
      params.push(value);
      sets.push(`${column} = $${params.length}`);
    };
    if (patch.name !== undefined) add("name", patch.name);
    if (patch.gender !== undefined) {
      add("gender", current.role === "taruna" ? patch.gender : null);
    }
    if (patch.isActive !== undefined) add("is_active", patch.isActive);
    if (patch.className !== undefined) {
      const className = patch.className?.trim() ? patch.className.trim() : null;
      add("class_id", className ? await this.ensureClassId(className) : null);
    }
    if (sets.length === 0) return current;
    params.push(id);
    const rows = await this.sql(
      `UPDATE users SET ${sets.join(", ")}, updated_at = now()
        WHERE id = $${params.length} RETURNING id`,
      params,
    );
    if (!rows[0]) return null;
    return this.getUserById(id);
  }

  async listClasses(): Promise<ClassInfo[]> {
    const schoolId = await this.schoolId();
    const rows = await this.sql(
      `SELECT c.id, c.name,
              COUNT(u.id) FILTER (WHERE u.role = 'taruna' AND u.is_active)
                AS taruna_count
         FROM classes c
         LEFT JOIN users u ON u.class_id = c.id AND u.school_id = c.school_id
        WHERE c.school_id = $1
        GROUP BY c.id, c.name
        ORDER BY c.name ASC`,
      [schoolId],
    );
    return rows.map((row) => ({
      id: String(row.id),
      name: String(row.name),
      tarunaCount: toNumber(row.taruna_count),
    }));
  }

  async listAttendance(filter: {
    userId?: string;
    date?: string;
    from?: string;
    to?: string;
    classId?: string;
  }): Promise<AttendanceWithUser[]> {
    const schoolId = await this.schoolId();
    const conditions: string[] = ["u.school_id = $1"];
    const params: unknown[] = [schoolId];
    const add = (condition: (placeholder: string) => string, value: unknown) => {
      params.push(value);
      conditions.push(condition(`$${params.length}`));
    };
    if (filter.userId) add((p) => `a.user_id = ${p}`, filter.userId);
    if (filter.date) add((p) => `a.attendance_date = ${p}`, filter.date);
    if (filter.from) add((p) => `a.attendance_date >= ${p}`, filter.from);
    if (filter.to) add((p) => `a.attendance_date <= ${p}`, filter.to);
    if (filter.classId) {
      if (UUID_RE.test(filter.classId)) {
        add((p) => `u.class_id = ${p}`, filter.classId);
      } else {
        add((p) => `c.name = ${p}`, filter.classId);
      }
    }
    const rows = await this.sql(
      `SELECT ${ATTENDANCE_COLUMNS}
         FROM attendance_records a
         JOIN users u ON u.id = a.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE ${conditions.join(" AND ")}
        ORDER BY a.recorded_at ASC
        LIMIT 5000`,
      params,
    );
    return rows.map(mapAttendanceRow);
  }

  async getAttendance(
    userId: string,
    date: string,
    type: AttendanceType,
  ): Promise<AttendanceRecord | null> {
    const rows = await this.sql(
      `SELECT ${ATTENDANCE_COLUMNS}
         FROM attendance_records a
         JOIN users u ON u.id = a.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE a.user_id = $1 AND a.attendance_date = $2 AND a.type = $3`,
      [userId, date, type],
    );
    return rows[0] ? mapAttendanceRow(rows[0]) : null;
  }

  async getAttendanceById(id: string): Promise<AttendanceWithUser | null> {
    if (!UUID_RE.test(id)) return null;
    const rows = await this.sql(
      `SELECT ${ATTENDANCE_COLUMNS}
         FROM attendance_records a
         JOIN users u ON u.id = a.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE a.id = $1`,
      [id],
    );
    return rows[0] ? mapAttendanceRow(rows[0]) : null;
  }

  async insertAttendance(record: AttendanceRecord): Promise<AttendanceRecord> {
    try {
      const rows = await this.sql(
        `INSERT INTO attendance_records
           (id, user_id, attendance_date, type, recorded_at, latitude, longitude,
            accuracy_meters, distance_meters, photo_key, photo_content_type,
            photo_size_bytes, photo_sha256, mock_location, status,
            is_suspicious, suspicious_reasons, note)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13,
                 $14, $15, $16, $17, $18)
         RETURNING id`,
        [
          record.id,
          record.userId,
          record.date,
          record.type,
          record.recordedAt,
          record.latitude,
          record.longitude,
          record.accuracyMeters,
          record.distanceMeters,
          record.photoKey,
          record.photoContentType ?? null,
          record.photoSizeBytes ?? null,
          record.photoSha256 ?? null,
          record.mockLocation ?? false,
          record.status,
          record.isSuspicious,
          record.suspiciousReasons,
          record.note,
        ],
      );
      const saved = await this.getAttendanceById(String(rows[0]?.id ?? record.id));
      return saved ?? record;
    } catch (err) {
      if (isUniqueViolation(err)) throw new DuplicateAttendanceError();
      throw err;
    }
  }

  async updateAttendance(
    id: string,
    patch: Partial<Pick<AttendanceRecord, "status" | "note">>,
  ): Promise<AttendanceRecord | null> {
    if (!UUID_RE.test(id)) return null;
    const sets: string[] = [];
    const params: unknown[] = [];
    if (patch.status !== undefined) {
      params.push(patch.status);
      sets.push(`status = $${params.length}`);
    }
    if (patch.note !== undefined) {
      params.push(patch.note);
      sets.push(`note = $${params.length}`);
    }
    if (sets.length === 0) return this.getAttendanceById(id);
    params.push(id);
    const rows = await this.sql(
      `UPDATE attendance_records SET ${sets.join(", ")}
        WHERE id = $${params.length} RETURNING id`,
      params,
    );
    if (!rows[0]) return null;
    return this.getAttendanceById(id);
  }

  async listExpiredPhotos(
    cutoffIso: string,
    limit: number,
  ): Promise<Array<{ id: string; photoKey: string; recordedAt: string }>> {
    const rows = await this.sql(
      `SELECT id, photo_key, recorded_at
         FROM attendance_records
        WHERE photo_key IS NOT NULL
          AND photo_deleted_at IS NULL
          AND recorded_at < $1
        ORDER BY recorded_at ASC
        LIMIT $2`,
      [cutoffIso, limit],
    );
    return rows.map((row) => ({
      id: String(row.id),
      photoKey: String(row.photo_key),
      recordedAt: toIso(row.recorded_at),
    }));
  }

  async markPhotoDeleted(id: string, deletedAtIso: string): Promise<void> {
    await this.sql(
      "UPDATE attendance_records SET photo_deleted_at = $1 WHERE id = $2",
      [deletedAtIso, id],
    );
  }

  async insertLeaveRequest(req: LeaveRequest): Promise<LeaveRequest> {
    try {
      const rows = await this.sql(
        `INSERT INTO leave_requests (id, user_id, leave_date, kind, reason, status, created_at)
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         RETURNING id, user_id, leave_date, kind, reason, status, created_at,
                   reviewed_by, reviewed_at, review_note`,
        [req.id, req.userId, req.date, req.kind, req.reason, req.status, req.createdAt],
      );
      return rows[0] ? mapLeaveRow(rows[0]) : req;
    } catch (err) {
      if (isUniqueViolation(err)) throw new DuplicateLeaveError();
      throw err;
    }
  }

  async listLeaveRequests(userId: string): Promise<LeaveRequest[]> {
    const rows = await this.sql(
      `SELECT ${LEAVE_COLUMNS}
         FROM leave_requests l
         JOIN users u ON u.id = l.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE l.user_id = $1
        ORDER BY l.leave_date DESC`,
      [userId],
    );
    return rows.map(mapLeaveRow);
  }

  async getLeaveRequestById(id: string): Promise<LeaveRequestWithUser | null> {
    if (!UUID_RE.test(id)) return null;
    const rows = await this.sql(
      `SELECT ${LEAVE_COLUMNS}
         FROM leave_requests l
         JOIN users u ON u.id = l.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE l.id = $1`,
      [id],
    );
    return rows[0] ? mapLeaveRow(rows[0]) : null;
  }

  async listAllLeaveRequests(filter: {
    status?: LeaveStatus;
    classId?: string;
    from?: string;
    to?: string;
  }): Promise<LeaveRequestWithUser[]> {
    const schoolId = await this.schoolId();
    const conditions: string[] = ["u.school_id = $1"];
    const params: unknown[] = [schoolId];
    const add = (condition: (placeholder: string) => string, value: unknown) => {
      params.push(value);
      conditions.push(condition(`$${params.length}`));
    };
    if (filter.status) add((p) => `l.status = ${p}`, filter.status);
    if (filter.from) add((p) => `l.leave_date >= ${p}`, filter.from);
    if (filter.to) add((p) => `l.leave_date <= ${p}`, filter.to);
    if (filter.classId) {
      if (UUID_RE.test(filter.classId)) add((p) => `u.class_id = ${p}`, filter.classId);
      else add((p) => `c.name = ${p}`, filter.classId);
    }
    const rows = await this.sql(
      `SELECT ${LEAVE_COLUMNS}
         FROM leave_requests l
         JOIN users u ON u.id = l.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE ${conditions.join(" AND ")}
        ORDER BY CASE WHEN l.status = 'menunggu' THEN 0 ELSE 1 END,
                 l.created_at DESC
        LIMIT 5000`,
      params,
    );
    return rows.map(mapLeaveRow);
  }

  async updateLeaveRequest(
    id: string,
    patch: {
      status: LeaveStatus;
      reviewedBy: string;
      reviewedAt: string;
      reviewNote: string | null;
    },
  ): Promise<LeaveRequest | null> {
    if (!UUID_RE.test(id)) return null;
    const rows = await this.sql(
      `UPDATE leave_requests
          SET status = $1, reviewed_by = $2, reviewed_at = $3, review_note = $4
        WHERE id = $5
        RETURNING id`,
      [patch.status, patch.reviewedBy, patch.reviewedAt, patch.reviewNote, id],
    );
    if (!rows[0]) return null;
    return this.getLeaveRequestById(id);
  }

  async upsertDayStatus(input: {
    userId: string;
    date: string;
    status: DayAttendanceStatus;
    source: DayStatus["source"];
    leaveRequestId?: string | null;
    note?: string | null;
    createdBy?: string | null;
    nowIso: string;
  }): Promise<DayStatus> {
    const rows = await this.sql(
      `INSERT INTO attendance_day_statuses
         (user_id, attendance_date, status, source, leave_request_id, note,
          created_by, created_at, updated_at)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $8)
       ON CONFLICT (user_id, attendance_date) DO UPDATE SET
         status = EXCLUDED.status,
         source = EXCLUDED.source,
         leave_request_id = EXCLUDED.leave_request_id,
         note = EXCLUDED.note,
         created_by = COALESCE(EXCLUDED.created_by, attendance_day_statuses.created_by),
         updated_at = EXCLUDED.updated_at
       RETURNING id`,
      [
        input.userId,
        input.date,
        input.status,
        input.source,
        input.leaveRequestId ?? null,
        input.note ?? null,
        input.createdBy ?? null,
        input.nowIso,
      ],
    );
    const id = String(rows[0]?.id ?? "");
    const found = await this.listDayStatuses({ userId: input.userId, date: input.date });
    const saved = found.find((d) => d.id === id) ?? found[0];
    if (!saved) throw new Error("Status harian baru tidak dapat dibaca kembali.");
    return saved;
  }

  async listDayStatuses(filter: {
    userId?: string;
    date?: string;
    from?: string;
    to?: string;
    classId?: string;
  }): Promise<DayStatusWithUser[]> {
    const schoolId = await this.schoolId();
    const conditions: string[] = ["u.school_id = $1"];
    const params: unknown[] = [schoolId];
    const add = (condition: (placeholder: string) => string, value: unknown) => {
      params.push(value);
      conditions.push(condition(`$${params.length}`));
    };
    if (filter.userId) add((p) => `d.user_id = ${p}`, filter.userId);
    if (filter.date) add((p) => `d.attendance_date = ${p}`, filter.date);
    if (filter.from) add((p) => `d.attendance_date >= ${p}`, filter.from);
    if (filter.to) add((p) => `d.attendance_date <= ${p}`, filter.to);
    if (filter.classId) {
      if (UUID_RE.test(filter.classId)) add((p) => `u.class_id = ${p}`, filter.classId);
      else add((p) => `c.name = ${p}`, filter.classId);
    }
    const rows = await this.sql(
      `SELECT ${DAY_STATUS_COLUMNS}
         FROM attendance_day_statuses d
         JOIN users u ON u.id = d.user_id
         LEFT JOIN classes c ON c.id = u.class_id
        WHERE ${conditions.join(" AND ")}
        ORDER BY d.attendance_date ASC
        LIMIT 10000`,
      params,
    );
    return rows.map(mapDayStatusRow);
  }

  async deleteDayStatus(
    userId: string,
    date: string,
    onlyStatus?: DayAttendanceStatus,
  ): Promise<void> {
    if (onlyStatus) {
      await this.sql(
        `DELETE FROM attendance_day_statuses
          WHERE user_id = $1 AND attendance_date = $2 AND status = $3`,
        [userId, date, onlyStatus],
      );
    } else {
      await this.sql(
        `DELETE FROM attendance_day_statuses
          WHERE user_id = $1 AND attendance_date = $2`,
        [userId, date],
      );
    }
  }

  async insertAuditLog(log: AuditLog): Promise<void> {
    let detail: unknown;
    try {
      detail = JSON.parse(log.detail);
    } catch {
      detail = { message: log.detail };
    }
    await this.sql(
      `INSERT INTO audit_logs (id, actor_id, action, object_type, object_id, detail, created_at)
       VALUES ($1, $2, $3, $4, $5, $6::jsonb, $7)`,
      [
        log.id,
        log.actorId,
        log.action,
        log.objectType,
        log.objectId,
        JSON.stringify(detail),
        log.createdAt,
      ],
    );
  }

  async listAuditLogs(): Promise<AuditLog[]> {
    const rows = await this.sql(
      `SELECT id, actor_id, action, object_type, object_id, detail, created_at
         FROM audit_logs
        ORDER BY created_at DESC
        LIMIT 500`,
    );
    return rows.map(mapAuditRow);
  }
}
