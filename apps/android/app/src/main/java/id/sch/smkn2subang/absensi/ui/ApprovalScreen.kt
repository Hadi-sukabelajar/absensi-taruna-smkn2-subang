package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
 * Approval izin guru/admin dengan gaya visual redesign STEMPERT
 * (mockup `Guru: Persetujuan izin`): kepala halaman, ubin statistik,
 * chip filter berjumlah, kartu pengajuan beravatar + [LeaveStatusPill]
 * dan aksi Setujui/Tolak, sheet detail, dialog konfirmasi. Guru hanya
 * melihat pengajuan kelasnya (ditegakkan server); catatan opsional
 * kita tetap ada di sheet detail.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var filterLabel by remember { mutableStateOf("Menunggu") }
    var loading by remember { mutableStateOf(true) }
    var actingId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var requests by remember { mutableStateOf<List<LeaveRequest>>(emptyList()) }
    val notes = remember { mutableStateMapOf<String, String>() }
    var detail by remember { mutableStateOf<LeaveRequest?>(null) }
    var confirm by remember { mutableStateOf<Pair<LeaveRequest, String>?>(null) }

    // Semua status dimuat sekali (endpoint sama) agar hitungan stat tile
    // dan chip persis referensi; filter diterapkan di sisi tampilan.
    fun load() {
        loading = true
        scope.launch {
            try {
                requests = ApiClient(baseUrl)
                    .adminLeaveRequests(session.token, null)
                    .sortedWith(
                        compareBy<LeaveRequest> { it.date }
                            .thenBy { it.createdAt },
                    )
                errorMessage = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Pengajuan gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    fun review(request: LeaveRequest, status: String) {
        actingId = request.id
        successMessage = null
        errorMessage = null
        scope.launch {
            try {
                successMessage = ApiClient(baseUrl).reviewLeaveRequest(
                    token = session.token,
                    id = request.id,
                    status = status,
                    note = notes[request.id],
                )
                notes.remove(request.id)
                load()
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Keputusan gagal disimpan. Periksa internet lalu coba lagi."
            } finally {
                actingId = null
            }
        }
    }

    val menunggu = requests.count { it.status == "menunggu" }
    val disetujui = requests.count { it.status == "disetujui" }
    val ditolak = requests.count { it.status == "ditolak" }
    val filtered = when (filterLabel) {
        "Menunggu" -> requests.filter { it.status == "menunggu" }
        "Disetujui" -> requests.filter { it.status == "disetujui" }
        "Ditolak" -> requests.filter { it.status == "ditolak" }
        else -> requests
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandBar()
        AppPageHeader(
            title = "Approval Izin",
            description = if (session.user.isAdmin) {
                "Tinjau pengajuan izin dan sakit dari semua kelas."
            } else {
                "Tinjau pengajuan izin dan sakit dari kelas " +
                    (session.user.className ?: "yang kamu kelola") + "."
            },
            bottomPadding = 0.dp,
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                Icons.Rounded.Schedule, "Menunggu", "$menunggu",
                Modifier.weight(1f), tone = StatTone.Amber,
            )
            StatTile(
                Icons.Outlined.CheckCircle, "Disetujui", "$disetujui",
                Modifier.weight(1f), tone = StatTone.Green,
            )
            StatTile(
                Icons.Outlined.Cancel, "Ditolak", "$ditolak",
                Modifier.weight(1f), tone = StatTone.Rose,
            )
        }

        MessageCard(successMessage, MessageKind.Success)

        AppCard {
            Column(Modifier.fillMaxWidth()) {
                SectionTitle(
                    title = "Daftar Pengajuan",
                    description = "${filtered.size} pengajuan ditampilkan",
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip("semua", requests.size, filterLabel == "Semua") {
                        filterLabel = "Semua"
                    }
                    FilterChip("menunggu", menunggu, filterLabel == "Menunggu") {
                        filterLabel = "Menunggu"
                    }
                    FilterChip("disetujui", disetujui, filterLabel == "Disetujui") {
                        filterLabel = "Disetujui"
                    }
                    FilterChip("ditolak", ditolak, filterLabel == "Ditolak") {
                        filterLabel = "Ditolak"
                    }
                }
                Spacer(Modifier.height(14.dp))

                when {
                    loading -> {
                        repeat(4) { index ->
                            if (index > 0) Spacer(Modifier.height(10.dp))
                            AppSkeleton(height = 132.dp, radius = 16.dp)
                        }
                    }
                    errorMessage != null && requests.isEmpty() -> {
                        ErrorState(
                            message = errorMessage.orEmpty(),
                            title = "Gagal memuat data",
                            onRetry = { load() },
                        )
                    }
                    filtered.isEmpty() -> {
                        if (errorMessage != null) MessageCard(errorMessage)
                        EmptyState(
                            icon = Icons.Outlined.Description,
                            title = "Tidak ada pengajuan",
                            description = if (filterLabel == "Semua") {
                                "Belum ada pengajuan izin dari siswa."
                            } else {
                                "Tidak ada pengajuan dengan status ini."
                            },
                        )
                    }
                    else -> {
                        if (errorMessage != null) {
                            MessageCard(errorMessage)
                            Spacer(Modifier.height(10.dp))
                        }
                        filtered.forEachIndexed { index, request ->
                            if (index > 0) Spacer(Modifier.height(10.dp))
                            PengajuanCard(
                                request = request,
                                sedangProses = actingId == request.id,
                                actionsEnabled = actingId == null,
                                onDetail = { detail = request },
                                onStatus = { status -> confirm = request to status },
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

    // Sheet detail showAppSheet referensi: radius atas 28, pegangan,
    // judul + tombol tutup, footer Tolak/Setujui bila menunggu.
    detail?.let { request ->
        ModalBottomSheet(
            onDismissRequest = { detail = null },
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
                        "Detail Pengajuan",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.W800,
                        color = AppColors.slate900,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        request.userName.ifBlank { "Siswa" },
                        fontSize = 12.sp,
                        color = AppColors.slate500,
                    )
                }
                IconButton(onClick = { detail = null }) {
                    Icon(
                        Icons.Rounded.Close, contentDescription = "Tutup",
                        tint = AppColors.slate400, modifier = Modifier.size(20.dp),
                    )
                }
            }
            HorizontalDivider(color = AppColors.slate100)
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
            ) {
                DetailApproval(request)
                if (request.status == "menunggu") {
                    Spacer(Modifier.height(14.dp))
                    AppField(label = "Catatan (opsional)") {
                        OutlinedTextField(
                            value = notes[request.id] ?: "",
                            onValueChange = { notes[request.id] = it },
                            placeholder = {
                                Text(
                                    "Catatan untuk taruna",
                                    fontSize = 13.sp,
                                    color = AppColors.slate400,
                                )
                            },
                            enabled = actingId == null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = appFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (request.status == "menunggu") {
                HorizontalDivider(color = AppColors.slate100)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallOutlinedButton(
                        text = "Tolak",
                        icon = Icons.Rounded.Close,
                        contentColor = AppColors.rose,
                        borderColor = AppColors.rose,
                        enabled = actingId == null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            detail = null
                            confirm = request to "ditolak"
                        },
                    )
                    AppButton(
                        text = "Setujui",
                        icon = Icons.Rounded.Check,
                        enabled = actingId == null,
                        containerColor = AppColors.emerald,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            detail = null
                            confirm = request to "disetujui"
                        },
                    )
                }
            }
        }
    }

    // Dialog konfirmasi referensi.
    confirm?.let { (request, status) ->
        val setuju = status == "disetujui"
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    if (setuju) "Setujui pengajuan?" else "Tolak pengajuan?",
                    fontWeight = FontWeight.W800,
                    color = AppColors.slate900,
                )
            },
            text = {
                Text(
                    "Pengajuan ${request.kind} dari " +
                        "${request.userName.ifBlank { "siswa" }} akan " +
                        "${if (setuju) "disetujui" else "ditolak"}. " +
                        "Status tidak dapat diubah setelah diproses.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = AppColors.slate600,
                )
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) {
                    Text(
                        "Batal",
                        color = AppColors.slate600,
                        fontWeight = FontWeight.W700,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirm = null
                        review(request, status)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (setuju) AppColors.emerald else AppColors.rose,
                        contentColor = Color.White,
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        if (setuju) "Setujui" else "Tolak",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.W700,
                    )
                }
            },
        )
    }
}

/** Chip filter: radius 12, aktif `#E6F1FC` tanpa bayangan. */
@Composable
private fun FilterChip(label: String, jumlah: Int, aktif: Boolean, onTap: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (aktif) AppColors.brand50 else Color.White)
            .then(
                if (aktif) {
                    Modifier
                } else {
                    Modifier.border(1.dp, AppColors.line, RoundedCornerShape(12.dp))
                },
            )
            .clickable { onTap() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            if (jumlah > 0) "$label · $jumlah" else label,
            fontSize = 12.sp,
            fontWeight = FontWeight.W700,
            color = if (aktif) AppColors.brand700 else AppColors.slate600,
        )
    }
}

