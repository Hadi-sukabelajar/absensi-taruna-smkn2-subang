package id.sch.smkn2subang.absensi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.AttendanceRecord
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

// Palet persis core/theme.dart referensi Flutter.
private val Brand50 = Color(0xFFEEF7FF)
private val Brand700 = Color(0xFF0E5BBD)
private val Brand800 = Color(0xFF0E4C96)
private val Brand900 = Color(0xFF0B2E59)
private val Brand950 = Color(0xFF071F3D)
private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate400 = Color(0xFF94A3B8)
private val Slate500 = Color(0xFF64748B)
private val Slate600 = Color(0xFF475569)
private val Slate700 = Color(0xFF334155)
private val Slate800 = Color(0xFF1E293B)
private val Slate900 = Color(0xFF0F172A)
private val Emerald = Color(0xFF10B981)
private val Emerald50 = Color(0xFFECFDF5)
private val Amber = Color(0xFFF59E0B)
private val Amber50 = Color(0xFFFFFBEB)
private val Sky = Color(0xFF0EA5E9)
private val Sky50 = Color(0xFFF0F9FF)
private val Violet = Color(0xFF8B5CF6)
private val VioletDark = Color(0xFF6D28D9)
private val Violet50 = Color(0xFFF5F3FF)
private val Rose = Color(0xFFF43F5E)
private val RoseDark = Color(0xFFBE123C)
private val Rose50 = Color(0xFFFFF1F2)

/**
 * Daftar absensi guru/admin per tanggal & kelas, bahasa visual
 * guru_dashboard/rekap/approval referensi: header ber-eyebrow, stat
 * tile, pencarian + filter, kartu daftar beravatar + StatusBadge,
 * sheet foto selfie dan sheet koreksi status. Guru hanya melihat
 * kelasnya (ditegakkan server).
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
        Column {
            Text(
                formatDateLongId(isoDate(date)).uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = Slate400,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "Daftar Absensi",
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                color = Slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (session.user.isAdmin) {
                    "Catatan absensi taruna semua kelas pada tanggal terpilih."
                } else {
                    "Catatan absensi kelas " +
                        (session.user.className ?: "yang kamu kelola") +
                        " pada tanggal terpilih."
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Slate500,
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                Icons.Outlined.CheckCircle, "Hadir", "$hadirCount",
                Emerald, Emerald50, Modifier.weight(1f),
            )
            StatTile(
                Icons.Rounded.Schedule, "Terlambat", "$terlambatCount",
                Amber, Amber50, Modifier.weight(1f),
            )
            StatTile(
                Icons.Outlined.FactCheck, "Perlu verifikasi", "$verifikasiCount",
                Rose, Rose50, Modifier.weight(1f),
            )
        }

        MessageCard(successMessage, MessageKind.Success)

        Column {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text("Cari nama atau NIT", fontSize = 13.sp, color = Slate400)
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search, contentDescription = null,
                        tint = Slate400, modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = Slate400,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    FieldLabel("Tanggal")
                    DateField(
                        label = "Tanggal",
                        date = date,
                        onDateChange = { date = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(Modifier.weight(1f)) {
                    FieldLabel("Kelas")
                    SimpleDropdown(
                        label = "Kelas",
                        value = classLabel,
                        options = listOf("Semua kelas") + classes,
                        onSelect = { classLabel = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        RefCard {
            RefSectionTitle(
                title = "Catatan Absensi",
                description = "${visible.size} catatan ditampilkan",
            )
            when {
                loading -> {
                    repeat(4) { index ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth().height(132.dp)
                                .clip(RoundedCornerShape(18.dp)).background(Slate100),
                        )
                    }
                }
                errorMessage != null && records.isEmpty() -> {
                    RefEmpty(
                        icon = Icons.Rounded.CloudOff,
                        title = "Gagal memuat daftar absensi",
                        description = errorMessage,
                    )
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Button(
                            onClick = { load() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Brand900,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.height(42.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Refresh, contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Coba lagi", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                visible.isEmpty() -> {
                    if (errorMessage != null) MessageCard(errorMessage)
                    RefEmpty(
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
                        .clip(RoundedCornerShape(99.dp)).background(Slate200),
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
                        fontWeight = FontWeight.ExtraBold,
                        color = Slate900,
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
                        color = Slate500,
                    )
                }
                IconButton(onClick = { photoRecord = null }) {
                    Icon(
                        Icons.Rounded.Close, contentDescription = "Tutup",
                        tint = Slate400, modifier = Modifier.size(20.dp),
                    )
                }
            }
            HorizontalDivider(color = Slate100)
            Box(
                Modifier.fillMaxWidth()
                    .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
            ) {
                when {
                    photoLoading -> Box(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Brand700)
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
            HorizontalDivider(color = Slate100)
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                OutlinedButton(
                    onClick = { photoRecord = null },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Slate700,
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                ) {
                    Text("Tutup", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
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
private fun RefEmpty(icon: ImageVector, title: String, description: String? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(Brand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Brand700, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Slate800,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Slate500,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    foreground: Color,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, Slate200.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Slate500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                fontSize = 22.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.ExtraBold,
                color = Slate900,
                maxLines = 1,
            )
        }
    }
}

/** Avatar ui.dart: lingkaran gradien brand700 → brand950, inisial putih. */
@Composable
private fun RefAvatar(name: String, sizeDp: Int) {
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Brand700, Brand950)))
            .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            fontSize = (sizeDp * 0.28f).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            color = Color.White,
        )
    }
}

