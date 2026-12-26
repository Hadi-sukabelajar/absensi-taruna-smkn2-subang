// Implementasi penyimpanan in-memory untuk demo & tes lokal.
// Produksi mengganti kelas ini dengan adapter Neon (SQL di migrations/)
// dan B2 (foto), tanpa mengubah router/logika.

import { DEFAULT_SETTINGS } from "../../../packages/shared/src/index.ts";
import { hashPassword } from "./auth.ts";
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
  LeaveRequest,
  LeaveRequestWithUser,
  LeaveStatus,
  PhotoObject,
  PhotoStore,
  Role,
  SchoolSettings,
  Store,
  UpdateUserInput,
  User,
} from "./types.ts";

export class DuplicateAttendanceError extends Error {
  code = "DUPLICATE";
  constructor() {
    super("Absensi jenis ini sudah tercatat hari ini.");
  }
}

export class DuplicateUserError extends Error {
  code = "DUPLICATE_USER";
  constructor(nit: string) {
    super(`NIT ${nit} sudah terdaftar.`);
  }
}

export class DuplicateLeaveError extends Error {
  code = "DUPLICATE_LEAVE";
  constructor() {
    super("Pengajuan izin/sakit untuk tanggal ini sudah ada.");
  }
}

export class InMemoryStore implements Store {
  private settings: SchoolSettings;
  private users: User[];
  private attendance: AttendanceRecord[] = [];
  private leaveRequests: LeaveRequest[] = [];
  private dayStatuses: DayStatus[] = [];
  private auditLogs: AuditLog[] = [];

  constructor(users: User[], settings: SchoolSettings = { ...DEFAULT_SETTINGS }) {
    this.users = users;
    this.settings = settings;
  }

  async getSettings(): Promise<SchoolSettings> {
    return { ...this.settings };
  }

  async updateSettings(patch: Partial<SchoolSettings>): Promise<SchoolSettings> {
    this.settings = { ...this.settings, ...patch };
    return { ...this.settings };
  }

  async getUserByNit(nit: string): Promise<User | null> {
    return this.users.find((u) => u.nit === nit) ?? null;
  }

  async getUserById(id: string): Promise<User | null> {
    return this.users.find((u) => u.id === id) ?? null;
  }

  async updateUserPassword(
    id: string,
    passwordHash: string,
    mustChangePassword = false,
  ): Promise<void> {
    const user = this.users.find((u) => u.id === id);
    if (user) {
      user.passwordHash = passwordHash;
      user.mustChangePassword = mustChangePassword;
    }
  }

  async createUser(input: CreateUserInput): Promise<User> {
    if (this.users.some((u) => u.nit === input.nit)) {
      throw new DuplicateUserError(input.nit);
    }
    const className = input.className?.trim() ? input.className.trim() : null;
    const existingClass = className
      ? this.users.find((u) => u.className === className)
      : undefined;
    const user: User = {
      id: crypto.randomUUID(),
      nit: input.nit,
      name: input.name,
      role: input.role,
      classId: className
        ? (existingClass?.classId ?? `kelas-${className.toLowerCase().replace(/[^a-z0-9]+/g, "-")}`)
        : null,
      className,
      gender: input.role === "taruna" ? (input.gender ?? null) : null,
      passwordHash: input.passwordHash,
      mustChangePassword: input.mustChangePassword,
      isActive: true,
    };
    this.users.push(user);
    return user;
  }


  async listUsers(filter: {
    role?: Role;
    classId?: string;
    q?: string;
  }): Promise<User[]> {
    const q = filter.q?.trim().toLowerCase();
    return this.users
      .filter((u) => !filter.role || u.role === filter.role)
      .filter(
        (u) =>
          !filter.classId || u.classId === filter.classId || u.className === filter.classId,
      )
      .filter(
        (u) =>
          !q || u.name.toLowerCase().includes(q) || u.nit.toLowerCase().includes(q),
      )
      .sort((a, b) => a.role.localeCompare(b.role) || a.name.localeCompare(b.name));
  }

