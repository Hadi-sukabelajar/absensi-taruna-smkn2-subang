// Statistik kehadiran, status harian gabungan, dan penandaan alfa.
//
// Model kita: catatan masuk/pulang (GPS+selfie) terpisah dari status
// harian izin/sakit/alfa (attendance_day_statuses). Satu hari taruna
// dihitung SATU kali dengan prioritas:
//   1. absen masuk hari itu (tepat_waktu/perlu_verifikasi = hadir,
//      terlambat = terlambat) — kehadiran nyata selalu menang;
//   2. status harian (izin/sakit dari persetujuan, atau alfa);
//   3. pengajuan izin/sakit yang disetujui tetapi belum punya status
//      harian (data lama sebelum fitur approval) = izin/sakit.
// Rumus persentase mengikuti referensi: (hadir+terlambat)/total*100,
// dibulatkan satu angka desimal.

import {
  hhMmToMinutes,
  isoWeekday,
  schoolDateTime,
  shiftDate,
} from "./logic.ts";
import type {
  AttendanceRecord,
  AttendanceStatistics,
  DayStatus,
  LeaveRequest,
  SchoolSettings,
  Store,
} from "./types.ts";

export type DailyCategory =
  | "hadir"
  | "terlambat"
  | "perlu_verifikasi"
  | "izin"
  | "sakit"
  | "alfa";

export interface DailyEntry {
  date: string;
  /** Kategori hari itu; perlu_verifikasi tetap terhitung hadir di statistik. */
  status: DailyCategory;
  checkIn: AttendanceRecord | null;
  checkOut: AttendanceRecord | null;
  leave: LeaveRequest | null;
  dayStatus: DayStatus | null;
}

/** Gabungkan catatan masuk/pulang + status harian + izin jadi per hari. */
export function buildDailyEntries(input: {
  records: AttendanceRecord[];
  dayStatuses: DayStatus[];
  leaveRequests: LeaveRequest[];
}): DailyEntry[] {
  const byDate = new Map<string, DailyEntry>();
  const entry = (date: string): DailyEntry => {
    let found = byDate.get(date);
    if (!found) {
      found = {
        date,
        status: "alfa",
        checkIn: null,
        checkOut: null,
        leave: null,
        dayStatus: null,
      };
      byDate.set(date, found);
    }
    return found;
  };

  for (const record of input.records) {
    const day = entry(record.date);
    if (record.type === "masuk") day.checkIn = record;
    else day.checkOut = record;
  }
  for (const dayStatus of input.dayStatuses) {
    entry(dayStatus.date).dayStatus = dayStatus;
  }
  for (const leave of input.leaveRequests) {
    const day = entry(leave.date);
    // Pengajuan disetujui menang atas yang menunggu/ditolak pada hari sama.
    if (!day.leave || leave.status === "disetujui") day.leave = leave;
  }

  const entries: DailyEntry[] = [];
  for (const day of byDate.values()) {
    if (day.checkIn) {
      day.status =
        day.checkIn.status === "terlambat"
          ? "terlambat"
          : day.checkIn.status === "perlu_verifikasi"
            ? "perlu_verifikasi"
            : "hadir";
      entries.push(day);
    } else if (day.dayStatus) {
      day.status = day.dayStatus.status;
      entries.push(day);
    } else if (day.leave?.status === "disetujui") {
      day.status = day.leave.kind;
      entries.push(day);
    }
    // Hari yang hanya punya absen pulang / pengajuan menunggu/ditolak
    // tidak dihitung sebagai kategori apa pun.
  }
  return entries.sort((a, b) => a.date.localeCompare(b.date));
}

export function computeStatistics(
  entries: DailyEntry[],
  from: string,
  to: string,
): AttendanceStatistics & { perluVerifikasi: number } {
  const stats = {
    from,
    to,
    hadir: 0,
    terlambat: 0,
    izin: 0,
    sakit: 0,
    alfa: 0,
    perluVerifikasi: 0,
  };
  for (const entry of entries) {
    if (entry.date < from || entry.date > to) continue;
    if (entry.status === "hadir") stats.hadir += 1;
    else if (entry.status === "perlu_verifikasi") {
      stats.hadir += 1;
      stats.perluVerifikasi += 1;
    } else if (entry.status === "terlambat") stats.terlambat += 1;
    else if (entry.status === "izin") stats.izin += 1;
    else if (entry.status === "sakit") stats.sakit += 1;
    else stats.alfa += 1;
  }
  const total =
    stats.hadir + stats.terlambat + stats.izin + stats.sakit + stats.alfa;
  const percentage =
    total > 0
      ? Math.round(((stats.hadir + stats.terlambat) / total) * 1000) / 10
      : 0;
  return { ...stats, total, percentage };
}

/** Statistik satu taruna langsung dari store pada rentang from..to. */
export async function statisticsForUser(
  store: Store,
  userId: string,
  from: string,
  to: string,
): Promise<AttendanceStatistics & { perluVerifikasi: number }> {
  const [records, dayStatuses, leaveRequests] = await Promise.all([
    store.listAttendance({ userId, from, to }),
    store.listDayStatuses({ userId, from, to }),
    store.listLeaveRequests(userId),
  ]);
  const entries = buildDailyEntries({ records, dayStatuses, leaveRequests });
  return computeStatistics(entries, from, to);
}

