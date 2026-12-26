import type {
  AttendanceStatistics,
  AttendanceStatus,
  AttendanceType,
  DayAttendanceStatus,
  Gender,
  LeaveKind,
  LeaveStatus,
  Role,
  SchoolSettings,
} from "../../../packages/shared/src/index.ts";

export type {
  AttendanceStatistics,
  AttendanceStatus,
  AttendanceType,
  DayAttendanceStatus,
  Gender,
  LeaveKind,
  LeaveStatus,
  Role,
  SchoolSettings,
};

export interface User {
  id: string;
  /** NIT untuk taruna, NIP/username untuk guru & admin. Unik. */
  nit: string;
  name: string;
  role: Role;
  classId: string | null;
  className: string | null;
  /** Jenis kelamin taruna ('L' | 'P'); null untuk guru/admin atau belum diisi. */
  gender: Gender | null;
  passwordHash: string;
  mustChangePassword: boolean;
  isActive: boolean;
}

export interface AttendanceRecord {
  id: string;
  userId: string;
  /** Tanggal sekolah (Asia/Jakarta), format YYYY-MM-DD. */
  date: string;
  type: AttendanceType;
  /** Waktu server saat catatan dibuat, ISO 8601 UTC. */
  recordedAt: string;
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  distanceMeters: number;
  /** Kunci objek foto di B2 (bucket privat), bukan URL publik. */
  photoKey: string | null;
  photoContentType?: string | null;
  photoSizeBytes?: number | null;
  photoSha256?: string | null;
  /** Terisi bila foto sudah dihapus retensi; catatan teks tetap ada. */
  photoDeletedAt?: string | null;
  mockLocation?: boolean;
  status: AttendanceStatus;
  isSuspicious: boolean;
  suspiciousReasons: string[];
  note: string | null;
}

export interface LeaveRequest {
  id: string;
  userId: string;
  date: string;
  kind: LeaveKind;
  reason: string;
  status: LeaveStatus;
  createdAt: string;
  /** Guru/admin yang menyetujui/menolak; null selama masih menunggu. */
  reviewedBy: string | null;
  reviewedAt: string | null;
  reviewNote: string | null;
}

/**
 * Status harian taruna yang tidak absen masuk (izin/sakit/alfa).
 * Terpisah dari attendance_records agar aturan anti-duplikat masuk/pulang
 * dan kewajiban GPS+selfie tidak berubah. Satu baris per taruna+tanggal.
 */
export interface DayStatus {
  id: string;
  userId: string;
  date: string;
  status: DayAttendanceStatus;
  /** Asal status: persetujuan izin, penandaan alfa, atau koreksi manual. */
  source: "leave_approval" | "mark_alpha" | "manual";
  leaveRequestId: string | null;
  note: string | null;
  createdBy: string | null;
  createdAt: string;
  updatedAt: string;
}

/** Catatan absensi beserta identitas taruna untuk dashboard/laporan. */
export type AttendanceWithUser = AttendanceRecord & {
  userName: string;
  nit: string;
  classId: string | null;
  className: string | null;
};

export type LeaveRequestWithUser = LeaveRequest & {
  userName: string;
  nit: string;
  classId: string | null;
  className: string | null;
};

export type DayStatusWithUser = DayStatus & {
  userName: string;
  nit: string;
  classId: string | null;
  className: string | null;
};

export interface AuditLog {
  id: string;
  actorId: string;
  action: string;
  objectType: string;
  objectId: string;
  detail: string;
  createdAt: string;
}

export interface CreateUserInput {
  nit: string;
  name: string;
  role: Role;
  /** Nama kelas; dibuat bila belum ada. Wajib untuk taruna. */
  className?: string | null;
  gender?: Gender | null;
  passwordHash: string;
  mustChangePassword: boolean;
}

export interface UpdateUserInput {
  name?: string;
  /** Nama kelas; dibuat bila belum ada. null melepas kelas (guru/admin). */
  className?: string | null;
  gender?: Gender | null;
  isActive?: boolean;
}

export interface ClassInfo {
  id: string;
  name: string;
  /** Jumlah taruna aktif di kelas ini. */
  tarunaCount: number;
}

/**
 * Antarmuka penyimpanan. Implementasi produksi memakai Neon (data) dan
 * B2 (foto); implementasi in-memory dipakai untuk demo & tes lokal.
 */