  async updateUser(id: string, patch: UpdateUserInput): Promise<User | null> {
    const user = this.users.find((u) => u.id === id);
    if (!user) return null;
    if (patch.name !== undefined) user.name = patch.name;
    if (patch.gender !== undefined) {
      user.gender = user.role === "taruna" ? patch.gender : null;
    }
    if (patch.isActive !== undefined) user.isActive = patch.isActive;
    if (patch.className !== undefined) {
      const className = patch.className?.trim() ? patch.className.trim() : null;
      const existingClass = className
        ? this.users.find((u) => u.id !== user.id && u.className === className)
        : undefined;
      user.className = className;
      user.classId = className
        ? (existingClass?.classId ??
          `kelas-${className.toLowerCase().replace(/[^a-z0-9]+/g, "-")}`)
        : null;
    }
    return user;
  }

  async listClasses(): Promise<ClassInfo[]> {
    const byName = new Map<string, ClassInfo>();
    for (const user of this.users) {
      if (!user.className || !user.classId) continue;
      let info = byName.get(user.className);
      if (!info) {
        info = { id: user.classId, name: user.className, tarunaCount: 0 };
        byName.set(user.className, info);
      }
      if (user.role === "taruna" && user.isActive) info.tarunaCount += 1;
    }
    return [...byName.values()].sort((a, b) => a.name.localeCompare(b.name));
  }

  async listAttendance(filter: {
    userId?: string;
    date?: string;
    from?: string;
    to?: string;
    classId?: string;
  }): Promise<AttendanceWithUser[]> {
    return this.attendance
      .filter((r) => !filter.userId || r.userId === filter.userId)
      .filter((r) => !filter.date || r.date === filter.date)
      .filter((r) => !filter.from || r.date >= filter.from)
      .filter((r) => !filter.to || r.date <= filter.to)
      .map((r) => this.withUser(r))
      .filter(
        (r) =>
          !filter.classId || r.classId === filter.classId || r.className === filter.classId,
      )
      .sort((a, b) => a.recordedAt.localeCompare(b.recordedAt));
  }

  private withUser(record: AttendanceRecord): AttendanceWithUser {
    const user = this.users.find((u) => u.id === record.userId);
    return {
      ...record,
      userName: user?.name ?? "(tidak dikenal)",
      nit: user?.nit ?? "",
      className: user?.className ?? null,
      classId: user?.classId ?? null,
    };
  }

  async getAttendanceById(id: string): Promise<AttendanceWithUser | null> {
    const record = this.attendance.find((r) => r.id === id);
    return record ? this.withUser(record) : null;
  }

  async getAttendance(
    userId: string,
    date: string,
    type: AttendanceType,
  ): Promise<AttendanceRecord | null> {
    return (
      this.attendance.find(
        (r) => r.userId === userId && r.date === date && r.type === type,
      ) ?? null
    );
  }

  async insertAttendance(record: AttendanceRecord): Promise<AttendanceRecord> {
    const existing = await this.getAttendance(record.userId, record.date, record.type);
    if (existing) throw new DuplicateAttendanceError();
    this.attendance.push(record);
    return record;
  }

  async updateAttendance(
    id: string,
    patch: Partial<Pick<AttendanceRecord, "status" | "note">>,
  ): Promise<AttendanceRecord | null> {
    const record = this.attendance.find((r) => r.id === id);
    if (!record) return null;
    Object.assign(record, patch);
    return record;
  }

  async listExpiredPhotos(
    cutoffIso: string,
    limit: number,
  ): Promise<Array<{ id: string; photoKey: string; recordedAt: string }>> {
    return this.attendance
      .filter(
        (r) => r.photoKey && !r.photoDeletedAt && r.recordedAt < cutoffIso,
      )
      .sort((a, b) => a.recordedAt.localeCompare(b.recordedAt))
      .slice(0, limit)
      .map((r) => ({ id: r.id, photoKey: r.photoKey as string, recordedAt: r.recordedAt }));
  }

