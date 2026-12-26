// Konfigurasi & tipe bersama untuk API, dashboard, dan (sebagai acuan) Android.
// Nilai di sini adalah nilai awal dari keputusan King; pengaturan yang bisa
// diubah admin disimpan di database (attendance_settings), bukan di kode.

export type Role = "taruna" | "guru" | "admin";
export type AttendanceType = "masuk" | "pulang";
export type AttendanceStatus =
  | "tepat_waktu"
  | "terlambat"
  | "pulang"
  | "perlu_verifikasi";

/** Jenis kelamin taruna, mengikuti referensi ('L' | 'P'); null bila belum diisi. */
export type Gender = "L" | "P";

/** Status pengajuan izin/sakit. */
export type LeaveStatus = "menunggu" | "disetujui" | "ditolak";
export type LeaveKind = "izin" | "sakit";

/**
 * Status harian taruna yang tidak absen masuk: izin/sakit dari pengajuan
 * yang disetujui, atau alfa dari penandaan otomatis/manual setelah jam
 * pulang. Disimpan terpisah dari catatan masuk/pulang (yang wajib GPS+selfie).
 */
export type DayAttendanceStatus = "izin" | "sakit" | "alfa";

/** Ringkasan statistik kehadiran satu taruna pada rentang tanggal. */
export interface AttendanceStatistics {
  from: string;
  to: string;
  /** Tepat waktu + perlu verifikasi (tetap terhitung hadir). */
  hadir: number;
  terlambat: number;
  izin: number;
  sakit: number;
  alfa: number;
  total: number;
  /** (hadir + terlambat) / total * 100, satu angka desimal; 0 bila total 0. */
  percentage: number;
}

export interface SchoolSettings {
  schoolName: string;
  timezone: string;
  /** Jam absensi masuk dibuka, format "HH:MM" waktu sekolah. */
  checkInOpensAt: string;
  /** Batas tepat waktu; lewat dari ini statusnya terlambat. */
  onTimeUntil: string;
  /** Jam absensi pulang dibuka. */
  checkOutOpensAt: string;
  /** Radius absensi dari titik sekolah, meter. Dapat diubah admin. */
  radiusMeters: number;
  /** Koordinat titik sekolah; null sampai diisi admin. */
  schoolLatitude: number | null;
  schoolLongitude: number | null;
  /** Akurasi GPS di atas ini (meter) ditandai mencurigakan. */
  suspiciousAccuracyMeters: number;
  /** Akurasi GPS di atas ini (meter) ditolak, taruna diminta coba lagi. */
  maxAccuracyMeters: number;
  /** Masa simpan selfie sebelum dihapus otomatis, hari. */
  selfieRetentionDays: number;
  /**
   * Hari sekolah ISO (1=Senin .. 7=Minggu) untuk penandaan alfa otomatis.
   * Bawaan Senin-Jumat; admin dapat menambah Sabtu (6) bila sekolah masuk
   * Sabtu seperti referensi, lewat PATCH /admin/settings.
   */
  schoolDays: number[];
}

export const DEFAULT_SETTINGS: SchoolSettings = {
  schoolName: "SMKN 2 Subang",
  timezone: "Asia/Jakarta",
  checkInOpensAt: "06:10",
  onTimeUntil: "07:30",
  checkOutOpensAt: "15:30",
  radiusMeters: 150,
  schoolLatitude: null,
  schoolLongitude: null,
  suspiciousAccuracyMeters: 50,
  maxAccuracyMeters: 100,
  selfieRetentionDays: 45,
  schoolDays: [1, 2, 3, 4, 5],
};
