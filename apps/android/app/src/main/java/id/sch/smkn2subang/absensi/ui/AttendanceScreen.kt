package id.sch.smkn2subang.absensi.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import id.sch.smkn2subang.absensi.camera.SelfieCamera
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.LocalSettings
import id.sch.smkn2subang.absensi.data.LocationSettings
import id.sch.smkn2subang.absensi.data.SchoolSettings
import id.sch.smkn2subang.absensi.data.Session
import id.sch.smkn2subang.absensi.location.LocationException
import id.sch.smkn2subang.absensi.location.LocationFix
import id.sch.smkn2subang.absensi.location.LocationPermissions
import id.sch.smkn2subang.absensi.location.LocationProvider
import id.sch.smkn2subang.absensi.util.haversineMeters
import java.io.File
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.launch

// Palet persis core/theme.dart referensi Flutter.
private val AttBrand50 = Color(0xFFEEF7FF)
private val AttBrand600 = Color(0xFF1473E6)
private val AttBrand700 = Color(0xFF0E5BBD)
private val AttBrand900 = Color(0xFF0B2E59)
private val AttLeaf300 = Color(0xFF84D7A1)
private val AttLeaf400 = Color(0xFF4CBD78)
private val AttLeaf500 = Color(0xFF27A35A)
private val AttLeaf600 = Color(0xFF178447)
private val AttSlate50 = Color(0xFFF8FAFC)
private val AttSlate200 = Color(0xFFE2E8F0)
private val AttSlate300 = Color(0xFFCBD5E1)
private val AttSlate400 = Color(0xFF94A3B8)
private val AttSlate500 = Color(0xFF64748B)
private val AttSlate600 = Color(0xFF475569)
private val AttSlate700 = Color(0xFF334155)
private val AttSlate800 = Color(0xFF1E293B)
private val AttSlate900 = Color(0xFF0F172A)
private val AttEmeraldDark = Color(0xFF047857)
private val AttEmerald50 = Color(0xFFECFDF5)
private val AttAmberDark = Color(0xFFB45309)
private val AttAmber50 = Color(0xFFFFFBEB)
private val AttRoseDark = Color(0xFFBE123C)
private val AttRose50 = Color(0xFFFFF1F2)

/**
 * Alur absensi satu layar meniru absen_screen.dart: kepala dengan tombol
 * kembali + langkah Lokasi/Foto/Kirim, kartu lokasi berpratinjau gradien,
 * kartu kamera, lalu kartu kirim/sukses. Status akhir selalu keputusan
 * server; logika GPS/kamera/kirim tidak berubah.
 */