/** StatusBadge ui.dart: titik + label kapital, warna format.dart. */
@Composable
private fun StatusBadge(status: String) {
    val (color, background, border) = when (status) {
        "tepat_waktu", "hadir", "pulang" ->
            Triple(Emerald, Emerald50, Color(0xFFA7F3D0))
        "terlambat", "perlu_verifikasi" ->
            Triple(Amber, Amber50, Color(0xFFFDE68A))
        "izin" -> Triple(Sky, Sky50, Color(0xFFBAE6FD))
        "sakit" -> Triple(Violet, Violet50, Color(0xFFDDD6FE))
        "alfa" -> Triple(Rose, Rose50, Color(0xFFFECDD3))
        else -> Triple(Slate600, Slate100, Slate200)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(
            statusLabel(status).uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun AttendanceCard(
    record: AttendanceRecord,
    onPhoto: () -> Unit,
    onCorrect: () -> Unit,
) {
    val pulang = record.type == "pulang"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, Slate100, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            RefAvatar(record.userName, 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        record.userName.ifBlank { "Taruna" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(7.dp))
                    StatusBadge(record.status)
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
                    fontSize = 10.sp,
                    color = Slate400,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (pulang) Violet50 else Brand50)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (pulang) Icons.Rounded.Logout else Icons.Rounded.Login,
                            contentDescription = null,
                            tint = if (pulang) Violet else Brand700,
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
                            fontWeight = FontWeight.ExtraBold,
                            color = if (pulang) VioletDark else Brand800,
                        )
                    }
                    if (record.recordedAt.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            recordedTimeLabel(record.recordedAt),
                            fontSize = 10.sp,
                            color = Slate600,
                        )
                    }
                    if (record.distanceMeters > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${record.distanceMeters.toInt()} m dari titik sekolah",
                            fontSize = 10.sp,
                            color = Slate600,
                        )
                    }
                }
                if (record.isSuspicious) {
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.WarningAmber, contentDescription = null,
                            tint = RoseDark, modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Indikator lokasi palsu",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RoseDark,
                        )
                    }
                }
                if (!record.note.isNullOrBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Text(
                        record.note,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        color = Slate500,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End),
        ) {
            if (record.hasPhoto && record.id.isNotBlank()) {
                SmallOutlinedButton(
                    text = "Lihat Foto",
                    icon = Icons.Outlined.Visibility,
                    onClick = onPhoto,
                )
            }
            SmallOutlinedButton(
                text = "Koreksi Status",
                icon = Icons.Outlined.Edit,
                onClick = onCorrect,
            )
        }
    }
}

@Composable
private fun SmallOutlinedButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = Slate700,
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, Slate200),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 11.dp, vertical = 0.dp,
        ),
        modifier = Modifier.height(34.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                    .clip(RoundedCornerShape(99.dp)).background(Slate200),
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
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate900,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    record.userName.ifBlank { "Taruna" },
                    fontSize = 12.sp,
                    color = Slate500,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Rounded.Close, contentDescription = "Tutup",
                    tint = Slate400, modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = Slate100)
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
            FieldLabel("Status baru")
            SimpleDropdown(
                label = "Status baru",
                value = selectedLabel,
                options = options.map { it.first },
                onSelect = { selectedLabel = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel("Catatan (opsional)")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = {
                    Text("Catatan koreksi", fontSize = 13.sp, color = Slate400)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        HorizontalDivider(color = Slate100)
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Slate700,
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, Slate200),
                modifier = Modifier.weight(1f).height(42.dp),
            ) {
                Text("Batal", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    val status = options.firstOrNull { it.first == selectedLabel }?.second
                        ?: "tepat_waktu"
                    onSubmit(status, note.takeIf { it.isNotBlank() })
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand900,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f).height(42.dp),
            ) {
                Text("Simpan", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** FieldValue ui.dart. */
@Composable
private fun FieldValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Slate50)
            .padding(12.dp),
    ) {
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = Slate400,
        )
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate800)
    }
}
