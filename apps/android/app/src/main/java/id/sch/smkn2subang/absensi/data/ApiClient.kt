package id.sch.smkn2subang.absensi.data

import id.sch.smkn2subang.absensi.location.LocationFix
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Kesalahan API/jaringan dengan pesan Bahasa Indonesia yang siap ditampilkan. */
class ApiException(
    val code: String,
    message: String,
    val httpStatus: Int = 0,
) : Exception(message)

/**
 * Klien HTTP sederhana ke API Workers memakai HttpURLConnection bawaan
 * Android, agar tidak menambah dependensi jaringan. Semua panggilan
 * berjalan di Dispatchers.IO.
 *
 * Parsing JSON dibuat toleran: beberapa nama field wajar diterima
 * (camelCase/snake_case/varian Indonesia) dan daftar boleh berbentuk
 * array langsung atau terbungkus {items|data|records|...}, supaya
 * aplikasi tidak rapuh bila bentuk field server sedikit berubah.
 */
class ApiClient(private val baseUrl: String) {

    private val root: String = baseUrl.trim().trimEnd('/')

    // ---------- Autentikasi & profil ----------

    suspend fun login(nit: String, password: String): LoginResult {
        val body = JSONObject().put("nit", nit).put("password", password)
        val json = requestJson("POST", "/auth/login", body = body)
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("data") ?: JSONObject()
        return LoginResult(
            token = json.str("token", "accessToken", "access_token"),
            user = parseUser(userJson),
            demoMode = json.boolOf("demoMode", "demo_mode") ?: false,
        )
    }

    suspend fun me(token: String): UserProfile {
        val json = requestJson("GET", "/me", token = token)
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("data") ?: json
        return parseUser(userJson)
    }

    suspend fun changePassword(token: String, current: String, next: String): String {
        val body = JSONObject()
            .put("currentPassword", current)
            .put("newPassword", next)
        val json = requestJson("POST", "/auth/change-password", token = token, body = body)
        return json.str("message").ifBlank { "Password berhasil diganti." }
    }

    // ---------- Absensi taruna ----------

    suspend fun today(token: String): TodayResult {
        val json = requestJson("GET", "/attendance/today", token = token)
        return parseToday(json)
    }

    suspend fun history(token: String, from: String, to: String): List<AttendanceRecord> {
        val json = requestJson(
            "GET",
            "/attendance/history" + query("from" to from, "to" to to),
            token = token,
        )
        return parseRecordList(json)
    }

    suspend fun statistics(token: String, from: String, to: String): AttendanceStatistics {
        val json = requestJson(
            "GET",
            "/attendance/statistics" + query("from" to from, "to" to to),
            token = token,
        )
        return parseStatistics(json, from, to)
    }

    suspend fun dashboardSummary(token: String): DashboardSummary {
        val json = requestJson("GET", "/dashboard/summary", token = token)
        val rootJson = json.optJSONObject("data") ?: json
        val todayJson = rootJson.optJSONObject("today")
        val statsJson = rootJson.optJSONObject("statistics")
            ?: rootJson.optJSONObject("statistik")
        return DashboardSummary(
            role = rootJson.str("role", "peran"),
            date = rootJson.str("date", "tanggal"),
            today = todayJson?.let { parseToday(it) },
            statistics = statsJson?.let { parseStatistics(it, "", "") },
            totalTaruna = rootJson.intOf(
                "totalTaruna", "totalSiswa", "totalStudents", "total",
            ),
            hadir = rootJson.intOf("hadir", "present"),
            terlambat = rootJson.intOf("terlambat", "late", "telat"),
            izin = rootJson.intOf("izin", "leave"),
            sakit = rootJson.intOf("sakit", "sick"),
            alfa = rootJson.intOf("alfa", "alpha", "absent"),
            belumAbsen = rootJson.intOf(
                "belumAbsen", "belum_absen", "belum", "notYetPresent",
            ),
            pendingLeave = rootJson.intOf(
                "pendingLeave", "pending_leave", "pendingLeaveRequests",
                "izinMenunggu", "pending",
            ),
        )
    }