export interface Store {
  getSettings(): Promise<SchoolSettings>;
  updateSettings(patch: Partial<SchoolSettings>): Promise<SchoolSettings>;
  getUserByNit(nit: string): Promise<User | null>;
  getUserById(id: string): Promise<User | null>;
  /** mustChangePassword=true dipakai reset oleh admin/guru. */
  updateUserPassword(
    id: string,
    passwordHash: string,
    mustChangePassword?: boolean,
  ): Promise<void>;
  /** Tolak NIT ganda dengan error berkode DUPLICATE_USER. */
  createUser(input: CreateUserInput): Promise<User>;
  /** Daftar pengguna; classId menerima UUID kelas atau nama kelas. */
  listUsers(filter: {
    role?: Role;
    classId?: string;
    q?: string;
  }): Promise<User[]>;
  updateUser(id: string, patch: UpdateUserInput): Promise<User | null>;
  listClasses(): Promise<ClassInfo[]>;
  listAttendance(filter: {
    userId?: string;
    date?: string;
    from?: string;
    to?: string;
    /** UUID kelas (produksi) atau nama kelas; keduanya diterima. */
    classId?: string;
  }): Promise<AttendanceWithUser[]>;
  getAttendance(userId: string, date: string, type: AttendanceType): Promise<AttendanceRecord | null>;
  getAttendanceById(id: string): Promise<AttendanceWithUser | null>;
  /** Harus menolak duplikat (userId+tanggal+jenis) dengan error berkode DUPLICATE. */
  insertAttendance(record: AttendanceRecord): Promise<AttendanceRecord>;
  updateAttendance(
    id: string,
    patch: Partial<Pick<AttendanceRecord, "status" | "note">>,
  ): Promise<AttendanceRecord | null>;
  /** Foto yang tercatat sebelum cutoff dan belum dihapus (untuk retensi). */
  listExpiredPhotos(
    cutoffIso: string,
    limit: number,
  ): Promise<Array<{ id: string; photoKey: string; recordedAt: string }>>;
  markPhotoDeleted(id: string, deletedAtIso: string): Promise<void>;
  /** Tolak izin ganda per pengguna+tanggal dengan error DUPLICATE_LEAVE. */
  insertLeaveRequest(req: LeaveRequest): Promise<LeaveRequest>;
  listLeaveRequests(userId: string): Promise<LeaveRequest[]>;
  getLeaveRequestById(id: string): Promise<LeaveRequestWithUser | null>;
  /** Semua pengajuan untuk guru/admin; classId = UUID atau nama kelas. */
  listAllLeaveRequests(filter: {
    status?: LeaveStatus;
    classId?: string;
    from?: string;
    to?: string;
  }): Promise<LeaveRequestWithUser[]>;
  updateLeaveRequest(
    id: string,
    patch: {
      status: LeaveStatus;
      reviewedBy: string;
      reviewedAt: string;
      reviewNote: string | null;
    },
  ): Promise<LeaveRequest | null>;
  /** Buat/perbarui status harian (satu per taruna+tanggal), idempoten. */
  upsertDayStatus(input: {
    userId: string;
    date: string;
    status: DayAttendanceStatus;
    source: DayStatus["source"];
    leaveRequestId?: string | null;
    note?: string | null;
    createdBy?: string | null;
    nowIso: string;
  }): Promise<DayStatus>;
  listDayStatuses(filter: {
    userId?: string;
    date?: string;
    from?: string;
    to?: string;
    classId?: string;
  }): Promise<DayStatusWithUser[]>;
  /** Hapus status harian; onlyStatus membatasi jenis yang boleh dihapus. */
  deleteDayStatus(
    userId: string,
    date: string,
    onlyStatus?: DayAttendanceStatus,
  ): Promise<void>;
  insertAuditLog(log: AuditLog): Promise<void>;
  listAuditLogs(): Promise<AuditLog[]>;
}

export interface PhotoObject {
  body: ReadableStream<Uint8Array> | Uint8Array;
  contentType: string;
  sizeBytes: number | null;
}

export interface PhotoStore {
  /** Simpan foto, kembalikan kunci objeknya. Bucket harus privat. */
  put(key: string, data: Uint8Array, contentType: string): Promise<string>;
  /** Ambil foto untuk disajikan lewat endpoint terautentikasi. */
  get(key: string): Promise<PhotoObject | null>;
  /** Hapus foto (rollback bila insert gagal, dan retensi). */
  delete(key: string): Promise<void>;
}
