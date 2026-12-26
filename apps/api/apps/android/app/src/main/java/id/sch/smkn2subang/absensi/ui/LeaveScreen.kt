package id.sch.smkn2subang.absensi.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.LeaveRequest
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

// Palet persis core/theme.dart referensi Flutter.
private val LeaveBrand50 = Color(0xFFEEF7FF)
private val LeaveBrand300 = Color(0xFF89CDFF)
private val LeaveBrand700 = Color(0xFF0E5BBD)
private val LeaveBrand900 = Color(0xFF0B2E59)
private val LeaveSlate50 = Color(0xFFF8FAFC)
private val LeaveSlate100 = Color(0xFFF1F5F9)
private val LeaveSlate200 = Color(0xFFE2E8F0)
private val LeaveSlate400 = Color(0xFF94A3B8)
private val LeaveSlate500 = Color(0xFF64748B)
private val LeaveSlate600 = Color(0xFF475569)
private val LeaveSlate700 = Color(0xFF334155)
private val LeaveSlate800 = Color(0xFF1E293B)
private val LeaveSlate900 = Color(0xFF0F172A)
private val LeaveEmerald = Color(0xFF10B981)
private val LeaveEmerald50 = Color(0xFFECFDF5)
private val LeaveAmber = Color(0xFFF59E0B)
private val LeaveAmber50 = Color(0xFFFFFBEB)
private val LeaveViolet = Color(0xFF8B5CF6)
private val LeaveVioletDark = Color(0xFF6D28D9)
private val LeaveViolet50 = Color(0xFFF5F3FF)
private val LeaveRose = Color(0xFFF43F5E)
private val LeaveRose50 = Color(0xFFFFF1F2)