@Composable
fun AttendanceScreen(
    type: String, // "masuk" atau "pulang"
    session: Session,
    schoolSettings: SchoolSettings?,
    localSettings: LocalSettings,
    onSubmitted: () -> Unit,
    onBack: () -> Unit,
    onSwitchType: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val locationProvider = remember { LocationProvider(context) }

    var locationGranted by remember {
        mutableStateOf(LocationPermissions.hasAny(context))
    }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var locationRequested by rememberSaveable { mutableStateOf(false) }
    var cameraRequested by rememberSaveable { mutableStateOf(false) }

    var fix by remember { mutableStateOf<LocationFix?>(null) }
    var locating by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }

    var selfieFile by remember { mutableStateOf<File?>(null) }
    var capturedAt by remember { mutableStateOf<Instant?>(null) }

    var submitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    // Titik absen resmi dari server (GET /settings/location).
    var locationSettings by remember { mutableStateOf<LocationSettings?>(null) }
    var locationInfoMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        locationSettings = try {
            ApiClient(localSettings.baseUrl).locationSettings(session.token)
        } catch (e: Exception) {
            null // info titik bersifat tambahan; server tetap memeriksa radius
        }
    }

    // Berkas selfie sementara tidak boleh tertinggal di cache.
    val selfieFileState = rememberUpdatedState(selfieFile)
    DisposableEffect(Unit) {
        onDispose { selfieFileState.value?.delete() }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        locationGranted = results.values.any { it } ||
            LocationPermissions.hasAny(context)
        if (!locationGranted) {
            locationError =
                "Izin lokasi ditolak. Absensi membutuhkan lokasi untuk memeriksa " +
                    "taruna berada di radius sekolah."
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        cameraGranted = granted
    }

    val radius = locationSettings?.radiusMeters
        ?: schoolSettings?.radiusMeters ?: 150.0
    val schoolLatitude = locationSettings?.latitude ?: localSettings.schoolLatitude
    val schoolLongitude = locationSettings?.longitude ?: localSettings.schoolLongitude
    val previewDistance = if (fix != null && schoolLatitude != null &&
        schoolLongitude != null
    ) {
        haversineMeters(fix!!.latitude, fix!!.longitude, schoolLatitude, schoolLongitude)
    } else {
        null
    }
    val dalamRadius = previewDistance != null && previewDistance <= radius

    fun ambilLokasi() {
        locating = true
        locationError = null
        scope.launch {
            try {
                fix = locationProvider.currentLocation()
            } catch (e: LocationException) {
                locationError = e.message
            } catch (e: Exception) {
                locationError =
                    "Lokasi gagal diambil. Periksa GPS lalu coba lagi."
            } finally {
                locating = false
            }
        }
    }

    fun kirimAbsensi() {
        val currentFix = fix ?: return
        val file = selfieFile ?: return
        submitting = true
        submitError = null
        scope.launch {
            try {
                val result = ApiClient(localSettings.baseUrl)
                    .submitAttendance(
                        token = session.token,
                        type = type,
                        fix = currentFix,
                        selfieFile = file,
                        capturedAt = capturedAt ?: Instant.now(),
                    )
                successMessage =
                    "${result.message} Status: " +
                        "${statusLabel(result.record.status)}, " +
                        "jarak ${result.record.distanceMeters.toInt()} m " +
                        "dari titik sekolah."
                file.delete()
                selfieFile = null
                onSubmitted()
            } catch (e: ApiException) {
                submitError = e.message
            } catch (e: Exception) {
                submitError =
                    "Pengiriman gagal. Periksa internet lalu coba lagi. " +
                        "Absensi belum tersimpan."
            } finally {
                submitting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        // --- Kepala absen: kembali + judul + langkah ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            AttIconButton(
                icon = Icons.Rounded.ArrowBack,
                onClick = onBack,
                enabled = !submitting,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (type == "pulang") "Absen Pulang" else "Absen Masuk",
                    fontSize = 25.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.7).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AttSlate900,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Verifikasi lokasi dan foto selfie kamu",
                    fontSize = 13.sp,
                    color = AttSlate500,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        AttStepper(
            langkah = when {
                successMessage != null -> 4
                fix != null && selfieFile != null -> 3
                fix != null -> 2
                else -> 1
            },
        )
        Spacer(Modifier.height(18.dp))

        if (onSwitchType != null) {
            ChoiceChips(
                options = listOf("Absen Masuk", "Absen Pulang"),
                selected = if (type == "pulang") "Absen Pulang" else "Absen Masuk",
                onSelect = { label ->
                    onSwitchType(if (label == "Absen Pulang") "pulang" else "masuk")
                },
            )
            Spacer(Modifier.height(14.dp))
        }
        if (schoolSettings?.schoolLocationSet == false &&
            locationSettings?.latitude == null
        ) {
            MessageCard(
                "Titik koordinat sekolah belum diisi admin di server. " +
                    "Kirim absensi akan ditolak sampai admin mengisinya.",
                MessageKind.Warning,
            )
            Spacer(Modifier.height(14.dp))
        }

        // --- Langkah 1: lokasi ---
        AttCard(padding = 0) {
            AttLocationPreview(
                dalamRadius = dalamRadius,
                nama = locationSettings?.schoolName ?: "Lokasi sekolah",
            )
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "STATUS LOKASI",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = AttSlate400,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            when {
                                locating -> "Mencari lokasi…"
                                dalamRadius -> "Di dalam radius"
                                fix != null && previewDistance != null ->
                                    "Di luar radius"
                                fix != null -> "Lokasi siap"
                                else -> "Lokasi belum siap"
                            },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AttSlate900,
                        )
                    }
                    AttIconButton(
                        icon = Icons.Rounded.Refresh,
                        onClick = { ambilLokasi() },
                        enabled = locationGranted && !locating &&
                            !submitting && successMessage == null,
                        loading = locating,
                    )
                }
                Spacer(Modifier.height(14.dp))

                when {
                    !locationGranted -> {
                        Text(
                            "Aplikasi membutuhkan izin lokasi hanya untuk " +
                                "memeriksa posisi saat absensi.",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = AttSlate500,
                        )
                        Spacer(Modifier.height(14.dp))
                        AttPrimaryButton(
                            text = "Izinkan Lokasi",
                            onClick = {
                                locationRequested = true
                                locationLauncher.launch(LocationPermissions.required)
                            },
                        )
                        if (locationRequested && isPermanentlyDenied(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            )
                        ) {
                            Spacer(Modifier.height(8.dp))
                            AttOutlinedButton(
                                text = "Buka Pengaturan Aplikasi",
                                onClick = { openAppSettings(context) },
                            )
                        }
                    }
                    else -> {
                        val current = fix
                        if (locationError != null) {
                            AttInfoNote(
                                icon = Icons.Rounded.WarningAmber,
                                text = locationError!!,
                                color = AttRoseDark,
                                background = AttRose50,
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AttFieldValue(
                                label = "Jarak ke titik absen",
                                value = previewDistance?.let {
                                    attDistanceLabel(it)
                                } ?: "—",
                                modifier = Modifier.weight(1f),
                            )
                            AttFieldValue(
                                label = "Akurasi GPS",
                                value = current?.let {
                                    "±${it.accuracyMeters.toInt()} m"
                                } ?: "—",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AttFieldValue(
                            label = "Koordinat perangkat",
                            value = current?.let {
                                String.format(
                                    Locale.US,
                                    "%.6f, %.6f",
                                    it.latitude,
                                    it.longitude,
                                )
                            } ?: "—",
                        )
                        Spacer(Modifier.height(8.dp))
                        AttFieldValue(
                            label = "Titik absen",
                            value = if (schoolLatitude != null &&
                                schoolLongitude != null
                            ) {
                                String.format(
                                    Locale.US,
                                    "%.6f, %.6f",
                                    schoolLatitude,
                                    schoolLongitude,
                                ) + " · radius ${radius.toInt()} m"
                            } else {
                                "Belum diatur admin · radius ${radius.toInt()} m"
                            },
                        )
                        locationSettings?.let { point ->
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AttFieldValue(
                                    label = "Jam masuk",
                                    value = "${timeLabel(point.checkInOpensAt)} – " +
                                        "tepat waktu s.d. " +
                                        timeLabel(point.onTimeUntil),
                                    modifier = Modifier.weight(1f),
                                )
                                AttFieldValue(
                                    label = "Jam pulang",
                                    value = "dibuka ${timeLabel(point.checkOutOpensAt)}",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (current != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Umur lokasi ${current.ageSeconds} detik" +
                                    if (current.fromLastKnown) {
                                        " (lokasi terakhir)"
                                    } else {
                                        ""
                                    },
                                fontSize = 11.sp,
                                color = AttSlate400,
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (dalamRadius) AttEmerald50 else AttAmber50,
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    when {
                                        previewDistance == null ->
                                            "Jarak ke titik absen belum bisa dihitung. " +
                                                "Server tetap memeriksa radius saat kirim."
                                        dalamRadius ->
                                            "Kamu berada ${attDistanceLabel(previewDistance!!)} " +
                                                "dari titik absen (radius ${radius.toInt()} m)."
                                        else ->
                                            "Kamu berada ${attDistanceLabel(previewDistance!!)} " +
                                                "dari titik absen (radius ${radius.toInt()} m). " +
                                                "Mendekat ke sekolah lalu perbarui lokasi."
                                    },
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (dalamRadius) {
                                        AttEmeraldDark
                                    } else {
                                        AttAmberDark
                                    },
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row {
                                TextButton(
                                    onClick = {
                                        val targetLat = schoolLatitude ?: current.latitude
                                        val targetLng = schoolLongitude ?: current.longitude
                                        try {
                                            val uri = Uri.parse(
                                                "geo:$targetLat,$targetLng" +
                                                    "?q=$targetLat,$targetLng" +
                                                    "(Titik%20Absen%20SMKN%202%20Subang)",
                                            )
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, uri),
                                            )
                                        } catch (e: Exception) {
                                            locationError =
                                                "Tidak ada aplikasi peta di HP ini."
                                        }
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.Map,
                                        contentDescription = null,
                                        tint = AttSlate600,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Lihat di peta",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AttSlate600,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val info = buildString {
                                            appendLine("Info lokasi absensi STEMPERT")
                                            appendLine(
                                                "Koordinat perangkat: " +
                                                    String.format(
                                                        Locale.US,
                                                        "%.6f, %.6f",
                                                        current.latitude,
                                                        current.longitude,
                                                    ),
                                            )
                                            appendLine(
                                                "Akurasi GPS: " +
                                                    "±${current.accuracyMeters.toInt()} m",
                                            )
                                            if (schoolLatitude != null &&
                                                schoolLongitude != null
                                            ) {
                                                appendLine(
                                                    "Titik absen: " +
                                                        String.format(
                                                            Locale.US,
                                                            "%.6f, %.6f",
                                                            schoolLatitude,
                                                            schoolLongitude,
                                                        ),
                                                )
                                            }
                                            previewDistance?.let {
                                                appendLine(
                                                    "Jarak ke titik absen: " +
                                                        "${it.toInt()} m " +
                                                        "(radius ${radius.toInt()} m)",
                                                )
                                            }
                                        }
                                        clipboard.setText(AnnotatedString(info))
                                        locationInfoMessage =
                                            "Info lokasi tersalin. Tempel di chat " +
                                                "untuk dibagikan."
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = AttSlate600,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Salin info lokasi",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AttSlate600,
                                    )
                                }
                            }
                            if (!locationInfoMessage.isNullOrBlank()) {
                                MessageCard(locationInfoMessage, MessageKind.Success)
                                Spacer(Modifier.height(10.dp))
                            }
                            if (current.accuracyMeters > 100f) {
                                AttInfoNote(
                                    icon = Icons.Rounded.WarningAmber,
                                    text = "Akurasi terlalu rendah, server akan menolak. " +
                                        "Pindah ke area terbuka lalu perbarui lokasi.",
                                    color = AttRoseDark,
                                    background = AttRose50,
                                )
                                Spacer(Modifier.height(10.dp))
                            } else if (current.accuracyMeters > 50f) {
                                AttInfoNote(
                                    icon = Icons.Rounded.WarningAmber,
                                    text = "Akurasi GPS rendah " +
                                        "(±${current.accuracyMeters.toInt()} m). " +
                                        "Aktifkan izin lokasi presisi dan GPS " +
                                        "akurasi tinggi, lalu segarkan lokasi. " +
                                        "Absensi mungkin ditandai perlu " +
                                        "verifikasi guru.",
                                    color = AttAmberDark,
                                    background = AttAmber50,
                                )
                                Spacer(Modifier.height(4.dp))
                                TextButton(
                                    onClick = { openAppSettings(context) },
                                ) {
                                    Icon(
                                        Icons.Outlined.Tune,
                                        contentDescription = null,
                                        tint = AttSlate600,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Buka pengaturan izin lokasi",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AttSlate600,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            if (current.isMock) {
                                AttInfoNote(
                                    icon = Icons.Rounded.WarningAmber,
                                    text = "Terdeteksi indikator lokasi palsu. Absensi akan " +
                                        "ditandai untuk verifikasi guru.",
                                    color = AttRoseDark,
                                    background = AttRose50,
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        AttPrimaryButton(
                            text = when {
                                locating -> "Mengambil lokasi…"
                                fix == null -> "Ambil Lokasi"
                                else -> "Perbarui Lokasi"
                            },
                            enabled = !locating && !submitting &&
                                successMessage == null,
                            loading = locating,
                            onClick = { ambilLokasi() },
                        )
                        if (!locationProvider.isLocationEnabled()) {
                            Spacer(Modifier.height(10.dp))
                            AttInfoNote(
                                icon = Icons.Rounded.WarningAmber,
                                text = "GPS/layanan lokasi perangkat sedang mati.",
                                color = AttRoseDark,
                                background = AttRose50,
                            )
                            Spacer(Modifier.height(8.dp))
                            AttOutlinedButton(
                                text = "Buka Pengaturan Lokasi",
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        AttInfoNote(
            icon = Icons.Outlined.Shield,
            text = "Lokasi hanya dipakai untuk memverifikasi jarak ke sekolah " +
                "saat absen. Pastikan GPS aktif dan izin lokasi diberikan.",
            color = AttBrand700,
            background = AttBrand50,
        )
        Spacer(Modifier.height(16.dp))

        // --- Langkah 2: selfie ---
        AttCard(padding = 18) {
            AttSectionTitle(
                title = "Foto Selfie",
                description = "Posisikan wajah di dalam lingkaran, lalu ambil foto.",
            )
            if (!cameraGranted) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF020617))
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.NoPhotography,
                            contentDescription = null,
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Kamera belum diizinkan",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Aplikasi membutuhkan izin kamera untuk selfie " +
                                "langsung sebagai bukti kehadiran. Foto tidak " +
                                "disimpan ke galeri.",
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = AttSlate300,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                AttPrimaryButton(
                    text = "Izinkan Kamera",
                    onClick = {
                        cameraRequested = true
                        cameraLauncher.launch(Manifest.permission.CAMERA)
                    },
                )
                if (cameraRequested && isPermanentlyDenied(
                        context,
                        Manifest.permission.CAMERA,
                    )
                ) {
                    Spacer(Modifier.height(8.dp))
                    AttOutlinedButton(
                        text = "Buka Pengaturan Aplikasi",
                        onClick = { openAppSettings(context) },
                    )
                }
            } else {
                Box {
                    SelfieCamera(
                        enabled = !submitting && successMessage == null,
                        onSelfieReady = { file ->
                            selfieFile = file
                            capturedAt = if (file != null) Instant.now() else null
                            submitError = null
                        },
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "Kamera depan",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
                if (selfieFile != null) {
                    Spacer(Modifier.height(12.dp))
                    AttInfoNote(
                        icon = Icons.Outlined.CheckCircle,
                        text = "Foto siap dikirim. Pastikan wajah terlihat jelas.",
                        color = AttEmeraldDark,
                        background = AttEmerald50,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // --- Langkah 3: kirim / sukses ---
        val success = successMessage
        if (success != null) {
            AttCard(padding = 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(AttLeaf600, AttLeaf500),
                            ),
                        )
                        .padding(vertical = 38.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .border(
                                8.dp,
                                Color.White.copy(alpha = 0.15f),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Absen berhasil!",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Kehadiranmu sudah tercatat di sistem.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        success,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = AttSlate500,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(18.dp))
                    AttPrimaryButton(
                        text = "Kembali ke dashboard",
                        onClick = onBack,
                    )
                }
            }
        } else {
            AttCard(padding = 18) {
                AttSectionTitle(
                    title = "Kirim Absen",
                    description = "Periksa ringkasan sebelum mengirim.",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AttSlate50)
                        .padding(14.dp),
                ) {
                    AttSummaryRow(
                        "Lokasi",
                        locationSettings?.schoolName ?: "SMKN 2 Subang",
                    )
                    AttSummaryRow(
                        "Jarak",
                        previewDistance?.let { attDistanceLabel(it) } ?: "—",
                    )
                    AttSummaryRow(
                        "Akurasi",
                        fix?.let { "±${it.accuracyMeters.toInt()} m" } ?: "—",
                    )
                    AttSummaryRow(
                        "Foto selfie",
                        if (selfieFile != null) "Siap" else "Belum diambil",
                        last = true,
                    )
                }
                if (!submitError.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    ErrorText(submitError)
                }
                Spacer(Modifier.height(16.dp))
                AttPrimaryButton(
                    text = when {
                        submitting -> "Mengirim…"
                        submitError != null -> "Coba Kirim Lagi"
                        else -> "Kirim Absen"
                    },
                    icon = Icons.Outlined.FaceRetouchingNatural,
                    enabled = fix != null && selfieFile != null && !submitting,
                    loading = submitting,
                    onClick = { kirimAbsensi() },
                )
                if (fix == null || selfieFile == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Ambil lokasi dan selfie dulu sebelum mengirim.",
                        fontSize = 11.sp,
                        color = AttSlate500,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            AttOutlinedButton(
                text = "Kembali",
                enabled = !submitting,
                height = 46,
                onClick = onBack,
            )
        }
    }
}

private fun attDistanceLabel(meters: Double): String =
    if (meters >= 1000) {
        String.format(Locale.US, "%.1f km", meters / 1000)
            .replace('.', ',')
    } else {
        "${meters.toInt()} m"
    }

/** Langkah Lokasi/Foto/Kirim absen_screen.dart: lingkaran 27 + garis. */
@Composable
private fun AttStepper(langkah: Int) {
    val labels = listOf("Lokasi", "Foto", "Kirim")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val nomor = index + 1
            val selesai = langkah > nomor
            val aktif = langkah == nomor
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .height(1.dp)
                        .background(if (selesai) AttLeaf400 else AttSlate200),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(27.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                selesai -> AttLeaf500
                                aktif -> AttBrand900
                                else -> AttSlate200
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selesai) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Text(
                            nomor.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (aktif) Color.White else AttSlate500,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (aktif) AttBrand900 else AttSlate400,
                )
            }
        }
    }
}

/** Pratinjau lokasi: gradien brand900→brand600, grid, pin, chip nama. */
@Composable
private fun AttLocationPreview(dalamRadius: Boolean, nama: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .background(
                Brush.linearGradient(listOf(AttBrand900, AttBrand600)),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gap = 32.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(
                    Color.White.copy(alpha = 0.18f),
                    Offset(x, 0f),
                    Offset(x, size.height),
                    strokeWidth = 1f,
                )
                x += gap
            }
            var y = 0f
            while (y < size.height) {
                drawLine(
                    Color.White.copy(alpha = 0.18f),
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 1f,
                )
                y += gap
            }
        }
        Box(
            modifier = Modifier
                .size(84.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(
                    if (dalamRadius) {
                        AttLeaf400.copy(alpha = 0.15f)
                    } else {
                        Color.White.copy(alpha = 0.1f)
                    },
                )
                .border(
                    2.dp,
                    if (dalamRadius) {
                        AttLeaf300.copy(alpha = 0.7f)
                    } else {
                        Color.White.copy(alpha = 0.3f)
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        if (dalamRadius) {
                            AttLeaf500
                        } else {
                            Color.White.copy(alpha = 0.2f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(25.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.25f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                nama,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

/** AppCard referensi: putih radius 18 border slate200 tipis, clip isi. */
@Composable
private fun AttCard(padding: Int, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 5.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x0F0B2E59),
                spotColor = Color(0x0F0B2E59),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, AttSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(padding.dp),
    ) {
        content()
    }
}

@Composable
private fun AttSectionTitle(title: String, description: String? = null) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            title,
            fontSize = 16.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = FontWeight.ExtraBold,
            color = AttSlate900,
        )
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = AttSlate500,
            )
        }
    }
}

/** FieldValue ui.dart: kotak slate50 radius 14, label kapital, nilai. */
@Composable
private fun AttFieldValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AttSlate50)
            .padding(12.dp),
    ) {
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = AttSlate400,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AttSlate800,
        )
    }
}

/** InfoNote ui.dart: ikon + teks di kotak berwarna radius 16. */
@Composable
private fun AttInfoNote(
    icon: ImageVector,
    text: String,
    color: Color,
    background: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.dp, color.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontSize = 12.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Baris ringkas review referensi. */
@Composable
private fun AttSummaryRow(label: String, value: String, last: Boolean = false) {
    Row(
        modifier = Modifier.padding(bottom = if (last) 0.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 11.sp,
            color = AttSlate500,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AttSlate800,
        )
    }
}

/** Tombol ikon kotak putih 40 border slate200 radius 12. */
@Composable
private fun AttIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, AttSlate200, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled && !loading) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = AttBrand700,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) AttSlate500 else AttSlate300,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** FilledButton referensi setinggi 48, radius 10, brand900. */
@Composable
private fun AttPrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AttBrand900,
            contentColor = Color.White,
            disabledContainerColor = AttSlate200,
            disabledContentColor = AttSlate400,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AttOutlinedButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    height: Int = 46,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp),
    ) {
        Text(
            text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = AttSlate700,
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun isPermanentlyDenied(context: Context, permission: String): Boolean {
    val activity = context.findActivity() ?: return false
    val granted = ContextCompat.checkSelfPermission(context, permission) ==
        PackageManager.PERMISSION_GRANTED
    return !granted &&
        !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )
    context.startActivity(intent)
}
