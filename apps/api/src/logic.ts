// Logika murni absensi: jarak, radius, akurasi, jam, dan duplikat.
// Semua keputusan akhir dihitung di server memakai fungsi-fungsi ini;
// aplikasi Android hanya menampilkan hasil, tidak menentukan status.

import type { AttendanceRecord, AttendanceType, SchoolSettings } from "./types.ts";

const EARTH_RADIUS_METERS = 6_371_000;

function toRadians(degrees: number): number {
  return (degrees * Math.PI) / 180;
}

/** Jarak dua titik koordinat dalam meter (rumus haversine). */
export function haversineMeters(
  lat1: number,
  lng1: number,
  lat2: number,
  lng2: number,
): number {
  const dLat = toRadians(lat2 - lat1);
  const dLng = toRadians(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRadians(lat1)) * Math.cos(toRadians(lat2)) * Math.sin(dLng / 2) ** 2;
  return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1, Math.sqrt(a)));
}

export interface LocationInput {
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  mockLocation?: boolean;
}

export interface LocationEvaluation {
  ok: boolean;
  /** Kode penolakan bila ok=false. */
  code?: "SCHOOL_LOCATION_NOT_SET" | "OUTSIDE_RADIUS" | "GPS_ACCURACY_TOO_LOW";
  message?: string;
  distanceMeters: number | null;
  isSuspicious: boolean;
  suspiciousReasons: string[];
}

export function evaluateLocation(
  input: LocationInput,
  settings: SchoolSettings,
): LocationEvaluation {
  const reasons: string[] = [];
  if (input.mockLocation) reasons.push("indikator_lokasi_palsu");
  if (input.accuracyMeters > settings.suspiciousAccuracyMeters) {
    reasons.push("akurasi_gps_rendah");
  }

  if (settings.schoolLatitude === null || settings.schoolLongitude === null) {
    return {
      ok: false,
      code: "SCHOOL_LOCATION_NOT_SET",
      message: "Titik koordinat sekolah belum diisi admin.",
      distanceMeters: null,
      isSuspicious: reasons.length > 0,
      suspiciousReasons: reasons,
    };
  }

  const distance = haversineMeters(
    input.latitude,
    input.longitude,
    settings.schoolLatitude,
    settings.schoolLongitude,
  );

  if (input.accuracyMeters > settings.maxAccuracyMeters) {
    return {
      ok: false,
      code: "GPS_ACCURACY_TOO_LOW",
      message: `Akurasi GPS ${Math.round(input.accuracyMeters)} m terlalu rendah. Pindah ke area terbuka lalu coba lagi.`,
      distanceMeters: distance,
      isSuspicious: true,
      suspiciousReasons: reasons,
    };
  }

  // Dekat garis radius dalam rentang akurasi GPS: diterima tapi ditandai
  // agar guru bisa meninjau, karena posisi sebenarnya tidak pasti.
  if (Math.abs(distance - settings.radiusMeters) <= input.accuracyMeters) {
    reasons.push("dekat_batas_radius");
  }

  if (distance > settings.radiusMeters) {
    return {
      ok: false,
      code: "OUTSIDE_RADIUS",
      message: `Di luar radius sekolah (${Math.round(distance)} m dari titik sekolah, radius ${settings.radiusMeters} m).`,
      distanceMeters: distance,
      isSuspicious: reasons.length > 0,
      suspiciousReasons: reasons,
    };
  }

  return {
    ok: true,
    distanceMeters: distance,
    isSuspicious: reasons.length > 0,
    suspiciousReasons: reasons,
  };
}

/** Pecah waktu menjadi tanggal & menit-dalam-hari menurut zona waktu sekolah. */
export function schoolDateTime(
  now: Date,
  timezone: string,
): { date: string; minutes: number; timeLabel: string } {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: timezone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(now);
  const get = (type: string): string =>
    parts.find((p) => p.type === type)?.value ?? "00";
  const date = `${get("year")}-${get("month")}-${get("day")}`;
  const hour = Number(get("hour")) % 24;
  const minute = Number(get("minute"));
  return {
    date,
    minutes: hour * 60 + minute,
    timeLabel: `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`,
  };
}