/**
 * Pengajuan izin/sakit meniru pengajuan_izin_screen.dart: kepala halaman,
 * tiga stat tile ringkasan, kartu form (pilihan jenis, tanggal, alasan),
 * lalu kartu riwayat pengajuan + detail bottom sheet. API kita satu
 * tanggal tanpa bukti foto, jadi form menyesuaikan data itu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var date by remember { mutableStateOf(todayJakarta()) }
    var kindLabel by remember { mutableStateOf("Izin") }
    var reason by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var requests by remember { mutableStateOf<List<LeaveRequest>>(emptyList()) }
    var detail by remember { mutableStateOf<LeaveRequest?>(null) }

    fun load() {
        loading = true
        scope.launch {
            try {
                requests = ApiClient(baseUrl).myLeaveRequests(session.token)
                    .sortedWith(
                        compareByDescending<LeaveRequest> { it.date }
                            .thenByDescending { it.createdAt },
                    )
                errorMessage = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Daftar pengajuan gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val menunggu = requests.count {
        it.status != "disetujui" && it.status != "ditolak"
    }
    val disetujui = requests.count { it.status == "disetujui" }
    val ditolak = requests.count { it.status == "ditolak" }
    val sakit = kindLabel == "Sakit"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            "Pengajuan Izin",
            fontSize = 25.sp,
            lineHeight = 29.sp,
            letterSpacing = (-0.7).sp,
            fontWeight = FontWeight.ExtraBold,
            color = LeaveSlate900,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Ajukan izin atau sakit dengan bukti yang jelas.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = LeaveSlate500,
        )
        Spacer(Modifier.height(20.dp))

        // --- Ringkasan status ---
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LeaveStatTile(
                icon = Icons.Rounded.Schedule,
                label = "Menunggu",
                value = menunggu,
                foreground = LeaveAmber,
                background = LeaveAmber50,
                modifier = Modifier.weight(1f),
            )
            LeaveStatTile(
                icon = Icons.Outlined.CheckCircle,
                label = "Disetujui",
                value = disetujui,
                foreground = LeaveEmerald,
                background = LeaveEmerald50,
                modifier = Modifier.weight(1f),
            )
            LeaveStatTile(
                icon = Icons.Outlined.Cancel,
                label = "Ditolak",
                value = ditolak,
                foreground = LeaveRose,
                background = LeaveRose50,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))

        // --- Form pengajuan ---
        LeaveCard {
            LeaveSectionTitle(
                title = "Form Pengajuan",
                description = "Isi data dengan benar",
            )
            LeaveFieldLabel("Jenis pengajuan")
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LeaveKindChoice(
                    aktif = !sakit,
                    icon = Icons.Outlined.Description,
                    title = "Izin",
                    subtitle = "Keperluan tertentu",
                    warna = LeaveBrand700,
                    latar = LeaveBrand50,
                    border = LeaveBrand300,
                    enabled = !submitting,
                    onClick = { kindLabel = "Izin" },
                    modifier = Modifier.weight(1f),
                )
                LeaveKindChoice(
                    aktif = sakit,
                    icon = Icons.Outlined.MedicalServices,
                    title = "Sakit",
                    subtitle = "Dengan bukti",
                    warna = LeaveVioletDark,
                    latar = LeaveViolet50,
                    border = Color(0xFFDDD6FE),
                    enabled = !submitting,
                    onClick = { kindLabel = "Sakit" },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))

            LeaveFieldLabel("Tanggal izin/sakit")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LeaveSlate50)
                    .border(1.dp, LeaveSlate200, RoundedCornerShape(12.dp))
                    .clickable(enabled = !submitting) {
                        showDatePicker(context, date) { date = it }
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = LeaveSlate400,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    formatDateId(date),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LeaveSlate700,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = LeaveSlate400,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.height(14.dp))

            LeaveFieldLabel("Alasan")
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                placeholder = {
                    Text(
                        if (sakit) {
                            "Contoh: Demam dan disarankan istirahat oleh dokter."
                        } else {
                            "Contoh: Mengikuti lomba LKS tingkat kabupaten."
                        },
                        fontSize = 13.sp,
                    )
                },
                enabled = !submitting,
                minLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Jelaskan secara singkat dan jelas. Guru kelas yang " +
                    "menyetujui atau menolak pengajuan ini.",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = LeaveSlate400,
            )

            if (!successMessage.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                MessageCard(successMessage, MessageKind.Success)
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                ErrorText(errorMessage)
            }
            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    submitting = true
                    successMessage = null
                    errorMessage = null
                    scope.launch {
                        try {
                            successMessage = ApiClient(baseUrl).createLeaveRequest(
                                token = session.token,
                                date = isoDate(date),
                                kind = if (kindLabel == "Sakit") "sakit" else "izin",
                                reason = reason.trim(),
                            )
                            reason = ""
                            date = todayJakarta()
                            load()
                        } catch (e: ApiException) {
                            if (e.httpStatus == 401) {
                                onUnauthorized()
                            } else {
                                errorMessage = e.message
                            }
                        } catch (e: Exception) {
                            errorMessage =
                                "Pengajuan gagal terkirim. Periksa internet lalu coba lagi."
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting && reason.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LeaveBrand900,
                    contentColor = Color.White,
                    disabledContainerColor = LeaveSlate200,
                    disabledContentColor = LeaveSlate400,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(17.dp),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(7.dp))
                Text(
                    if (submitting) "Mengirim…" else "Kirim Pengajuan",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // --- Riwayat pengajuan ---
        LeaveCard {
            LeaveSectionTitle(
                title = "Riwayat Pengajuan",
                description = "${requests.size} pengajuan tercatat",
            )
            when {
                loading -> {
                    repeat(4) { index ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(92.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(LeaveSlate100),
                        )
                    }
                }
                requests.isEmpty() -> LeaveEmptyState()
                else -> {
                    requests.forEachIndexed { index, request ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        LeaveRequestCard(
                            request = request,
                            showOwner = false,
                            onClick = { detail = request },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = { load() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
        ) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = null,
                tint = LeaveSlate600,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Muat Ulang",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = LeaveSlate600,
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    // --- Detail pengajuan (bottom sheet referensi) ---
    detail?.let { request ->
        val sakitDetail = request.kind == "sakit"
        ModalBottomSheet(
            onDismissRequest = { detail = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(LeaveSlate200),
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 22.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Detail Pengajuan",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = LeaveSlate900,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            formatDateId(request.date),
                            fontSize = 12.sp,
                            color = LeaveSlate500,
                        )
                    }
                    IconButton(onClick = { detail = null }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = LeaveSlate400,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(LeaveSlate100),
                )
                Spacer(Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (sakitDetail) LeaveViolet50 else LeaveBrand50,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (sakitDetail) {
                                Icons.Outlined.MedicalServices
                            } else {
                                Icons.Outlined.Description
                            },
                            contentDescription = null,
                            tint = if (sakitDetail) LeaveViolet else LeaveBrand700,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (sakitDetail) "Sakit" else "Izin",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = LeaveSlate900,
                        )
                        if (request.createdAt.isNotBlank()) {
                            Text(
                                "Dikirim ${formatDateId(request.createdAt.take(10))}" +
                                    if (request.createdAt.length > 10) {
                                        " · ${recordedTimeLabel(request.createdAt)}"
                                    } else {
                                        ""
                                    },
                                fontSize = 10.sp,
                                color = LeaveSlate400,
                            )
                        }
                    }
                    LeaveStatusBadge(request.status)
                }
                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LeaveFieldValue(
                        label = "Tanggal",
                        value = formatDateId(request.date),
                        modifier = Modifier.weight(1f),
                    )
                    LeaveFieldValue(
                        label = "Jenis",
                        value = if (sakitDetail) "Sakit" else "Izin",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))

                Text(
                    "ALASAN",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = LeaveSlate400,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LeaveSlate50)
                        .padding(14.dp),
                ) {
                    Text(
                        request.reason.ifBlank { "-" },
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = LeaveSlate600,
                    )
                }

                request.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "CATATAN GURU",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = LeaveSlate400,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LeaveSlate50)
                            .padding(14.dp),
                    ) {
                        Text(
                            note,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = LeaveSlate600,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Kartu satu pengajuan gaya _ItemPengajuan referensi; dipakai daftar
 * taruna dan approval guru (showOwner menampilkan nama pemilik).
 */