/** Kartu pengajuan: avatar + nama + [LeaveStatusPill] + aksi 48. */
@Composable
private fun PengajuanCard(
    request: LeaveRequest,
    sedangProses: Boolean,
    actionsEnabled: Boolean,
    onDetail: () -> Unit,
    onStatus: (String) -> Unit,
) {
    val sakit = request.kind == "sakit"
    AppCard(padding = PaddingValues(16.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Top) {
                AvatarInitial(request.userName, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            request.userName.ifBlank { "Siswa" },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.W700,
                            color = AppColors.slate900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        LeaveStatusPill(request.status)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "NIT ${request.userNit.ifBlank { "-" }}" +
                            (request.className?.takeIf { it.isNotBlank() }
                                ?.let { " · $it" } ?: ""),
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
                                .background(if (sakit) AppColors.violet50 else AppColors.brand50)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (sakit) {
                                    Icons.Outlined.MedicalServices
                                } else {
                                    Icons.Outlined.Description
                                },
                                contentDescription = null,
                                tint = if (sakit) AppColors.violet else AppColors.brand600,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                request.kind.replaceFirstChar { it.uppercase() }.ifBlank { "-" },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.W700,
                                color = if (sakit) AppColors.violetDark else AppColors.brand800,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            formatDateId(request.date),
                            fontSize = 11.sp,
                            color = AppColors.slate600,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        request.reason.ifBlank { "-" },
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = AppColors.slate500,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallOutlinedButton(
                    text = "Detail",
                    icon = Icons.Outlined.Visibility,
                    contentColor = AppColors.ink,
                    borderColor = AppColors.line,
                    enabled = true,
                    modifier = Modifier.weight(1f),
                    onClick = onDetail,
                )
                if (request.status == "menunggu") {
                    AppButton(
                        text = "Tolak",
                        onClick = { onStatus("ditolak") },
                        enabled = actionsEnabled,
                        containerColor = AppColors.rose,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onStatus("disetujui") },
                        enabled = actionsEnabled,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.emerald,
                            contentColor = Color.White,
                            disabledContainerColor = AppColors.slate200,
                            disabledContentColor = AppColors.slate400,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        if (sedangProses) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Setujui", fontSize = 14.sp, fontWeight = FontWeight.W700)
                    }
                }
            }
        }
    }
}

