package id.sch.smkn2subang.absensi.ui

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.LocationSettings
import id.sch.smkn2subang.absensi.data.Session
import id.sch.smkn2subang.absensi.location.LocationException
import id.sch.smkn2subang.absensi.location.LocationPermissions
import id.sch.smkn2subang.absensi.location.LocationProvider
import java.util.Locale
import kotlinx.coroutines.launch

// Palet persis core/theme.dart referensi Flutter.
private val Brand50 = Color(0xFFEEF7FF)
private val Brand500 = Color(0xFF2B91F7)
private val Brand600 = Color(0xFF1473E6)
private val Brand700 = Color(0xFF0E5BBD)
private val Brand900 = Color(0xFF0B2E59)
private val Leaf300 = Color(0xFF84D7A1)
private val Leaf400 = Color(0xFF4CBD78)
private val Leaf500 = Color(0xFF27A35A)
private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate400 = Color(0xFF94A3B8)
private val Slate500 = Color(0xFF64748B)
private val Slate700 = Color(0xFF334155)
private val Slate900 = Color(0xFF0F172A)
private val Emerald = Color(0xFF10B981)
private val EmeraldDark = Color(0xFF047857)
private val Emerald50 = Color(0xFFECFDF5)
private val SkyDark = Color(0xFF0369A1)
private val Sky50 = Color(0xFFF0F9FF)

/**
 * Pengaturan lokasi absen khusus admin meniru
 * pengaturan_lokasi_screen.dart: kartu form Titik Absen Sekolah,
 * kartu pratinjau peta gradien + grid, kartu info cara kerja radius.
 * Tiga jam aturan kita dan ambil titik dari GPS dipertahankan;
 * disimpan ke server lewat PATCH /admin/settings.
 */
