package id.sch.smkn2subang.absensi.data

/** Profil pengguna dari API. Password tidak pernah disimpan di perangkat. */
data class UserProfile(
    val id: String,
    val nit: String,
    val name: String,
    val role: String, // "taruna", "guru", atau "admin"
    val className: String?,
    val mustChangePassword: Boolean,
    val gender: String? = null, // "L" / "P" bila server mengirimnya
    val isActive: Boolean = true,
) {
    val isStaff: Boolean get() = role == "guru" || role == "admin"
    val isAdmin: Boolean get() = role == "admin"
}

data class LoginResult(
    val token: String,
    val user: UserProfile,
    val demoMode: Boolean,
)

/** Pengaturan sekolah dari API (ringkas, ikut di /attendance/today). */
data class SchoolSettings(
    val schoolName: String,
    val timezone: String,
    val checkInOpensAt: String,
    val onTimeUntil: String,
    val checkOutOpensAt: String,
    val radiusMeters: Double,
    val schoolLocationSet: Boolean,
)

/**
 * Titik absen + aturan jam dari GET /settings/location dan
 * GET /admin/settings. Koordinat bisa null bila admin belum mengisi.
 */
data class LocationSettings(
    val schoolName: String,
    val latitude: Double?,
    val longitude: Double?,
    val radiusMeters: Double,
    val checkInOpensAt: String,
    val onTimeUntil: String,
    val checkOutOpensAt: String,
    val timezone: String = "Asia/Jakarta",
)

data class AttendanceRecord(
    val id: String,
    val date: String,
    val type: String, // "masuk" atau "pulang"
    val recordedAt: String,
    val status: String, // tepat_waktu, terlambat, pulang, perlu_verifikasi, izin, sakit, alfa
    val distanceMeters: Double,
    val isSuspicious: Boolean,
    // Field tambahan untuk daftar guru/admin & riwayat; kosong untuk taruna.
    val userId: String = "",
    val userName: String = "",
    val userNit: String = "",
    val className: String? = null,
    val hasPhoto: Boolean = false,
    val note: String? = null,
)

data class TodayResult(
    val date: String,
    val settings: SchoolSettings,
    val records: List<AttendanceRecord>,
)

data class SubmitResult(
    val message: String,
    val record: AttendanceRecord,
)

/** Statistik kehadiran satu rentang tanggal (GET /attendance/statistics). */
data class AttendanceStatistics(
    val from: String,
    val to: String,
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val alfa: Int,
    val total: Int,
    val percentage: Double,
)

/**
 * Ringkasan dashboard (GET /dashboard/summary). Field taruna dan
 * guru/admin digabung; yang tidak relevan bernilai 0/null.
 */
data class DashboardSummary(
    val role: String,
    val date: String,
    val today: TodayResult?,
    val statistics: AttendanceStatistics?,
    val totalTaruna: Int,
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val alfa: Int,
    val belumAbsen: Int,
    val pendingLeave: Int,
)

/** Pengajuan izin/sakit (GET /leave-requests, /admin/leave-requests). */
data class LeaveRequest(
    val id: String,
    val date: String,
    val kind: String, // "izin" atau "sakit"
    val reason: String,
    val status: String, // "menunggu", "disetujui", "ditolak" (atau varian server)
    val note: String?,
    val createdAt: String,
    val userName: String = "",
    val userNit: String = "",
    val className: String? = null,
)

/** Pengguna terkelola di layar Taruna/Akun (GET /admin/users). */
data class ManagedUser(
    val id: String,
    val nit: String,
    val name: String,
    val role: String,
    val className: String?,
    val gender: String?,
    val isActive: Boolean,
    val mustChangePassword: Boolean = false,
)

/** Hasil tambah pengguna: password awal hanya ditampilkan sekali. */
data class CreateUserResult(
    val user: ManagedUser?,
    val initialPassword: String?,
    val message: String,
)

/** Satu baris rekap kelas per taruna. */
data class ClassReportRow(
    val nit: String,
    val name: String,
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val alfa: Int,
    val total: Int,
    val percentage: Double,
)

/** Rekap kelas satu rentang (GET /admin/reports/class). */
data class ClassReport(
    val className: String,
    val from: String,
    val to: String,
    val rows: List<ClassReportRow>,
    val records: List<AttendanceRecord>,
)

/** Sesi tersimpan lokal. Token dienkripsi; lihat SessionStore. */
data class Session(
    val token: String,
    val user: UserProfile,
)

/** Pengaturan lokal perangkat (server demo + titik pratinjau radius). */
data class LocalSettings(
    val baseUrl: String,
    val schoolLatitude: Double?,
    val schoolLongitude: Double?,
)