/** Tombol kecil bergaris: radius 12, tinggi 48, teks 14 w700. */
@Composable
private fun SmallOutlinedButton(
    text: String,
    icon: ImageVector,
    contentColor: Color,
    borderColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = contentColor,
            disabledContainerColor = Color.White,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier.height(48.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.W700)
    }
}

/** Isi sheet detail: kartu profil + field label-nilai + alasan/catatan/bukti. */
@Composable
private fun DetailApproval(request: LeaveRequest) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.slate50)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarInitial(request.userName, size = 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                request.userName.ifBlank { "Siswa" },
                fontSize = 15.sp,
                fontWeight = FontWeight.W800,
                color = AppColors.slate900,
            )
            Text(
                "NIT ${request.userNit.ifBlank { "-" }} · " +
                    (request.className?.takeIf { it.isNotBlank() } ?: "-"),
                fontSize = 11.sp,
                color = AppColors.slate500,
            )
            Spacer(Modifier.height(6.dp))
            LeaveStatusPill(request.status)
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldValue(
            "Jenis",
            request.kind.replaceFirstChar { it.uppercase() }.ifBlank { "-" },
            Modifier.weight(1f),
        )
        // Model kita satu tanggal pengajuan, bukan rentang mulai–selesai.
        FieldValue("Tanggal", formatDateId(request.date), Modifier.weight(1f))
    }
    Spacer(Modifier.height(14.dp))
    DetailBlockLabel("ALASAN")
    DetailTextBox(request.reason.ifBlank { "-" })
    if (!request.note.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        DetailBlockLabel("CATATAN")
        DetailTextBox(request.note)
    }
    Spacer(Modifier.height(14.dp))
    DetailBlockLabel("BUKTI")
    // Model/API kita tidak membawa foto bukti pengajuan.
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(AppColors.slate50).padding(16.dp),
    ) {
        Text(
            "Tidak ada bukti yang dilampirkan.",
            fontSize = 12.sp,
            color = AppColors.slate400,
        )
    }
}

/** Label blok detail bergaya label [FieldValue]. */
@Composable
private fun DetailBlockLabel(text: String) {
    Text(
        text,
        fontSize = 10.sp,
        fontWeight = FontWeight.W700,
        letterSpacing = 0.4.sp,
        color = AppColors.slate400,
    )
    Spacer(Modifier.height(6.dp))
}

/** Kotak teks isi alasan/catatan: slate50 radius 14. */
@Composable
private fun DetailTextBox(text: String) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(AppColors.slate50).padding(14.dp),
    ) {
        Text(
            text,
            fontSize = 12.sp,
            lineHeight = 19.sp,
            color = AppColors.slate600,
        )
    }
}
