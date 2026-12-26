package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
private val Violet = Color(0xFF8B5CF6)
private val VioletDark = Color(0xFF6D28D9)
private val Violet50 = Color(0xFFF5F3FF)
private val Rose = Color(0xFFF43F5E)
private val RoseDark = Color(0xFFBE123C)
private val Rose50 = Color(0xFFFFF1F2)

/**
 * Approval izin guru/admin meniru approval_izin_screen.dart: stat tile
 * menunggu/disetujui/ditolak, kartu daftar + chip filter berjumlah,
 * kartu pengajuan beravatar, sheet detail, dialog konfirmasi.
 * Guru hanya melihat pengajuan kelasnya (ditegakkan server); catatan
 * opsional kita tetap ada di sheet detail.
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
        Column {
            Text(
                "Approval Izin",
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                color = Slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (session.user.isAdmin) {
                    "Tinjau pengajuan izin dan sakit dari semua kelas."
                } else {
                    "Tinjau pengajuan izin dan sakit dari kelas " +
                        (session.user.className ?: "yang kamu kelola") + "."
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Slate500,
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                Icons.Rounded.Schedule, "Menunggu", "$menunggu",
                Amber, Amber50, Modifier.weight(1f),
            )
            StatTile(
                Icons.Outlined.CheckCircle, "Disetujui", "$disetujui",
                Emerald, Emerald50, Modifier.weight(1f),
            )
            StatTile(
                Icons.Outlined.Cancel, "Ditolak", "$ditolak",
                Rose, Rose50, Modifier.weight(1f),
            )
        }

        MessageCard(successMessage, MessageKind.Success)

        RefCard {
            RefSectionTitle(
                title = "Daftar Pengajuan",
                description = "${filtered.size} pengajuan ditampilkan",
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        Box(
                            Modifier.fillMaxWidth().height(132.dp)
                                .clip(RoundedCornerShape(18.dp)).background(Slate100),
                        )
                    }
                }
                errorMessage != null && requests.isEmpty() -> {
                    RefEmpty(
                        icon = Icons.Rounded.CloudOff,
                        title = "Gagal memuat data",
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
                filtered.isEmpty() -> {
                    if (errorMessage != null) MessageCard(errorMessage)
                    RefEmpty(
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
                        "Detail Pengajuan",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Slate900,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        request.userName.ifBlank { "Siswa" },
                        fontSize = 12.sp,
                        color = Slate500,
                    )
                }
                IconButton(onClick = { detail = null }) {
                    Icon(
                        Icons.Rounded.Close, contentDescription = "Tutup",
                        tint = Slate400, modifier = Modifier.size(20.dp),
                    )
                }
            }
            HorizontalDivider(color = Slate100)
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
            ) {
                DetailApproval(request)
                if (request.status == "menunggu") {
                    Spacer(Modifier.height(14.dp))
                    FieldLabel("Catatan (opsional)")
                    OutlinedTextField(
                        value = notes[request.id] ?: "",
                        onValueChange = { notes[request.id] = it },
                        placeholder = {
                            Text("Catatan untuk taruna", fontSize = 13.sp, color = Slate400)
                        },
                        enabled = actingId == null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (request.status == "menunggu") {
                HorizontalDivider(color = Slate100)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            detail = null
                            confirm = request to "ditolak"
                        },
                        enabled = actingId == null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = RoseDark,
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, Color(0xFFFECDD3),
                        ),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Close, contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Tolak", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            detail = null
                            confirm = request to "disetujui"
                        },
                        enabled = actingId == null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Brand900,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Check, contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Setujui", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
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
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    if (setuju) "Setujui pengajuan?" else "Tolak pengajuan?",
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate900,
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
                    color = Slate600,
                )
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) {
                    Text("Batal", color = Slate600, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirm = null
                        review(request, status)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (setuju) Brand900 else RoseDark,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(42.dp),
                ) {
                    Text(
                        if (setuju) "Setujui" else "Tolak",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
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

@Composable
private fun FilterChip(label: String, jumlah: Int, aktif: Boolean, onTap: () -> Unit) {
    Box(
        modifier = Modifier
            .then(
                if (aktif) {
                    Modifier.shadow(2.dp, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(10.dp))
            .background(if (aktif) Color.White else Color.Transparent)
            .clickable { onTap() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            if (jumlah > 0) "$label · $jumlah" else label,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (aktif) Brand800 else Slate500,
        )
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

/** PengajuanBadge ui.dart + warna format.dart. */
@Composable
private fun PengajuanBadge(status: String) {
    val (color, background, border) = when (status) {
        "disetujui" -> Triple(Emerald, Emerald50, Color(0xFFA7F3D0))
        "ditolak" -> Triple(Rose, Rose50, Color(0xFFFECDD3))
        else -> Triple(Amber, Amber50, Color(0xFFFDE68A))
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

@Composable
private fun PengajuanCard(
    request: LeaveRequest,
    sedangProses: Boolean,
    actionsEnabled: Boolean,
    onDetail: () -> Unit,
    onStatus: (String) -> Unit,
) {
    val sakit = request.kind == "sakit"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, Slate100, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            RefAvatar(request.userName, 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        request.userName.ifBlank { "Siswa" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(7.dp))
                    PengajuanBadge(request.status)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "NIT ${request.userNit.ifBlank { "-" }}" +
                        (request.className?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    fontSize = 10.sp,
                    color = Slate400,
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sakit) Violet50 else Brand50)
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
                            tint = if (sakit) Violet else Brand700,
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            request.kind.replaceFirstChar { it.uppercase() }.ifBlank { "-" },
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (sakit) VioletDark else Brand800,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        formatDateId(request.date),
                        fontSize = 10.sp,
                        color = Slate600,
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    request.reason.ifBlank { "-" },
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = Slate500,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(11.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End),
        ) {
            SmallOutlinedButton(
                text = "Detail",
                icon = Icons.Outlined.Visibility,
                contentColor = Slate700,
                borderColor = Slate200,
                enabled = true,
                onClick = onDetail,
            )
            if (request.status == "menunggu") {
                SmallOutlinedButton(
                    text = "Tolak",
                    icon = Icons.Rounded.Close,
                    contentColor = RoseDark,
                    borderColor = Color(0xFFFECDD3),
                    enabled = actionsEnabled,
                    onClick = { onStatus("ditolak") },
                )
                Button(
                    onClick = { onStatus("disetujui") },
                    enabled = actionsEnabled,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Brand900,
                        contentColor = Color.White,
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 11.dp, vertical = 0.dp,
                    ),
                    modifier = Modifier.height(34.dp),
                ) {
                    if (sedangProses) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(13.dp),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Check, contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Setujui", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SmallOutlinedButton(
    text: String,
    icon: ImageVector,
    contentColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = contentColor,
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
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

@Composable
private fun DetailApproval(request: LeaveRequest) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Slate50)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RefAvatar(request.userName, 52)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                request.userName.ifBlank { "Siswa" },
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Slate900,
            )
            Text(
                "NIT ${request.userNit.ifBlank { "-" }} · " +
                    (request.className?.takeIf { it.isNotBlank() } ?: "-"),
                fontSize = 10.sp,
                color = Slate500,
            )
            Spacer(Modifier.height(5.dp))
            PengajuanBadge(request.status)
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
    Text(
        "ALASAN",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = Slate400,
    )
    Spacer(Modifier.height(6.dp))
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Slate50).padding(14.dp),
    ) {
        Text(
            request.reason.ifBlank { "-" },
            fontSize = 12.sp,
            lineHeight = 19.sp,
            color = Slate600,
        )
    }
    if (!request.note.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        Text(
            "CATATAN",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = Slate400,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Slate50).padding(14.dp),
        ) {
            Text(
                request.note,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = Slate600,
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "BUKTI",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = Slate400,
    )
    Spacer(Modifier.height(6.dp))
    // Model/API kita tidak membawa foto bukti pengajuan.
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Slate50).padding(16.dp),
    ) {
        Text(
            "Tidak ada bukti yang dilampirkan.",
            fontSize = 11.sp,
            color = Slate400,
        )
    }
}