@Composable
fun LocationSettingsScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationProvider = remember { LocationProvider(context) }

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    var schoolName by remember { mutableStateOf("SMKN 2 Subang") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var radius by remember { mutableStateOf("150") }
    var checkInOpensAt by remember { mutableStateOf("06:10") }
    var onTimeUntil by remember { mutableStateOf("07:30") }
    var checkOutOpensAt by remember { mutableStateOf("15:30") }

    fun applySettings(settings: LocationSettings) {
        schoolName = settings.schoolName
        latitude = settings.latitude?.let {
            String.format(Locale.US, "%.6f", it)
        } ?: ""
        longitude = settings.longitude?.let {
            String.format(Locale.US, "%.6f", it)
        } ?: ""
        radius = settings.radiusMeters.toInt().toString()
        checkInOpensAt = settings.checkInOpensAt
        onTimeUntil = settings.onTimeUntil
        checkOutOpensAt = settings.checkOutOpensAt
    }

    fun load() {
        loading = true
        scope.launch {
            try {
                val api = ApiClient(baseUrl)
                val settings = try {
                    api.adminSettings(session.token)
                } catch (e: ApiException) {
                    if (e.httpStatus == 401) throw e
                    // Cadangan: titik yang sama dari endpoint semua peran.
                    api.locationSettings(session.token)
                }
                applySettings(settings)
                errorMessage = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage =
                    "Pengaturan lokasi gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    var locationGranted by remember {
        mutableStateOf(LocationPermissions.hasAny(context))
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        locationGranted = results.values.any { it } ||
            LocationPermissions.hasAny(context)
        if (!locationGranted) {
            errorMessage = "Izin lokasi ditolak, titik tidak bisa diambil dari GPS HP ini."
        }
    }

    fun useMyLocation() {
        if (!locationGranted) {
            locationLauncher.launch(LocationPermissions.required)
            return
        }
        locating = true
        errorMessage = null
        scope.launch {
            try {
                val fix = locationProvider.currentLocation()
                latitude = String.format(Locale.US, "%.6f", fix.latitude)
                longitude = String.format(Locale.US, "%.6f", fix.longitude)
                successMessage = "Titik terisi dari GPS HP ini " +
                    "(akurasi ±${fix.accuracyMeters.toInt()} m). " +
                    "Periksa lalu simpan."
            } catch (e: LocationException) {
                errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Lokasi gagal diambil. Periksa GPS lalu coba lagi."
            } finally {
                locating = false
            }
        }
    }

    fun validTime(value: String): Boolean {
        val parts = value.trim().split(":")
        if (parts.size != 2) return false
        val hour = parts[0].toIntOrNull() ?: return false
        val minute = parts[1].toIntOrNull() ?: return false
        return hour in 0..23 && minute in 0..59
    }

    fun normalizeTime(value: String): String {
        val parts = value.trim().split(":")
        return String.format(
            Locale.US,
            "%02d:%02d",
            parts[0].toInt(),
            parts[1].toInt(),
        )
    }

    fun save() {
        val lat = latitude.trim().replace(',', '.').toDoubleOrNull()
        val lng = longitude.trim().replace(',', '.').toDoubleOrNull()
        val radiusValue = radius.trim().toDoubleOrNull()
        errorMessage = when {
            schoolName.isBlank() -> "Nama lokasi wajib diisi."
            lat == null || lat !in -90.0..90.0 ->
                "Latitude harus angka antara -90 dan 90."
            lng == null || lng !in -180.0..180.0 ->
                "Longitude harus angka antara -180 dan 180."
            radiusValue == null || radiusValue <= 0 ->
                "Radius harus angka lebih dari 0 meter."
            !validTime(checkInOpensAt) ->
                "Jam absen masuk harus format HH:mm, contoh 06:10."
            !validTime(onTimeUntil) ->
                "Batas tepat waktu harus format HH:mm, contoh 07:30."
            !validTime(checkOutOpensAt) ->
                "Jam absen pulang harus format HH:mm, contoh 15:30."
            else -> null
        }
        if (errorMessage == null && lat != null && lng != null &&
            radiusValue != null
        ) {
            saving = true
            successMessage = null
            scope.launch {
                try {
                    val saved = ApiClient(baseUrl).updateAdminSettings(
                        token = session.token,
                        settings = LocationSettings(
                            schoolName = schoolName.trim(),
                            latitude = lat,
                            longitude = lng,
                            radiusMeters = radiusValue,
                            checkInOpensAt = normalizeTime(checkInOpensAt),
                            onTimeUntil = normalizeTime(onTimeUntil),
                            checkOutOpensAt = normalizeTime(checkOutOpensAt),
                        ),
                    )
                    applySettings(saved)
                    successMessage =
                        "Pengaturan lokasi tersimpan di server."
                } catch (e: ApiException) {
                    if (e.httpStatus == 401) {
                        onUnauthorized()
                    } else {
                        errorMessage = e.message
                    }
                } catch (e: Exception) {
                    errorMessage =
                        "Pengaturan gagal disimpan. Periksa internet lalu coba lagi."
                } finally {
                    saving = false
                }
            }
        }
    }

    val latValue = latitude.trim().replace(',', '.').toDoubleOrNull()
    val lngValue = longitude.trim().replace(',', '.').toDoubleOrNull()
    val koordinatValid = latValue != null && lngValue != null &&
        latValue in -90.0..90.0 && lngValue in -180.0..180.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandBar()
        Column {
            Text(
                "Pengaturan Lokasi Absen",
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                color = Slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Atur titik pusat dan radius yang dipakai untuk " +
                    "memverifikasi lokasi siswa saat absen.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Slate500,
            )
        }

        MessageCard(successMessage, MessageKind.Success)
        MessageCard(errorMessage)

        if (loading) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SkeletonBox(64, 16)
                SkeletonBox(430, 18)
                SkeletonBox(430, 18)
            }
        } else {
            if (latitude.isBlank() || longitude.isBlank()) {
                MessageCard(
                    "Titik koordinat sekolah belum diisi. Absensi taruna " +
                        "akan ditolak server sampai titik ini disimpan.",
                    MessageKind.Warning,
                )
            }

            // Kartu form _kartuForm referensi.
            RefCard {
                RefSectionTitle(
                    title = "Titik Absen Sekolah",
                    description = "Perubahan langsung berlaku untuk absensi berikutnya.",
                )
                FieldLabel("Nama lokasi")
                OutlinedTextField(
                    value = schoolName,
                    onValueChange = { schoolName = it },
                    placeholder = {
                        Text("Nama lokasi absen", fontSize = 13.sp, color = Slate400)
                    },
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldHint("Contoh: Gerbang Utama SMKN 2 Subang")
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Latitude")
                        OutlinedTextField(
                            value = latitude,
                            onValueChange = { latitude = it },
                            placeholder = {
                                Text("-6.548016", fontSize = 13.sp, color = Slate400)
                            },
                            singleLine = true,
                            enabled = !saving,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = appFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FieldHint("Contoh: -6.548016")
                    }
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Longitude")
                        OutlinedTextField(
                            value = longitude,
                            onValueChange = { longitude = it },
                            placeholder = {
                                Text("107.735453", fontSize = 13.sp, color = Slate400)
                            },
                            singleLine = true,
                            enabled = !saving,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = appFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FieldHint("Contoh: 107.735453")
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Radius absen (meter)")
                        OutlinedTextField(
                            value = radius,
                            onValueChange = {
                                radius = it.filter { ch -> ch.isDigit() }
                            },
                            placeholder = {
                                Text("300", fontSize = 13.sp, color = Slate400)
                            },
                            singleLine = true,
                            enabled = !saving,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = appFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FieldHint("Radius tegas dari server, tanpa toleransi GPS.")
                    }
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Tepat waktu s.d.")
                        TimeField(
                            value = onTimeUntil,
                            enabled = !saving,
                            onPick = { onTimeUntil = it },
                        )
                        FieldHint("Absen setelah jam ini dicatat telat.")
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Absen masuk dibuka")
                        TimeField(
                            value = checkInOpensAt,
                            enabled = !saving,
                            onPick = { checkInOpensAt = it },
                        )
                        FieldHint("Jam mulai absen masuk (WIB).")
                    }
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Absen pulang dibuka")
                        TimeField(
                            value = checkOutOpensAt,
                            enabled = !saving,
                            onPick = { checkOutOpensAt = it },
                        )
                        FieldHint("Jam mulai absen pulang (WIB).")
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { useMyLocation() },
                    enabled = !locating && !saving,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Slate700,
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Slate200),
                    modifier = Modifier.height(42.dp),
                ) {
                    if (locating) {
                        CircularProgressIndicator(
                            color = Brand700,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Icon(
                            Icons.Outlined.MyLocation, contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (locating) "Mengambil GPS…" else "Pakai Lokasi Saya",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                FieldHint(
                    "Berdiri di titik tengah sekolah lalu ketuk " +
                        "“Pakai Lokasi Saya” untuk mengisi koordinat dari GPS.",
                )
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Button(
                        onClick = { save() },
                        enabled = !saving,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Brand900,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.height(42.dp),
                    ) {
                        if (saving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp),
                            )
                        } else {
                            Icon(
                                Icons.Outlined.Save, contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (saving) "Menyimpan…" else "Simpan pengaturan",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Kartu pratinjau _kartuPratinjau referensi.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xCCE2E8F0), RoundedCornerShape(18.dp)),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(start = 18.dp, top = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Pratinjau titik absen",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Slate900,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (koordinatValid && latValue != null && lngValue != null) {
                                    String.format(
                                        Locale.US, "%.7f, %.7f", latValue, lngValue,
                                    )
                                } else {
                                    "Koordinat belum valid"
                                },
                                fontSize = 10.sp,
                                color = Slate500,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Sky50)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                "${radius.ifEmpty { "—" }} m",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                                color = SkyDark,
                            )
                        }
                    }
                    MapPreview(
                        valid = koordinatValid,
                        radiusText = radius.ifEmpty { "0" },
                        nama = schoolName,
                    )
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(start = 18.dp, top = 12.dp, end = 18.dp, bottom = 14.dp),
                    ) {
                        TextButton(
                            onClick = {
                                val lat = latitude.trim().replace(',', '.')
                                val lng = longitude.trim().replace(',', '.')
                                try {
                                    val uri = Uri.parse(
                                        "geo:$lat,$lng?q=$lat,$lng" +
                                            "(Titik%20Absen%20SMKN%202%20Subang)",
                                    )
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, uri),
                                    )
                                } catch (e: Exception) {
                                    errorMessage =
                                        "Tidak ada aplikasi peta di HP ini."
                                }
                            },
                            enabled = latitude.isNotBlank() && longitude.isNotBlank(),
                            contentPadding = androidx.compose.foundation.layout
                                .PaddingValues(0.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Map, contentDescription = null,
                                tint = Brand700, modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Buka di Google Maps",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Brand700,
                            )
                        }
                    }
                }
            }

            // Kartu info _kartuInfo referensi.
            RefCard {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier.size(38.dp)
                            .clip(RoundedCornerShape(12.dp)).background(Emerald50),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Shield, contentDescription = null,
                            tint = EmeraldDark, modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Cara kerja radius",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Slate900,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Server menghitung jarak koordinat siswa ke titik ini. " +
                                "Absen diterima bila jarak tidak melebihi radius. " +
                                "Gunakan radius yang cukup untuk area sekolah, " +
                                "tetapi tidak terlalu besar.",
                            fontSize = 10.sp,
                            lineHeight = 16.sp,
                            color = Slate500,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                InfoBaris(
                    Icons.Outlined.CheckCircle, Emerald,
                    "Perubahan langsung dipakai absensi berikutnya.",
                )
                Spacer(Modifier.height(8.dp))
                InfoBaris(
                    Icons.Rounded.Refresh, Brand500,
                    "Dashboard siswa memuat ulang titik absen setelah halaman dibuka.",
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecondaryButton(
                text = "Kembali",
                modifier = Modifier.weight(1f),
                onClick = onBack,
            )
            SecondaryButton(
                text = "Muat Ulang",
                modifier = Modifier.weight(1f),
                onClick = { load() },
            )
        }
    }
}