@Composable
fun LeaveRequestCard(
    request: LeaveRequest,
    showOwner: Boolean,
    actions: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val sakit = request.kind == "sakit"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, LeaveSlate100, RoundedCornerShape(18.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                },
            )
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sakit) LeaveViolet50 else LeaveBrand50),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (sakit) {
                        Icons.Outlined.MedicalServices
                    } else {
                        Icons.Outlined.Description
                    },
                    contentDescription = null,
                    tint = if (sakit) LeaveViolet else LeaveBrand700,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (showOwner && request.userName.isNotBlank()) {
                        request.userName
                    } else if (sakit) {
                        "Sakit"
                    } else {
                        "Izin"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = LeaveSlate800,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        if (showOwner) {
                            if (request.userNit.isNotBlank()) {
                                append("NIT ${request.userNit}")
                            }
                            request.className?.let {
                                if (isNotEmpty()) append(" · ")
                                append(it)
                            }
                            if (isNotEmpty()) append(" · ")
                            append(if (sakit) "Sakit" else "Izin")
                            append(" · ")
                        }
                        append(formatDateId(request.date))
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.sp,
                    color = LeaveSlate500,
                )
            }
            Spacer(Modifier.width(8.dp))
            LeaveStatusBadge(request.status)
        }
        if (request.reason.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                request.reason,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = LeaveSlate500,
            )
        }
        request.note?.takeIf { it.isNotBlank() }?.let { note ->
            Spacer(Modifier.height(6.dp))
            Text(
                "Catatan guru: $note",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = LeaveSlate500,
            )
        }
        if (request.createdAt.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Dikirim ${formatDateId(request.createdAt.take(10))}" +
                    if (request.createdAt.length > 10) {
                        " pukul ${recordedTimeLabel(request.createdAt)}"
                    } else {
                        ""
                    },
                fontSize = 10.sp,
                color = LeaveSlate400,
            )
        }
        if (actions != null) {
            Spacer(Modifier.height(12.dp))
            actions()
        }
    }
}

/** PengajuanBadge ui.dart: pil kapital 9sp, border tipis. */
@Composable
private fun LeaveStatusBadge(status: String) {
    val (color, background, border) = when (status) {
        "disetujui" -> Triple(
            LeaveEmerald, LeaveEmerald50, Color(0xFFA7F3D0),
        )
        "ditolak" -> Triple(
            LeaveRose, LeaveRose50, Color(0xFFFECDD3),
        )
        else -> Triple(
            LeaveAmber, LeaveAmber50, Color(0xFFFDE68A),
        )
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            leaveStatusLabel(status).uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            color = color,
        )
    }
}

/** StatTile ui.dart ringkas untuk ringkasan pengajuan. */
@Composable
private fun LeaveStatTile(
    icon: ImageVector,
    label: String,
    value: Int,
    foreground: Color,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, LeaveSlate200.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = LeaveSlate500,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value.toString(),
                maxLines = 1,
                fontSize = 22.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.ExtraBold,
                color = LeaveSlate900,
            )
        }
    }
}

/** Pilihan jenis _PilihanJenis referensi. */
@Composable
private fun LeaveKindChoice(
    aktif: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    warna: Color,
    latar: Color,
    border: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (aktif) latar else Color.White)
            .border(
                width = if (aktif) 1.4.dp else 1.dp,
                color = if (aktif) border else LeaveSlate200,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (aktif) warna else LeaveSlate400,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (aktif) warna else LeaveSlate600,
            )
            Text(
                subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 9.sp,
                color = LeaveSlate400,
            )
        }
    }
}

/** AppCard referensi: putih radius 18 border slate200 tipis, padding 20. */
@Composable
private fun LeaveCard(content: @Composable () -> Unit) {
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
            .border(1.dp, LeaveSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(20.dp),
    ) {
        content()
    }
}

@Composable
private fun LeaveSectionTitle(title: String, description: String? = null) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            title,
            fontSize = 16.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = FontWeight.ExtraBold,
            color = LeaveSlate900,
        )
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = LeaveSlate500,
            )
        }
    }
}

/** Label AppField referensi: kapital 10,5sp slate500. */
@Composable
private fun LeaveFieldLabel(label: String) {
    Text(
        label.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = LeaveSlate500,
    )
}

/** FieldValue ui.dart: kotak slate50 radius 14. */
@Composable
private fun LeaveFieldValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LeaveSlate50)
            .padding(12.dp),
    ) {
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = LeaveSlate400,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = LeaveSlate800,
        )
    }
}

/** EmptyState ui.dart untuk riwayat pengajuan kosong. */
@Composable
private fun LeaveEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LeaveBrand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = LeaveBrand700,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Belum ada pengajuan",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = LeaveSlate800,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Pengajuan izin atau sakit akan muncul di sini.",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = LeaveSlate500,
            textAlign = TextAlign.Center,
        )
    }
}