  async markPhotoDeleted(id: string, deletedAtIso: string): Promise<void> {
    const record = this.attendance.find((r) => r.id === id);
    if (record) record.photoDeletedAt = deletedAtIso;
  }

  async insertLeaveRequest(req: LeaveRequest): Promise<LeaveRequest> {
    if (
      this.leaveRequests.some((r) => r.userId === req.userId && r.date === req.date)
    ) {
      throw new DuplicateLeaveError();
    }
    this.leaveRequests.push(req);
    return req;
  }

  async listLeaveRequests(userId: string): Promise<LeaveRequest[]> {
    return this.leaveRequests.filter((r) => r.userId === userId);
  }

  private leaveWithUser(req: LeaveRequest): LeaveRequestWithUser {
    const user = this.users.find((u) => u.id === req.userId);
    return {
      ...req,
      userName: user?.name ?? "(tidak dikenal)",
      nit: user?.nit ?? "",
      classId: user?.classId ?? null,
      className: user?.className ?? null,
    };
  }

  async getLeaveRequestById(id: string): Promise<LeaveRequestWithUser | null> {
    const req = this.leaveRequests.find((r) => r.id === id);
    return req ? this.leaveWithUser(req) : null;
  }

  async listAllLeaveRequests(filter: {
    status?: LeaveStatus;
    classId?: string;
    from?: string;
    to?: string;
  }): Promise<LeaveRequestWithUser[]> {
    return this.leaveRequests
      .filter((r) => !filter.status || r.status === filter.status)
      .filter((r) => !filter.from || r.date >= filter.from)
      .filter((r) => !filter.to || r.date <= filter.to)
      .map((r) => this.leaveWithUser(r))
      .filter(
        (r) =>
          !filter.classId || r.classId === filter.classId || r.className === filter.classId,
      )
      .sort(
        (a, b) =>
          (a.status === "menunggu" ? 0 : 1) - (b.status === "menunggu" ? 0 : 1) ||
          b.createdAt.localeCompare(a.createdAt),
      );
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
    const req = this.leaveRequests.find((r) => r.id === id);
    if (!req) return null;
    Object.assign(req, patch);
    return req;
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
    const existing = this.dayStatuses.find(
      (d) => d.userId === input.userId && d.date === input.date,
    );
    if (existing) {
      existing.status = input.status;
      existing.source = input.source;
      existing.leaveRequestId = input.leaveRequestId ?? null;
      existing.note = input.note ?? null;
      existing.createdBy = input.createdBy ?? existing.createdBy;
      existing.updatedAt = input.nowIso;
      return existing;
    }
    const created: DayStatus = {
      id: crypto.randomUUID(),
      userId: input.userId,
      date: input.date,
      status: input.status,
      source: input.source,
      leaveRequestId: input.leaveRequestId ?? null,
      note: input.note ?? null,
      createdBy: input.createdBy ?? null,
      createdAt: input.nowIso,
      updatedAt: input.nowIso,
    };
    this.dayStatuses.push(created);
    return created;
  }

  async listDayStatuses(filter: {
    userId?: string;
    date?: string;
    from?: string;
    to?: string;
    classId?: string;
  }): Promise<DayStatusWithUser[]> {
    return this.dayStatuses
      .filter((d) => !filter.userId || d.userId === filter.userId)
      .filter((d) => !filter.date || d.date === filter.date)
      .filter((d) => !filter.from || d.date >= filter.from)
      .filter((d) => !filter.to || d.date <= filter.to)
      .map((d) => {
        const user = this.users.find((u) => u.id === d.userId);
        return {
          ...d,
          userName: user?.name ?? "(tidak dikenal)",
          nit: user?.nit ?? "",
          classId: user?.classId ?? null,
          className: user?.className ?? null,
        };
      })
      .filter(
        (d) =>
          !filter.classId || d.classId === filter.classId || d.className === filter.classId,
      )
      .sort((a, b) => a.date.localeCompare(b.date));
  }

