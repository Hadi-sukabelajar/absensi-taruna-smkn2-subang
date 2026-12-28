package id.sch.smkn2subang.absensi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.AttendanceRecord
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

/**
 * Daftar absensi guru/admin per tanggal & kelas dengan gaya visual
 * redesign STEMPERT (mockup `Guru: Absensi kelas`): kepala ber-eyebrow,
 * ubin statistik, pencarian + filter tanggal/kelas, kartu daftar
 * beravatar + [AttendanceStatusPill], sheet foto selfie dan sheet
 * koreksi status. Guru hanya melihat kelasnya (ditegakkan server).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAttendanceScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var date by remember { mutableStateOf(todayJakarta()) }
    var classes by remember { mutableStateOf<List<String>>(emptyList()) }
    var classLabel by remember {
        mutableStateOf(session.user.className ?: "Semua kelas")
    }
    var search by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var records by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }

    var photoRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoLoading by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    var correcting by remember { mutableStateOf<AttendanceRecord?>(null) }

    fun selectedClass(): String? =
        classLabel.takeIf { it.isNotBlank() && it != "Semua kelas" }

    fun load() {
        loading = true
        scope.launch {
            try {
                val api = ApiClient(baseUrl)
                if (classes.isEmpty()) {
                    classes = try {
                        api.classes(session.token)
                    } catch (e: ApiException) {
                        if (e.httpStatus == 401) throw e
                        emptyList()
                    }
                }
                records = api.adminAttendance(
                    session.token,
                    isoDate(date),
                    selectedClass(),
                ).sortedWith(
                    compareBy<AttendanceRecord> { it.className ?: "" }
                        .thenBy { it.userName }
                        .thenBy { it.recordedAt },
                )
                errorMessage = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Daftar absensi gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(date, classLabel) { load() }

    fun openPhoto(record: AttendanceRecord) {
        photoRecord = record
        photoBitmap = null
        photoError = null
        photoLoading = true
        scope.launch {
            try {
                val bytes = ApiClient(baseUrl).attendancePhoto(session.token, record.id)
                photoBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (photoBitmap == null) {
                    photoError = "Foto tidak dapat ditampilkan."
                }
            } catch (e: ApiException) {
                if (e.httpStatus == 401) {
                    photoRecord = null
                    onUnauthorized()
                } else {
                    photoError = e.message
                }
            } catch (e: Exception) {
                photoError = "Foto gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                photoLoading = false
            }
        }
    }

    val visible = records.filter { record ->
        search.isBlank() ||
            record.userName.contains(search, ignoreCase = true) ||
            record.userNit.contains(search, ignoreCase = true)
    }
    val hadirCount = records.count { it.status == "tepat_waktu" || it.status == "hadir" }
    val terlambatCount = records.count { it.status == "terlambat" }
    val verifikasiCount = records.count { it.status == "perlu_verifikasi" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandBar()
        AppPageHeader(
            eyebrow = formatDateLongId(isoDate(date)).uppercase(),
            title = "Daftar Absensi",
            description = if (session.user.isAdmin) {
                "Catatan absensi taruna semua kelas pada tanggal terpilih."
            } else {
                "Catatan absensi kelas " +
                    (session.user.className ?: "yang kamu kelola") +
                    " pada tanggal terpilih."
            },
            bottomPadding = 0.dp,
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                Icons.Outlined.CheckCircle, "Hadir", "$hadirCount",
                Modifier.weight(1f), tone = StatTone.Green,
            )
            StatTile(
                Icons.Rounded.Schedule, "Terlambat", "$terlambatCount",
                Modifier.weight(1f), tone = StatTone.Amber,
            )
            StatTile(
                Icons.Outlined.FactCheck, "Perlu verifikasi", "$verifikasiCount",
                Modifier.weight(1f), tone = StatTone.Brand,
            )
        }

        MessageCard(successMessage, MessageKind.Success)

        Column {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text("Cari nama atau NIT", fontSize = 13.sp, color = AppColors.slate400)
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search, contentDescription = null,
                        tint = AppColors.slate400, modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = AppColors.slate400,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppField(label = "Tanggal", modifier = Modifier.weight(1f)) {
                    DateField(
                        label = "",
                        date = date,
                        onDateChange = { date = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AppField(label = "Kelas", modifier = Modifier.weight(1f)) {
                    SimpleDropdown(
                        label = "",
                        value = classLabel,
                        options = listOf("Semua kelas") + classes,
                        onSelect = { classLabel = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        AppCard {
            Column(Modifier.fillMaxWidth()) {
                SectionTitle(
                    title = "Catatan Absensi",
                    description = "${visible.size} catatan ditampilkan",
                )
                when {
                    loading -> {
                        repeat(4) { index ->
                            if (index > 0) Spacer(Modifier.height(10.dp))
                            AppSkeleton(height = 132.dp, radius = 16.dp)
                        }
                    }
                    errorMessage != null && records.isEmpty() -> {
                        ErrorState(
                            message = errorMessage.orEmpty(),
                            title = "Gagal memuat daftar absensi",
                            onRetry = { load() },
                        )
                    }
                    visible.isEmpty() -> {
                        if (errorMessage != null) MessageCard(errorMessage)
                        EmptyState(
                            icon = Icons.Outlined.Description,
                            title = "Belum ada absensi",
                            description = if (search.isNotEmpty()) {
                                "Coba kata kunci lain."
                            } else {
                                "Tidak ada catatan pada tanggal dan kelas ini."
                            },
                        )
                    }
                    else -> {
                        if (errorMessage != null) {
                            MessageCard(errorMessage)
                            Spacer(Modifier.height(10.dp))
                        }
                        visible.forEachIndexed { index, record ->
                            if (index > 0) Spacer(Modifier.height(10.dp))
                            AttendanceCard(
                                record = record,
                                onPhoto = { openPhoto(record) },
                                onCorrect = { correcting = record },
                            )
                        }
                    }
                }
            }
        }

        SecondaryButton(
            text = "Muat Ulang",
            modifier = Modifier.fillMaxWidth(),
            onClick = { load() },
        )
    }

    // Sheet foto selfie (pola showAppSheet referensi).
    photoRecord?.let { record ->
        ModalBottomSheet(
            onDismissRequest = { photoRecord = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                Box(
                    Modifier.padding(top = 10.dp).size(width = 42.dp, height = 4.dp)
                        .clip(RoundedCornerShape(99.dp)).background(AppColors.slate200),
                )
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 20.dp, top = 16.dp, end = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Selfie ${record.userName.ifBlank { "taruna" }}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.W800,
                        color = AppColors.slate900,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        buildString {
                            append(
                                when (record.type) {
                                    "masuk" -> "Absen masuk"
                                    "pulang" -> "Absen pulang"
                                    else -> "Absensi"
                                },
                            )
                            append(" · ${formatDateId(record.date)}")
                            if (record.recordedAt.isNotBlank()) {
                                append(" pukul ${recordedTimeLabel(record.recordedAt)}")
                            }
                            append(" · ${statusLabel(record.status)}")
                        },
                        fontSize = 12.sp,
                        color = AppColors.slate500,
                    )
                }
                IconButton(onClick = { photoRecord = null }) {
                    Icon(
                        Icons.Rounded.Close, contentDescription = "Tutup",
                        tint = AppColors.slate400, modifier = Modifier.size(20.dp),
                    )
                }
            }
            HorizontalDivider(color = AppColors.slate100)
            Box(
                Modifier.fillMaxWidth()
                    .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
            ) {
                when {
                    photoLoading -> Box(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = AppColors.brand700)
                    }
                    photoError != null -> MessageCard(photoError)
                    photoBitmap != null -> Image(
                        bitmap = photoBitmap!!.asImageBitmap(),
                        contentDescription = "Foto selfie absensi",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
            }
            HorizontalDivider(color = AppColors.slate100)
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                SecondaryButton(
                    text = "Tutup",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { photoRecord = null },
                )
            }
        }
    }

    // Sheet koreksi status.
    correcting?.let { record ->
        CorrectStatusSheet(
            record = record,
            onDismiss = { correcting = null },
            onSubmit = { status, note ->
                correcting = null
                scope.launch {
                    try {
                        successMessage = ApiClient(baseUrl).patchAttendance(
                            token = session.token,
                            recordId = record.id,
                            status = status,
                            note = note,
                        )
                        errorMessage = null
                        load()
                    } catch (e: ApiException) {
                        if (e.httpStatus == 401) {
                            onUnauthorized()
                        } else {
                            errorMessage = e.message
                        }
                    } catch (e: Exception) {
                        errorMessage =
                            "Koreksi gagal disimpan. Periksa internet lalu coba lagi."
                    }
                }
            },
        )
    }
}

/** Kartu absensi: avatar + nama + [AttendanceStatusPill] + meta, aksi 48. */
@Composable
private fun AttendanceCard(
    record: AttendanceRecord,
    onPhoto: () -> Unit,
    onCorrect: () -> Unit,
) {
    val pulang = record.type == "pulang"
    AppCard(padding = PaddingValues(16.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Top) {
                AvatarInitial(record.userName, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            record.userName.ifBlank { "Taruna" },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.W700,
                            color = AppColors.slate900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        AttendanceStatusPill(record.status)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        buildString {
                            if (record.userNit.isNotBlank()) {
                                append("NIT ${record.userNit}")
                            }
                            record.className?.takeIf { it.isNotBlank() }?.let {
                                if (isNotEmpty()) append(" · ")
                                append(it)
                            }
                            if (isEmpty()) append("-")
                        },
                        fontSize = 12.sp,
                        color = AppColors.slate500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (pulang) AppColors.violet50 else AppColors.brand50)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (pulang) Icons.Rounded.Logout else Icons.Rounded.Login,
                                contentDescription = null,
                                tint = if (pulang) AppColors.violet else AppColors.brand600,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                when (record.type) {
                                    "masuk" -> "Masuk"
                                    "pulang" -> "Pulang"
                                    else -> "Kehadiran"
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.W700,
                                color = if (pulang) AppColors.violetDark else AppColors.brand800,
                            )
                        }
                        if (record.recordedAt.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                recordedTimeLabel(record.recordedAt),
                                fontSize = 11.sp,
                                color = AppColors.slate600,
                            )
                        }
                        if (record.distanceMeters > 0) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${record.distanceMeters.toInt()} m dari titik sekolah",
                                fontSize = 11.sp,
                                color = AppColors.slate600,
                            )
                        }
                    }
                    if (record.isSuspicious) {
                        Spacer(Modifier.height(7.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.WarningAmber, contentDescription = null,
                                tint = AppColors.rose, modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Indikator lokasi palsu",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.W600,
                                color = AppColors.rose,
                            )
                        }
                    }
                    if (!record.note.isNullOrBlank()) {
                        Spacer(Modifier.height(7.dp))
                        Text(
                            record.note,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = AppColors.slate500,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (record.hasPhoto && record.id.isNotBlank()) {
                    AppButton(
                        text = "Lihat Foto",
                        onClick = onPhoto,
                        containerColor = AppColors.brand600,
                        modifier = Modifier.weight(1f),
                    )
                }
                AppButton(
                    text = "Koreksi Status",
                    onClick = onCorrect,
                    containerColor = AppColors.ink,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CorrectStatusSheet(
    record: AttendanceRecord,
    onDismiss: () -> Unit,
    onSubmit: (status: String, note: String?) -> Unit,
) {
    val options = listOf(
        "Hadir (tepat waktu)" to "tepat_waktu",
        "Terlambat" to "terlambat",
        // Izin/sakit/alfa adalah status harian (lewat approval izin /
        // penandaan alfa), bukan koreksi catatan masuk/pulang.
        "Perlu verifikasi" to "perlu_verifikasi",
    )
    var selectedLabel by remember {
        mutableStateOf(
            options.firstOrNull { it.second == record.status }?.first
                ?: options.first().first,
        )
    }
    var note by remember { mutableStateOf(record.note ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp).size(width = 42.dp, height = 4.dp)
                    .clip(RoundedCornerShape(99.dp)).background(AppColors.slate200),
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 20.dp, top = 16.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Koreksi Status",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.W800,
                    color = AppColors.slate900,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    record.userName.ifBlank { "Taruna" },
                    fontSize = 12.sp,
                    color = AppColors.slate500,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Rounded.Close, contentDescription = "Tutup",
                    tint = AppColors.slate400, modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = AppColors.slate100)
        Column(
            Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FieldValue("Tanggal", formatDateId(record.date), Modifier.weight(1f))
                FieldValue(
                    "Status sekarang",
                    statusLabel(record.status),
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            AppField(label = "Status baru") {
                SimpleDropdown(
                    label = "",
                    value = selectedLabel,
                    options = options.map { it.first },
                    onSelect = { selectedLabel = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(14.dp))
            AppField(label = "Catatan (opsional)") {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = {
                        Text("Catatan koreksi", fontSize = 13.sp, color = AppColors.slate400)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        HorizontalDivider(color = AppColors.slate100)
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryButton(
                text = "Batal",
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            PrimaryActionButton(
                text = "Simpan",
                modifier = Modifier.weight(1f),
                onClick = {
                    val status = options.firstOrNull { it.first == selectedLabel }?.second
                        ?: "tepat_waktu"
                    onSubmit(status, note.takeIf { it.isNotBlank() })
                },
            )
        }
    }
}