    /** Titik absen sekolah + radius + jam aturan (semua peran boleh lihat). */
    suspend fun locationSettings(token: String): LocationSettings {
        val json = requestJson("GET", "/settings/location", token = token)
        return parseLocationSettings(json)
    }

    /**
     * Kirim absensi multipart: selfie JPEG + lokasi. Server yang menentukan
     * status akhir (tepat waktu/terlambat/perlu verifikasi/ditolak).
     */
    suspend fun submitAttendance(
        token: String,
        type: String, // "masuk" atau "pulang"
        fix: LocationFix,
        selfieFile: File,
        capturedAt: Instant,
    ): SubmitResult = withContext(Dispatchers.IO) {
        val path = if (type == "pulang") "/attendance/check-out" else "/attendance/check-in"
        val boundary = "absensi-${System.currentTimeMillis()}"
        val connection = openConnection(path)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty(
                "Content-Type",
                "multipart/form-data; boundary=$boundary",
            )
            connection.outputStream.use { out ->
                fun field(name: String, value: String) {
                    out.write(
                        "--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n"
                            .toByteArray(Charsets.UTF_8),
                    )
                }
                field("latitude", fix.latitude.toString())
                field("longitude", fix.longitude.toString())
                field("accuracy_m", fix.accuracyMeters.toString())
                field("mock_location", fix.isMock.toString())
                field("captured_at", capturedAt.toString())
                out.write(
                    ("--$boundary\r\nContent-Disposition: form-data; name=\"selfie\"; " +
                        "filename=\"selfie.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n")
                        .toByteArray(Charsets.UTF_8),
                )
                selfieFile.inputStream().use { input -> input.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
            }
            val json = readResponse(connection)
            val recordJson = json.optJSONObject("record")
                ?: json.optJSONObject("data") ?: JSONObject()
            SubmitResult(
                message = json.str("message").ifBlank { "Absensi tercatat." },
                record = parseRecord(recordJson),
            )
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw networkException(e)
        } finally {
            connection.disconnect()
        }
    }

    // ---------- Pengajuan izin ----------

    suspend fun myLeaveRequests(token: String): List<LeaveRequest> {
        val json = requestJson("GET", "/leave-requests", token = token)
        return parseLeaveList(json)
    }

    suspend fun createLeaveRequest(
        token: String,
        date: String,
        kind: String, // "izin" atau "sakit"
        reason: String,
    ): String {
        val body = JSONObject()
            .put("date", date)
            .put("kind", kind)
            .put("reason", reason)
        val json = requestJson("POST", "/leave-requests", token = token, body = body)
        return json.str("message").ifBlank { "Pengajuan terkirim, menunggu persetujuan wali kelas." }
    }

    suspend fun adminLeaveRequests(token: String, status: String?): List<LeaveRequest> {
        val json = requestJson(
            "GET",
            "/admin/leave-requests" + query("status" to status),
            token = token,
        )
        return parseLeaveList(json)
    }

    suspend fun reviewLeaveRequest(
        token: String,
        id: String,
        status: String, // "disetujui" atau "ditolak"
        note: String?,
    ): String {
        val body = JSONObject().put("status", status)
        if (!note.isNullOrBlank()) body.put("note", note.trim())
        val json = requestJson(
            "PATCH",
            "/admin/leave-requests/${encodePath(id)}",
            token = token,
            body = body,
        )
        return json.str("message").ifBlank {
            if (status == "disetujui") "Pengajuan disetujui." else "Pengajuan ditolak."
        }
    }

    // ---------- Guru/admin: daftar absensi, foto, koreksi ----------

    suspend fun adminAttendance(
        token: String,
        date: String,
        className: String?,
    ): List<AttendanceRecord> {
        val json = requestJson(
            "GET",
            "/admin/attendance" + query("date" to date, "class" to className),
            token = token,
        )
        return parseRecordList(json)
    }