  async deleteDayStatus(
    userId: string,
    date: string,
    onlyStatus?: DayAttendanceStatus,
  ): Promise<void> {
    this.dayStatuses = this.dayStatuses.filter(
      (d) =>
        !(d.userId === userId && d.date === date && (!onlyStatus || d.status === onlyStatus)),
    );
  }

  async insertAuditLog(log: AuditLog): Promise<void> {
    this.auditLogs.push(log);
  }

  async listAuditLogs(): Promise<AuditLog[]> {
    return [...this.auditLogs];
  }
}

/**
 * Penyimpanan foto demo di memori proses (metadata + isi berkas untuk uji
 * endpoint foto lokal). Bukan B2 dan hilang saat proses berhenti;
 * produksi memakai B2PhotoStore dengan bucket privat.
 */
export class InMemoryPhotoStore implements PhotoStore {
  readonly objects = new Map<
    string,
    { sizeBytes: number; contentType: string; sha256: string; data: Uint8Array }
  >();

  async put(key: string, data: Uint8Array, contentType: string): Promise<string> {
    const copy = new Uint8Array(data.byteLength);
    copy.set(data);
    const digest = await crypto.subtle.digest("SHA-256", copy);
    const sha256 = [...new Uint8Array(digest)]
      .map((byte) => byte.toString(16).padStart(2, "0"))
      .join("");
    this.objects.set(key, { sizeBytes: data.byteLength, contentType, sha256, data: copy });
    return key;
  }

  async get(key: string): Promise<PhotoObject | null> {
    const object = this.objects.get(key);
    if (!object) return null;
    return {
      body: object.data,
      contentType: object.contentType,
      sizeBytes: object.sizeBytes,
    };
  }

  async delete(key: string): Promise<void> {
    this.objects.delete(key);
  }
}

/** Hash SHA-256 hex, dipakai metadata foto di database. */
export async function sha256Hex(data: Uint8Array): Promise<string> {
  const copy = new Uint8Array(data.byteLength);
  copy.set(data);
  const digest = await crypto.subtle.digest("SHA-256", copy);
  return [...new Uint8Array(digest)]
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

/**
 * Pengguna DEMO untuk menjalankan API lokal. Bukan data asli dan tidak
 * boleh dipakai di produksi. Password demo: "demo1234" untuk semua akun.
 */
export async function createDemoStore(
  settingsOverride: Partial<SchoolSettings> = {},
): Promise<InMemoryStore> {
  const passwordHash = await hashPassword("demo1234");
  const users: User[] = [
    {
      id: "user-admin-demo",
      nit: "admin01",
      name: "Admin Demo",
      role: "admin",
      classId: null,
      className: null,
      gender: null,
      passwordHash,
      mustChangePassword: false,
      isActive: true,
    },
    {
      id: "user-guru-demo",
      nit: "guru01",
      name: "Guru Demo",
      role: "guru",
      classId: "kelas-x-rpl-1",
      className: "X RPL 1",
      gender: null,
      passwordHash,
      mustChangePassword: false,
      isActive: true,
    },
    {
      id: "user-taruna-demo-1",
      nit: "2026001",
      name: "Taruna Demo Satu",
      role: "taruna",
      classId: "kelas-x-rpl-1",
      className: "X RPL 1",
      gender: "L",
      passwordHash,
      mustChangePassword: true,
      isActive: true,
    },
    {
      id: "user-taruna-demo-2",
      nit: "2026002",
      name: "Taruna Demo Dua",
      role: "taruna",
      classId: "kelas-x-rpl-1",
      className: "X RPL 1",
      gender: "P",
      passwordHash,
      mustChangePassword: false,
      isActive: true,
    },
  ];
  return new InMemoryStore(users, { ...DEFAULT_SETTINGS, ...settingsOverride });
}
