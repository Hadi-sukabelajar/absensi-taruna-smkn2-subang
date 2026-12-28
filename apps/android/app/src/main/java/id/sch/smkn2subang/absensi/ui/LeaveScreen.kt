package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.LeaveRequest
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

/**
 * Pengajuan izin/sakit meniru mockup "Ajukan izin": kepala halaman
 * [ScreenHeader], tiga ubin ringkasan [StatTile], kartu form (pilihan
 * jenis, tanggal, alasan) radius 14, lalu kartu riwayat pengajuan +
 * detail bottom sheet. API kita satu tanggal tanpa bukti foto, jadi
 * form menyesuaikan data itu. Warna memakai token [AppColors].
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
        ScreenHeader(
            title = "Ajukan izin",
            subtitle = "Ajukan izin atau sakit dengan bukti yang jelas.",
        )
        Spacer(Modifier.height(20.dp))

        // --- Ringkasan status ---
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                icon = Icons.Rounded.Schedule,
                label = "Menunggu",
                value = "$menunggu",
                modifier = Modifier.weight(1f),
                tone = StatTone.Amber,
            )
            StatTile(
                icon = Icons.Outlined.CheckCircle,
                label = "Disetujui",
                value = "$disetujui",
                modifier = Modifier.weight(1f),
                tone = StatTone.Green,
            )
            StatTile(
                icon = Icons.Outlined.Cancel,
                label = "Ditolak",
                value = "$ditolak",
                modifier = Modifier.weight(1f),
                tone = StatTone.Rose,
            )
        }
        Spacer(Modifier.height(16.dp))

        // --- Form pengajuan ---
        AppCard(padding = PaddingValues(20.dp)) {
            SectionTitle(
                title = "Form Pengajuan",
                description = "Isi data dengan benar",
            )
            LeaveFieldLabel("Jenis pengajuan")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LeaveKindChoice(
                    aktif = !sakit,
                    icon = Icons.Outlined.Description,
                    title = "Izin",
                    subtitle = "Keperluan tertentu",
                    warna = AppColors.brand600,
                    latar = AppColors.brand50,
                    border = AppColors.brand300,
                    enabled = !submitting,
                    onClick = { kindLabel = "Izin" },
                    modifier = Modifier.weight(1f),
                )
                LeaveKindChoice(
                    aktif = sakit,
                    icon = Icons.Outlined.MedicalServices,
                    title = "Sakit",
                    subtitle = "Dengan bukti",
                    warna = AppColors.violet,
                    latar = AppColors.violet50,
                    border = AppColors.violet.copy(alpha = 0.4f),
                    enabled = !submitting,
                    onClick = { kindLabel = "Sakit" },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(16.dp))

            LeaveFieldLabel("Tanggal izin/sakit")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, AppColors.line, RoundedCornerShape(14.dp))
                    .clickable(enabled = !submitting) {
                        showDatePicker(context, date) { date = it }
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = AppColors.slate500,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    formatDateId(date),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W600,
                    color = AppColors.slate900,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = AppColors.slate500,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(16.dp))

            LeaveFieldLabel("Alasan")
            Spacer(Modifier.height(8.dp))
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
                shape = RoundedCornerShape(14.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Jelaskan secara singkat dan jelas. Wali kelas yang " +
                    "menyetujui atau menolak pengajuan ini.",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = AppColors.slate500,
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
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.brand600,
                    contentColor = Color.White,
                    disabledContainerColor = AppColors.slate200,
                    disabledContentColor = AppColors.slate400,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (submitting) "Mengirim…" else "Kirim Pengajuan",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.W700,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // --- Riwayat pengajuan ---
        AppCard(padding = PaddingValues(20.dp)) {
            SectionTitle(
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
                                .background(AppColors.slate100),
                        )
                    }
                }
                requests.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Belum ada pengajuan",
                    description = "Pengajuan izin atau sakit akan muncul di sini.",
                )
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

        SecondaryButton(
            text = "Muat Ulang",
            onClick = { load() },
            modifier = Modifier.fillMaxWidth(),
        )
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
                            .background(AppColors.slate200),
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
                            fontWeight = FontWeight.W800,
                            color = AppColors.slate900,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            formatDateId(request.date),
                            fontSize = 12.sp,
                            color = AppColors.slate500,
                        )
                    }
                    IconButton(onClick = { detail = null }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = AppColors.slate400,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(AppColors.line),
                )
                Spacer(Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (sakitDetail) AppColors.violet50 else AppColors.brand50,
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
                            tint = if (sakitDetail) AppColors.violet else AppColors.brand600,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (sakitDetail) "Sakit" else "Izin",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.W800,
                            color = AppColors.slate900,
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
                                color = AppColors.slate400,
                            )
                        }
                    }
                    LeaveStatusPill(request.status)
                }
                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FieldValue(
                        label = "Tanggal",
                        value = formatDateId(request.date),
                        modifier = Modifier.weight(1f),
                    )
                    FieldValue(
                        label = "Jenis",
                        value = if (sakitDetail) "Sakit" else "Izin",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))

                Text(
                    "ALASAN",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.W700,
                    letterSpacing = 0.5.sp,
                    color = AppColors.slate400,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppColors.slate50)
                        .padding(14.dp),
                ) {
                    Text(
                        request.reason.ifBlank { "-" },
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = AppColors.slate600,
                    )
                }

                request.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "CATATAN GURU",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.W700,
                        letterSpacing = 0.5.sp,
                        color = AppColors.slate400,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppColors.slate50)
                            .padding(14.dp),
                    ) {
                        Text(
                            note,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = AppColors.slate600,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Kartu satu pengajuan gaya mockup riwayat; dipakai daftar taruna dan
 * approval guru (showOwner menampilkan nama pemilik). Radius 16 tanpa
 * bayangan, aksen izin brand600 / sakit violet sesuai token.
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
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, AppColors.line, RoundedCornerShape(16.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                },
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sakit) AppColors.violet50 else AppColors.brand50),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (sakit) {
                        Icons.Outlined.MedicalServices
                    } else {
                        Icons.Outlined.Description
                    },
                    contentDescription = null,
                    tint = if (sakit) AppColors.violet else AppColors.brand600,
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
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W700,
                    color = AppColors.slate900,
                )
                Spacer(Modifier.height(3.dp))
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
                    fontSize = 11.sp,
                    color = AppColors.slate500,
                )
            }
            Spacer(Modifier.width(8.dp))
            LeaveStatusPill(request.status)
        }
        if (request.reason.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                request.reason,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = AppColors.slate600,
            )
        }
        request.note?.takeIf { it.isNotBlank() }?.let { note ->
            Spacer(Modifier.height(6.dp))
            Text(
                "Catatan guru: $note",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = AppColors.slate500,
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
                color = AppColors.slate400,
            )
        }
        if (actions != null) {
            Spacer(Modifier.height(12.dp))
            actions()
        }
    }
}

/** Pilihan jenis _PilihanJenis referensi: radius 14, border 1dp. */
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
            .clip(RoundedCornerShape(14.dp))
            .background(if (aktif) latar else Color.White)
            .border(
                width = 1.dp,
                color = if (aktif) border else AppColors.line,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (aktif) warna else AppColors.slate400,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 12.sp,
                fontWeight = FontWeight.W700,
                color = if (aktif) warna else AppColors.slate700,
            )
            Text(
                subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp,
                color = AppColors.slate500,
            )
        }
    }
}

/** Label field mockup: 14 w600 tinta, tanpa kapitalisasi otomatis. */
@Composable
private fun LeaveFieldLabel(label: String) {
    Text(
        label,
        fontSize = 14.sp,
        fontWeight = FontWeight.W600,
        color = AppColors.slate900,
    )
}