    /** Unduh foto selfie terautentikasi sebagai byte JPEG. */
    suspend fun attendancePhoto(token: String, recordId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val connection = openConnection(
                "/admin/attendance/${encodePath(recordId)}/photo",
            )
            try {
                connection.requestMethod = "GET"
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "image/*")
                val status = connection.responseCode
                if (status !in 200..299) {
                    val text = connection.errorStream
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                    throw errorFromBody(status, text, "Foto tidak dapat dimuat.")
                }
                connection.inputStream.use { it.readBytes() }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw networkException(e)
            } finally {
                connection.disconnect()
            }
        }

    suspend fun patchAttendance(
        token: String,
        recordId: String,
        status: String,
        note: String?,
    ): String {
        val body = JSONObject().put("status", status)
        if (!note.isNullOrBlank()) body.put("note", note.trim())
        val json = requestJson(
            "PATCH",
            "/admin/attendance/${encodePath(recordId)}",
            token = token,
            body = body,
        )
        return json.str("message").ifBlank { "Status absensi diperbarui." }
    }

    // ---------- Guru/admin: pengguna, kelas, rekap ----------

    suspend fun listUsers(
        token: String,
        role: String?,
        className: String?,
        queryText: String?,
    ): List<ManagedUser> {
        val json = requestJson(
            "GET",
            "/admin/users" + query(
                "role" to role,
                "class" to className,
                "q" to queryText?.takeIf { it.isNotBlank() },
            ),
            token = token,
        )
        val array = json.arrayOf("users", "items", "data", "taruna", "accounts")
            ?: JSONArray()
        return buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { add(parseManagedUser(it)) }
            }
        }
    }

    suspend fun createUser(
        token: String,
        nit: String,
        name: String,
        role: String,
        className: String?,
        gender: String?,
    ): CreateUserResult {
        val body = JSONObject()
            .put("nit", nit)
            .put("name", name)
            .put("role", role)
        if (!className.isNullOrBlank()) body.put("className", className.trim())
        if (!gender.isNullOrBlank()) body.put("gender", gender)
        val json = requestJson("POST", "/admin/users", token = token, body = body)
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("data")
        return CreateUserResult(
            user = userJson?.let { parseManagedUser(it) },
            initialPassword = initialPasswordOf(json),
            message = json.str("message").ifBlank { "Pengguna berhasil ditambah." },
        )
    }

    suspend fun patchUser(
        token: String,
        id: String,
        name: String?,
        className: String?,
        isActive: Boolean?,
        gender: String?,
    ): String {
        val body = JSONObject()
        if (!name.isNullOrBlank()) body.put("name", name.trim())
        if (!className.isNullOrBlank()) body.put("className", className.trim())
        if (isActive != null) body.put("isActive", isActive)
        if (!gender.isNullOrBlank()) body.put("gender", gender)
        val json = requestJson(
            "PATCH",
            "/admin/users/${encodePath(id)}",
            token = token,
            body = body,
        )
        return json.str("message").ifBlank { "Data pengguna diperbarui." }
    }

    suspend fun resetUserPassword(token: String, id: String): CreateUserResult {
        val json = requestJson(
            "POST",
            "/admin/users/${encodePath(id)}/reset-password",
            token = token,
            body = JSONObject(),
        )
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("data")
        return CreateUserResult(
            user = userJson?.let { parseManagedUser(it) },
            initialPassword = initialPasswordOf(json),
            message = json.str("message").ifBlank { "Password berhasil direset." },
        )
    }

    suspend fun classes(token: String): List<String> {
        val json = requestJson("GET", "/admin/classes", token = token)
        val array = json.arrayOf("classes", "items", "data", "kelas") ?: JSONArray()
        val names = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            val name = when (item) {
                is JSONObject -> item.str("name", "className", "nama", "kelas")
                is String -> item
                else -> ""
            }
            if (name.isNotBlank() && name !in names) names.add(name)
        }
        return names.sorted()
    }

    suspend fun classReport(
        token: String,
        className: String,
        from: String,
        to: String,
    ): ClassReport {
        val json = requestJson(
            "GET",
            "/admin/reports/class" + query(
                "class" to className,
                "from" to from,
                "to" to to,
            ),
            token = token,
        )
        val rootJson = json.optJSONObject("data") ?: json
        val rowsArray = rootJson.arrayOf("rows", "students", "taruna", "summary")
            ?: JSONArray()
        val rows = buildList {
            for (i in 0 until rowsArray.length()) {
                rowsArray.optJSONObject(i)?.let { add(parseReportRow(it)) }
            }
        }
        val recordsArray = rootJson.arrayOf("records", "items", "attendance")
        val records = if (recordsArray == null) {
            emptyList()
        } else {
            buildList {
                for (i in 0 until recordsArray.length()) {
                    recordsArray.optJSONObject(i)?.let { add(parseRecord(it)) }
                }
            }
        }
        return ClassReport(
            className = rootJson.str("className", "class", "kelas").ifBlank { className },
            from = rootJson.str("from", "startDate").ifBlank { from },
            to = rootJson.str("to", "endDate").ifBlank { to },
            rows = rows,
            records = records,
        )
    }

    // ---------- Admin: pengaturan lokasi & jam ----------

    suspend fun adminSettings(token: String): LocationSettings {
        val json = requestJson("GET", "/admin/settings", token = token)
        return parseLocationSettings(json)
    }

    suspend fun updateAdminSettings(
        token: String,
        settings: LocationSettings,
    ): LocationSettings {
        val body = JSONObject()
            .put("schoolName", settings.schoolName)
            .put("radiusMeters", settings.radiusMeters)
            .put("checkInOpensAt", settings.checkInOpensAt)
            .put("onTimeUntil", settings.onTimeUntil)
            .put("checkOutOpensAt", settings.checkOutOpensAt)
        // Kirim dua nama koordinat yang wajar; server memakai yang dikenalnya.
        settings.latitude?.let {
            body.put("latitude", it)
            body.put("schoolLatitude", it)
        }
        settings.longitude?.let {
            body.put("longitude", it)
            body.put("schoolLongitude", it)
        }
        val json = requestJson("PATCH", "/admin/settings", token = token, body = body)
        // Bila server membalas pengaturan terbaru, pakai itu; bila hanya
        // pesan sukses, anggap nilai yang dikirim sebagai yang tersimpan.
        val parsed = parseLocationSettings(json)
        return if (parsed.latitude != null || json.has("settings") || json.has("location")) {
            parsed
        } else {
            settings
        }
    }

    // ---------- Inti HTTP ----------

    private suspend fun requestJson(
        method: String,
        path: String,
        token: String? = null,
        body: JSONObject? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val connection = openConnection(path)
        try {
            connection.requestMethod = method
            if (token != null) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { out ->
                    out.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
            readResponse(connection)
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw networkException(e)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(path: String): HttpURLConnection {
        val url = try {
            URL(root + path)
        } catch (e: Exception) {
            throw ApiException(
                "BASE_URL_INVALID",
                "Alamat server tidak valid. Periksa Pengaturan Server.",
            )
        }
        return (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
        }
    }

    private fun readResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        if (status !in 200..299) {
            throw errorFromBody(status, text, "Permintaan gagal (HTTP $status). Coba lagi.")
        }
        if (text.isBlank()) return JSONObject()
        return try {
            val trimmed = text.trim()
            if (trimmed.startsWith("[")) {
                // Daftar polos dibungkus agar pemanggil selalu menerima objek.
                JSONObject().put("items", JSONArray(trimmed))
            } else {
                JSONObject(trimmed)
            }
        } catch (e: Exception) {
            throw ApiException(
                "BAD_RESPONSE",
                "Server memberi jawaban yang tidak dikenal (HTTP $status). Coba lagi.",
                status,
            )
        }
    }

    private fun errorFromBody(status: Int, text: String, fallback: String): ApiException {
        val json = try {
            if (text.isBlank()) null else JSONObject(text)
        } catch (e: Exception) {
            null
        }
        val error = json?.optJSONObject("error")
        val message = error?.str("message")?.takeIf { it.isNotBlank() }
            ?: json?.str("message")?.takeIf { it.isNotBlank() }
            ?: fallback
        val code = error?.str("code")?.takeIf { it.isNotBlank() } ?: "HTTP_$status"
        return ApiException(code = code, message = message, httpStatus = status)
    }

    private fun networkException(cause: IOException): ApiException = ApiException(
        code = "NETWORK",
        message = "Tidak dapat menghubungi server. Periksa internet dan alamat " +
            "server, lalu coba lagi.",
    )

    private fun query(vararg pairs: Pair<String, String?>): String {
        val parts = pairs
            .filter { !it.second.isNullOrBlank() }
            .map { "${it.first}=${URLEncoder.encode(it.second!!.trim(), "UTF-8")}" }
        return if (parts.isEmpty()) "" else "?" + parts.joinToString("&")
    }

    private fun encodePath(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    // ---------- Parsing toleran ----------

    private fun parseUser(json: JSONObject): UserProfile = UserProfile(
        id = json.str("id", "userId", "user_id"),
        nit = json.str("nit", "username", "nis"),
        name = json.str("name", "nama", "fullName").ifBlank { "Pengguna" },
        role = normalizeRole(json.str("role", "peran")),
        className = classNameOf(json),
        mustChangePassword = json.boolOf(
            "mustChangePassword", "must_change_password",
        ) ?: false,
        gender = json.str("gender", "jenisKelamin", "jenis_kelamin")
            .takeIf { it.isNotBlank() },
        isActive = json.boolOf("isActive", "is_active", "active") ?: true,
    )

    private fun parseManagedUser(json: JSONObject): ManagedUser {
        val user = parseUser(json)
        return ManagedUser(
            id = user.id,
            nit = user.nit,
            name = user.name,
            role = user.role,
            className = user.className,
            gender = user.gender,
            isActive = user.isActive,
            mustChangePassword = user.mustChangePassword,
        )
    }

    private fun classNameOf(json: JSONObject): String? {
        val direct = json.str("className", "class_name", "kelas", "class")
        if (direct.isNotBlank()) return direct
        val classObj = json.optJSONObject("class") ?: json.optJSONObject("kelas")
        val nested = classObj?.str("name", "className", "nama") ?: ""
        return nested.takeIf { it.isNotBlank() }
    }

    private fun normalizeRole(raw: String): String = when (raw.trim().lowercase()) {
        "guru", "teacher" -> "guru"
        "admin", "administrator" -> "admin"
        else -> "taruna" // termasuk "siswa"/"student"/kosong
    }

    private fun parseToday(json: JSONObject): TodayResult {
        val rootJson = json.optJSONObject("data") ?: json
        val settingsJson = rootJson.optJSONObject("settings")
            ?: rootJson.optJSONObject("pengaturan") ?: JSONObject()
        return TodayResult(
            date = rootJson.str("date", "tanggal"),
            settings = SchoolSettings(
                schoolName = settingsJson.str("schoolName", "namaSekolah")
                    .ifBlank { "SMKN 2 Subang" },
                timezone = settingsJson.str("timezone", "zonaWaktu")
                    .ifBlank { "Asia/Jakarta" },
                checkInOpensAt = settingsJson.str(
                    "checkInOpensAt", "check_in_opens_at", "jamMasukMulai",
                ).ifBlank { "06:10" },
                onTimeUntil = settingsJson.str(
                    "onTimeUntil", "on_time_until", "batasTepatWaktu",
                ).ifBlank { "07:30" },
                checkOutOpensAt = settingsJson.str(
                    "checkOutOpensAt", "check_out_opens_at", "jamPulangMulai",
                ).ifBlank { "15:30" },
                radiusMeters = settingsJson.doubleOf(
                    "radiusMeters", "radius_m", "radius",
                ) ?: 150.0,
                schoolLocationSet = settingsJson.boolOf(
                    "schoolLocationSet", "school_location_set", "locationSet",
                ) ?: (settingsJson.doubleOf("latitude", "schoolLatitude") != null),
            ),
            records = parseRecordArray(
                rootJson.arrayOf("records", "items", "attendance", "data"),
            ),
        )
    }

    private fun parseRecordList(json: JSONObject): List<AttendanceRecord> {
        val array = json.arrayOf(
            "records", "items", "data", "attendance", "history", "riwayat",
        ) ?: return emptyList()
        return parseRecordArray(array)
    }

    private fun parseRecordArray(array: JSONArray?): List<AttendanceRecord> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { add(parseRecord(it)) }
            }
        }
    }

    private fun parseRecord(json: JSONObject): AttendanceRecord {
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("taruna")
        val type = normalizeType(json.str("type", "jenis", "kind"))
        val recordedAt = json.str(
            "recordedAt", "recorded_at", "createdAt", "created_at",
            "timestamp", "waktu", "time",
        )
        val explicitPhoto = json.boolOf("hasPhoto", "has_photo", "photoAvailable")
        val photoRef = json.str("photoUrl", "photo_url", "photo", "photoId", "selfieUrl")
        return AttendanceRecord(
            id = json.str("id", "attendanceId", "recordId"),
            date = json.str("date", "tanggal").ifBlank { recordedAt.take(10) },
            type = type,
            recordedAt = recordedAt,
            status = normalizeStatus(json.str("status", "keterangan")),
            distanceMeters = json.doubleOf(
                "distanceMeters", "distance_m", "distance", "jarakMeter",
            ) ?: 0.0,
            isSuspicious = json.boolOf(
                "isSuspicious", "is_suspicious", "suspicious", "mockLocation",
            ) ?: false,
            userId = json.str("userId", "user_id")
                .ifBlank { userJson?.str("id", "userId") ?: "" },
            userName = json.str("userName", "name", "nama")
                .ifBlank { userJson?.str("name", "nama") ?: "" },
            userNit = json.str("userNit", "nit")
                .ifBlank { userJson?.str("nit", "username") ?: "" },
            className = classNameOf(json)
                ?: userJson?.let { classNameOf(it) },
            hasPhoto = explicitPhoto
                ?: (photoRef.isNotBlank() || type == "masuk" || type == "pulang"),
            note = json.str("note", "catatan", "keteranganGuru")
                .takeIf { it.isNotBlank() },
        )
    }

    private fun normalizeType(raw: String): String =
        when (raw.trim().lowercase().replace('-', '_').replace(' ', '_')) {
            "masuk", "check_in", "checkin", "in", "datang" -> "masuk"
            "pulang", "check_out", "checkout", "out" -> "pulang"
            else -> raw.trim().lowercase()
        }

    private fun normalizeStatus(raw: String): String =
        when (raw.trim().lowercase().replace('-', '_').replace(' ', '_')) {
            "alpha", "absent", "tidak_hadir" -> "alfa"
            "on_time", "ontime", "present" -> "tepat_waktu"
            "late" -> "terlambat"
            "needs_verification", "pending_verification" -> "perlu_verifikasi"
            else -> raw.trim().lowercase().replace('-', '_').replace(' ', '_')
        }

    private fun parseStatistics(
        json: JSONObject,
        fallbackFrom: String,
        fallbackTo: String,
    ): AttendanceStatistics {
        val rootJson = json.optJSONObject("statistics")
            ?: json.optJSONObject("statistik")
            ?: json.optJSONObject("data")
            ?: json
        val hadir = rootJson.intOf("hadir", "present", "tepatWaktu", "tepat_waktu")
        val terlambat = rootJson.intOf("terlambat", "late", "telat")
        val izin = rootJson.intOf("izin", "leave")
        val sakit = rootJson.intOf("sakit", "sick")
        val alfa = rootJson.intOf("alfa", "alpha", "absent")
        val total = rootJson.intOf("total", "totalHari", "schoolDays", "totalDays")
            .takeIf { it > 0 } ?: (hadir + terlambat + izin + sakit + alfa)
        val rawPercentage = rootJson.doubleOf(
            "percentage", "persentase", "percent", "attendancePercentage",
        )
        val percentage = when {
            rawPercentage == null ->
                if (total > 0) (hadir + terlambat) * 100.0 / total else 0.0
            rawPercentage in 0.0..1.0 && rawPercentage > 0.0 && total > 1 ->
                rawPercentage * 100.0
            else -> rawPercentage
        }
        return AttendanceStatistics(
            from = rootJson.str("from", "startDate", "tanggalMulai")
                .ifBlank { fallbackFrom },
            to = rootJson.str("to", "endDate", "tanggalSelesai")
                .ifBlank { fallbackTo },
            hadir = hadir,
            terlambat = terlambat,
            izin = izin,
            sakit = sakit,
            alfa = alfa,
            total = total,
            percentage = percentage,
        )
    }

    private fun parseLeaveList(json: JSONObject): List<LeaveRequest> {
        val array = json.arrayOf(
            "requests", "items", "data", "leaveRequests", "pengajuan", "izin",
        ) ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { add(parseLeave(it)) }
            }
        }
    }

    private fun parseLeave(json: JSONObject): LeaveRequest {
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("taruna")
        return LeaveRequest(
            id = json.str("id", "leaveRequestId", "requestId"),
            date = json.str("date", "tanggal", "leaveDate").take(10),
            kind = when (json.str("kind", "type", "jenis").trim().lowercase()) {
                "sakit", "sick" -> "sakit"
                else -> "izin"
            },
            reason = json.str("reason", "alasan", "keterangan"),
            status = normalizeLeaveStatus(json.str("status")),
            note = json.str("note", "catatan", "reviewNote", "keteranganGuru")
                .takeIf { it.isNotBlank() },
            createdAt = json.str("createdAt", "created_at", "submittedAt"),
            userName = json.str("userName", "name", "nama")
                .ifBlank { userJson?.str("name", "nama") ?: "" },
            userNit = json.str("userNit", "nit")
                .ifBlank { userJson?.str("nit", "username") ?: "" },
            className = classNameOf(json) ?: userJson?.let { classNameOf(it) },
        )
    }

    private fun normalizeLeaveStatus(raw: String): String =
        when (raw.trim().lowercase().replace('-', '_').replace(' ', '_')) {
            "pending", "menunggu", "waiting", "diajukan", "" -> "menunggu"
            "approved", "disetujui", "setuju", "diterima" -> "disetujui"
            "rejected", "ditolak", "tolak" -> "ditolak"
            else -> raw.trim().lowercase()
        }

    private fun parseReportRow(json: JSONObject): ClassReportRow {
        val userJson = json.optJSONObject("user") ?: json.optJSONObject("taruna")
        val stats = parseStatistics(json, "", "")
        return ClassReportRow(
            nit = json.str("nit", "userNit")
                .ifBlank { userJson?.str("nit", "username") ?: "" },
            name = json.str("name", "nama", "userName")
                .ifBlank { userJson?.str("name", "nama") ?: "" },
            hadir = stats.hadir,
            terlambat = stats.terlambat,
            izin = stats.izin,
            sakit = stats.sakit,
            alfa = stats.alfa,
            total = stats.total,
            percentage = stats.percentage,
        )
    }

    private fun parseLocationSettings(json: JSONObject): LocationSettings {
        val rootJson = json.optJSONObject("location")
            ?: json.optJSONObject("settings")
            ?: json.optJSONObject("data")
            ?: json
        return LocationSettings(
            schoolName = rootJson.str("schoolName", "namaSekolah", "locationName", "name")
                .ifBlank { "SMKN 2 Subang" },
            latitude = rootJson.doubleOf(
                "latitude", "lat", "schoolLatitude", "school_latitude",
            ),
            longitude = rootJson.doubleOf(
                "longitude", "lng", "lon", "schoolLongitude", "school_longitude",
            ),
            radiusMeters = rootJson.doubleOf("radiusMeters", "radius_m", "radius")
                ?: 150.0,
            checkInOpensAt = rootJson.str(
                "checkInOpensAt", "check_in_opens_at", "jamMasukMulai", "jamMasuk",
            ).ifBlank { "06:10" },
            onTimeUntil = rootJson.str(
                "onTimeUntil", "on_time_until", "batasTepatWaktu", "jamTerlambat",
            ).ifBlank { "07:30" },
            checkOutOpensAt = rootJson.str(
                "checkOutOpensAt", "check_out_opens_at", "jamPulangMulai", "jamPulang",
            ).ifBlank { "15:30" },
            timezone = rootJson.str("timezone", "zonaWaktu").ifBlank { "Asia/Jakarta" },
        )
    }

    private fun initialPasswordOf(json: JSONObject): String? {
        val direct = json.str(
            "initialPassword", "temporaryPassword", "tempPassword",
            "passwordAwal", "newPassword", "password",
        )
        if (direct.isNotBlank()) return direct
        val nested = json.optJSONObject("data") ?: json.optJSONObject("user")
        val nestedValue = nested?.str(
            "initialPassword", "temporaryPassword", "passwordAwal", "password",
        ) ?: ""
        return nestedValue.takeIf { it.isNotBlank() }
    }
}