export interface MarkAlphaResult {
  date: string;
  dryRun: boolean;
  /** false bila tanggal bukan hari sekolah menurut pengaturan. */
  schoolDay: boolean;
  /** Alasan tidak memproses, bila ada. */
  skippedReason: "bukan_hari_sekolah" | "belum_jam_pulang" | "tanggal_masa_depan" | null;
  totalTaruna: number;
  markedAlfa: number;
  markedIzinSakit: number;
  /** Sudah absen masuk / sudah punya status harian / izin disetujui tercatat. */
  skipped: number;
}

/**
 * Tandai alfa taruna aktif yang tidak absen masuk pada satu tanggal.
 * Idempoten: menjalankan ulang tidak menggandakan dan tidak menimpa
 * hadir/izin/sakit. Pengajuan disetujui tanpa status harian dilengkapi
 * jadi izin/sakit (seperti referensi); pengajuan yang masih menunggu
 * tetap alfa sampai disetujui (persetujuan kemudian menimpa alfa).
 *
 * Hari sekolah mengikuti settings.schoolDays (bawaan Senin-Jumat).
 * Referensi menandai Senin-Sabtu (hanya melewati Minggu); Sabtu dapat
 * diaktifkan admin lewat pengaturan schoolDays bila sekolah masuk Sabtu.
 */
export async function runMarkAlpha(options: {
  store: Store;
  settings: SchoolSettings;
  /** Tanggal proses YYYY-MM-DD; bawaan hari ini menurut zona sekolah. */
  date?: string;
  now?: Date;
  dryRun?: boolean;
  /** Lewati cek hari sekolah (hanya pemicu manual admin). */
  force?: boolean;
  actorId?: string | null;
}): Promise<MarkAlphaResult> {
  const now = options.now ?? new Date();
  const today = schoolDateTime(now, options.settings.timezone);
  const date = options.date ?? today.date;
  const dryRun = options.dryRun ?? false;
  const schoolDay = options.settings.schoolDays.includes(isoWeekday(date));
  const base: MarkAlphaResult = {
    date,
    dryRun,
    schoolDay,
    skippedReason: null,
    totalTaruna: 0,
    markedAlfa: 0,
    markedIzinSakit: 0,
    skipped: 0,
  };

  if (date > today.date) return { ...base, skippedReason: "tanggal_masa_depan" };
  if (!schoolDay && !options.force) {
    return { ...base, skippedReason: "bukan_hari_sekolah" };
  }
  if (
    date === today.date &&
    today.minutes < hhMmToMinutes(options.settings.checkOutOpensAt)
  ) {
    // Alfa hari ini hanya setelah jam pulang dibuka, agar taruna yang
    // masih bisa absen masuk terlambat tidak keburu ditandai alfa.
    return { ...base, skippedReason: "belum_jam_pulang" };
  }

  const taruna = (await options.store.listUsers({ role: "taruna" })).filter(
    (user) => user.isActive,
  );
  base.totalTaruna = taruna.length;

  const [records, dayStatuses, approvedLeaves] = await Promise.all([
    options.store.listAttendance({ date }),
    options.store.listDayStatuses({ date }),
    options.store.listAllLeaveRequests({ status: "disetujui", from: date, to: date }),
  ]);
  const checkedIn = new Set(
    records.filter((r) => r.type === "masuk").map((r) => r.userId),
  );
  const existingDayStatus = new Map(dayStatuses.map((d) => [d.userId, d]));
  const approvedLeaveByUser = new Map(approvedLeaves.map((l) => [l.userId, l]));

  for (const user of taruna) {
    if (checkedIn.has(user.id)) {
      base.skipped += 1;
      continue;
    }
    const leave = approvedLeaveByUser.get(user.id);
    const existing = existingDayStatus.get(user.id);
    if (leave) {
      if (existing && existing.status === leave.kind) {
        base.skipped += 1;
        continue;
      }
      // Lengkapi/koreksi status harian dari persetujuan (termasuk menimpa
      // alfa yang terlanjur tercatat sebelum pengajuan disetujui).
      base.markedIzinSakit += 1;
      if (!dryRun) {
        await options.store.upsertDayStatus({
          userId: user.id,
          date,
          status: leave.kind,
          source: "leave_approval",
          leaveRequestId: leave.id,
          note: leave.reason,
          createdBy: options.actorId ?? leave.reviewedBy,
          nowIso: now.toISOString(),
        });
      }
      continue;
    }
    if (existing) {
      base.skipped += 1;
      continue;
    }
    base.markedAlfa += 1;
    if (!dryRun) {
      await options.store.upsertDayStatus({
        userId: user.id,
        date,
        status: "alfa",
        source: "mark_alpha",
        note: "Tidak absen masuk sampai jam pulang.",
        createdBy: options.actorId ?? null,
        nowIso: now.toISOString(),
      });
    }
  }
  return base;
}

/** Tanggal kemarin menurut zona sekolah (untuk cron susulan dini hari). */
export function yesterdayInSchoolTimezone(now: Date, timezone: string): string {
  return shiftDate(schoolDateTime(now, timezone).date, -1);
}