function parseHhMm(value: string): number {
  const [h, m] = value.split(":").map(Number);
  return (h ?? 0) * 60 + (m ?? 0);
}

export interface TimeEvaluation {
  ok: boolean;
  code?: "TOO_EARLY" | "CHECKOUT_NOT_OPEN";
  message?: string;
  date: string;
  timeLabel: string;
  status?: "tepat_waktu" | "terlambat" | "pulang";
}

export function evaluateCheckIn(now: Date, settings: SchoolSettings): TimeEvaluation {
  const { date, minutes, timeLabel } = schoolDateTime(now, settings.timezone);
  if (minutes < parseHhMm(settings.checkInOpensAt)) {
    return {
      ok: false,
      code: "TOO_EARLY",
      message: `Absensi masuk dibuka pukul ${settings.checkInOpensAt.replace(":", ".")}.`,
      date,
      timeLabel,
    };
  }
  return {
    ok: true,
    date,
    timeLabel,
    status: minutes <= parseHhMm(settings.onTimeUntil) ? "tepat_waktu" : "terlambat",
  };
}

export function evaluateCheckOut(now: Date, settings: SchoolSettings): TimeEvaluation {
  const { date, minutes, timeLabel } = schoolDateTime(now, settings.timezone);
  if (minutes < parseHhMm(settings.checkOutOpensAt)) {
    return {
      ok: false,
      code: "CHECKOUT_NOT_OPEN",
      message: `Absensi pulang dibuka pukul ${settings.checkOutOpensAt.replace(":", ".")}.`,
      date,
      timeLabel,
    };
  }
  return { ok: true, date, timeLabel, status: "pulang" };
}

/** Satu taruna hanya boleh satu catatan masuk dan satu pulang per hari. */
export function findDuplicate(
  existing: AttendanceRecord[],
  userId: string,
  date: string,
  type: AttendanceType,
): AttendanceRecord | null {
  return (
    existing.find(
      (r) => r.userId === userId && r.date === date && r.type === type,
    ) ?? null
  );
}

export function isValidLatitude(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value) && value >= -90 && value <= 90;
}

export function isValidLongitude(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value) && value >= -180 && value <= 180;
}

/** Tanggal YYYY-MM-DD yang benar-benar ada di kalender (tolak 2026-02-31). */
export function isValidDateString(value: unknown): value is string {
  if (typeof value !== "string") return false;
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) return false;
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  if (month < 1 || month > 12 || day < 1 || day > 31) return false;
  const date = new Date(Date.UTC(year, month - 1, day));
  return (
    date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day
  );
}

/** Hari ISO dari tanggal YYYY-MM-DD: 1=Senin .. 7=Minggu. */
export function isoWeekday(date: string): number {
  const [year, month, day] = date.split("-").map(Number);
  const utcDay = new Date(Date.UTC(year ?? 1970, (month ?? 1) - 1, day ?? 1)).getUTCDay();
  return utcDay === 0 ? 7 : utcDay;
}

/** Geser tanggal YYYY-MM-DD sebanyak delta hari (boleh negatif). */
export function shiftDate(date: string, deltaDays: number): string {
  const [year, month, day] = date.split("-").map(Number);
  const shifted = new Date(Date.UTC(year ?? 1970, (month ?? 1) - 1, (day ?? 1) + deltaDays));
  return shifted.toISOString().slice(0, 10);
}

/** Selisih hari b - a untuk tanggal YYYY-MM-DD. */
export function dateDiffDays(a: string, b: string): number {
  const toUtc = (value: string): number => {
    const [year, month, day] = value.split("-").map(Number);
    return Date.UTC(year ?? 1970, (month ?? 1) - 1, day ?? 1);
  };
  return Math.round((toUtc(b) - toUtc(a)) / 86_400_000);
}

/** Menit-dalam-hari dari "HH:MM" (untuk membandingkan jam pengaturan). */
export function hhMmToMinutes(value: string): number {
  return parseHhMm(value);
}