@Composable
private fun RefCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, Color(0xCCE2E8F0), RoundedCornerShape(18.dp))
            .padding(20.dp),
    ) {
        Column { content() }
    }
}

@Composable
private fun RefSectionTitle(title: String, description: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(
            title,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.2).sp,
            color = Slate900,
        )
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(description, fontSize = 11.5.sp, lineHeight = 17.sp, color = Slate500)
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = Slate500,
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun FieldHint(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(text, fontSize = 11.sp, color = Slate400)
}

/** _BidangJam referensi: kotak slate50 radius12, ikon jam + chevron. */
@Composable
private fun TimeField(value: String, enabled: Boolean, onPick: (String) -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Slate50)
            .border(1.dp, Slate200, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) {
                val parts = value.split(":")
                val hour = parts.getOrNull(0)?.toIntOrNull() ?: 6
                val minute = parts.getOrNull(1)?.toIntOrNull() ?: 10
                TimePickerDialog(
                    context,
                    { _, pickedHour, pickedMinute ->
                        onPick(
                            String.format(
                                Locale.US, "%02d:%02d", pickedHour, pickedMinute,
                            ),
                        )
                    },
                    hour,
                    minute,
                    true,
                ).show()
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Schedule, contentDescription = null,
            tint = Slate400, modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Slate700,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Rounded.ExpandMore, contentDescription = null,
            tint = Slate400, modifier = Modifier.size(16.dp),
        )
    }
}