// ---------- Pembaca field toleran (dipakai ApiClient saja) ----------

/** String dari kunci pertama yang ada & tidak kosong; angka ikut terbaca. */
private fun JSONObject.str(vararg keys: String): String {
    for (key in keys) {
        if (has(key) && !isNull(key)) {
            val value = opt(key)
            if (value is String && value.isNotBlank()) return value.trim()
            if (value is Number || value is Boolean) return value.toString()
        }
    }
    return ""
}

private fun JSONObject.intOf(vararg keys: String): Int {
    for (key in keys) {
        if (has(key) && !isNull(key)) {
            when (val value = opt(key)) {
                is Number -> return value.toInt()
                is String -> value.trim().toIntOrNull()?.let { return it }
                    ?: value.trim().toDoubleOrNull()?.let { return it.toInt() }
            }
        }
    }
    return 0
}

private fun JSONObject.doubleOf(vararg keys: String): Double? {
    for (key in keys) {
        if (has(key) && !isNull(key)) {
            when (val value = opt(key)) {
                is Number -> return value.toDouble()
                is String -> value.trim().replace(',', '.').toDoubleOrNull()
                    ?.let { return it }
            }
        }
    }
    return null
}

private fun JSONObject.boolOf(vararg keys: String): Boolean? {
    for (key in keys) {
        if (has(key) && !isNull(key)) {
            when (val value = opt(key)) {
                is Boolean -> return value
                is Number -> return value.toInt() != 0
                is String -> when (value.trim().lowercase()) {
                    "true", "1", "ya" -> return true
                    "false", "0", "tidak" -> return false
                }
            }
        }
    }
    return null
}

private fun JSONObject.arrayOf(vararg keys: String): JSONArray? {
    for (key in keys) {
        optJSONArray(key)?.let { return it }
    }
    // Daftar kadang terbungkus satu tingkat di {data: {records: [...]}}.
    val data = optJSONObject("data")
    if (data != null) {
        for (key in keys) {
            data.optJSONArray(key)?.let { return it }
        }
    }
    return null
}