/** _PetaPratinjau referensi: gradien brand, grid, lingkaran radius, pin. */
@Composable
private fun MapPreview(valid: Boolean, radiusText: String, nama: String) {
    if (!valid) {
        Box(
            modifier = Modifier.fillMaxWidth().height(252.dp).background(Slate50),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Masukkan koordinat yang valid untuk melihat peta.",
                fontSize = 11.sp,
                color = Slate400,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(252.dp)
            .background(
                Brush.linearGradient(
                    colors = listOf(Brand900, Brand600),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val gap = 30.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(
                    Color.White.copy(alpha = 0.15f),
                    Offset(x, 0f),
                    Offset(x, size.height),
                    strokeWidth = 1f,
                )
                x += gap
            }
            var y = 0f
            while (y < size.height) {
                drawLine(
                    Color.White.copy(alpha = 0.15f),
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 1f,
                )
                y += gap
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.size(150.dp).clip(CircleShape)
                    .background(Leaf400.copy(alpha = 0.12f))
                    .border(1.dp, Leaf300.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.size(82.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(CircleShape)
                            .background(Leaf500),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.LocationOn, contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier.align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.3f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                nama.ifEmpty { "Titik absen" },
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        Box(
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.3f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                "Radius $radiusText m",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun InfoBaris(icon: ImageVector, warna: Color, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Slate50)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = warna, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            color = Slate500,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SkeletonBox(heightDp: Int, radiusDp: Int) {
    Box(
        Modifier.fillMaxWidth().height(heightDp.dp)
            .clip(RoundedCornerShape(radiusDp.dp)).background(Slate100),
    )
}
