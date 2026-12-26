package id.sch.smkn2subang.absensi.ui

import android.net.Uri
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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.ClassReport
import id.sch.smkn2subang.absensi.data.ClassReportRow
import id.sch.smkn2subang.absensi.data.Session
import id.sch.smkn2subang.absensi.util.PdfReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// Palet persis core/theme.dart referensi Flutter.
private val Brand50 = Color(0xFFEEF7FF)
private val Brand700 = Color(0xFF0E5BBD)
private val Brand800 = Color(0xFF0E4C96)
private val Brand900 = Color(0xFF0B2E59)
private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate400 = Color(0xFF94A3B8)
private val Slate500 = Color(0xFF64748B)
private val Slate600 = Color(0xFF475569)
private val Slate800 = Color(0xFF1E293B)
private val Slate900 = Color(0xFF0F172A)
private val Emerald = Color(0xFF10B981)
private val EmeraldDark = Color(0xFF047857)
private val Emerald50 = Color(0xFFECFDF5)
private val Amber = Color(0xFFF59E0B)
private val AmberDark = Color(0xFFB45309)
private val Amber50 = Color(0xFFFFFBEB)
private val SkyDark = Color(0xFF0369A1)
private val Violet = Color(0xFF8B5CF6)
private val VioletDark = Color(0xFF6D28D9)
private val Violet50 = Color(0xFFF5F3FF)
private val Rose = Color(0xFFF43F5E)
private val RoseDark = Color(0xFFBE123C)
private val Rose50 = Color(0xFFFFF1F2)

/**
 * Rekap kelas guru/admin meniru rekap_kelas_screen.dart: header + aksi
 * Unduh PDF, kartu periode berchevron bulan + badge, stat tile, kartu
 * Rekap per Siswa dengan pencarian dan daftar kartu H/T/I/S/A.
 * Pilihan kelas + rentang tanggal + PDF lokal kita dipertahankan;
 * CSV referensi tidak ada di aplikasi kita.
 */
@Composable
fun RecapScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val (monthStart, monthEnd) = remember { currentMonthRange() }
    var from by remember { mutableStateOf(monthStart) }
    var to by remember { mutableStateOf(monthEnd) }
    var classes by remember { mutableStateOf<List<String>>(emptyList()) }
    var classesLoaded by remember { mutableStateOf(false) }
    var className by remember { mutableStateOf(session.user.className ?: "") }
    var search by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<ClassReport?>(null) }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfMessage by remember { mutableStateOf<String?>(null) }
    var makingPdf by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            classes = ApiClient(baseUrl).classes(session.token)
            if (className.isBlank() && classes.isNotEmpty()) {
                className = classes.first()
            }
        } catch (e: ApiException) {
            if (e.httpStatus == 401) {
                onUnauthorized()
            }
            // Daftar kelas gagal: kolom kelas manual tetap bisa dipakai.
        } catch (e: Exception) {
            // Sama seperti di atas, jangan blokir rekap.
        } finally {
            classesLoaded = true
        }
    }

    fun loadReport() {
        if (className.isBlank()) {
            errorMessage = "Pilih atau isi kelas dulu."
            return
        }
        if (from.isAfter(to)) {
            errorMessage = "Tanggal mulai tidak boleh setelah tanggal selesai."
            return
        }
        loading = true
        errorMessage = null
        pdfUri = null
        pdfMessage = null
        scope.launch {
            try {
                report = ApiClient(baseUrl).classReport(
                    token = session.token,
                    className = className.trim(),
                    from = isoDate(from),
                    to = isoDate(to),
                )
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Rekap gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    fun makePdf(current: ClassReport) {
        val totalHadir = current.rows.sumOf { it.hadir }
        val totalTerlambat = current.rows.sumOf { it.terlambat }
        val totalIzin = current.rows.sumOf { it.izin }
        val totalSakit = current.rows.sumOf { it.sakit }
        val totalAlfa = current.rows.sumOf { it.alfa }
        makingPdf = true
        pdfMessage = null
        scope.launch {
            val safeClass = current.className
                .replace(Regex("[^A-Za-z0-9]+"), "-")
                .trim('-')
            val uri = withContext(Dispatchers.IO) {
                PdfReport.createTablePdf(
                    context = context,
                    fileName = "rekap-$safeClass-" +
                        "${current.from}-${current.to}.pdf",
                    title = "Rekap Kehadiran Kelas ${current.className}",
                    subtitle = "Periode ${formatDateId(current.from)} – " +
                        "${formatDateId(current.to)}\n" +
                        "SMKN 2 Subang · STEMPERT Attendance System",
                    headers = listOf(
                        "No", "NIT", "Nama", "Hadir", "Telat",
                        "Izin", "Sakit", "Alfa", "%",
                    ),
                    columnWeights = listOf(
                        0.5f, 1.4f, 2.6f, 0.8f, 0.8f,
                        0.7f, 0.8f, 0.7f, 0.7f,
                    ),
                    rows = current.rows.mapIndexed { index, row ->
                        listOf(
                            (index + 1).toString(),
                            row.nit,
                            row.name,
                            row.hadir.toString(),
                            row.terlambat.toString(),
                            row.izin.toString(),
                            row.sakit.toString(),
                            row.alfa.toString(),
                            percentLabel(row.percentage),
                        )
                    },
                    footerLines = listOf(
                        "Total hadir $totalHadir · terlambat " +
                            "$totalTerlambat · izin $totalIzin · " +
                            "sakit $totalSakit · alfa $totalAlfa",
                        "Dicetak dari aplikasi STEMPERT oleh " +
                            "${session.user.name} (${roleLabel(session.user.role)}).",
                    ),
                )
            }
            makingPdf = false
            pdfUri = uri
            pdfMessage = if (uri != null) {
                "PDF rekap tersimpan di folder Downloads."
            } else {
                "PDF gagal dibuat. Coba lagi."
            }
        }
    }

    // Chevron bulan referensi: geser rentang ke bulan target.
    fun shiftMonth(delta: Long) {
        val target = from.withDayOfMonth(1).plusMonths(delta)
        val today = todayJakarta()
        if (target.isAfter(today.withDayOfMonth(1))) return
        from = target
        to = if (target.year == today.year && target.month == today.month) {
            today
        } else {
            target.withDayOfMonth(target.lengthOfMonth())
        }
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
                "Rekap Kelas",
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                color = Slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Rekap kehadiran seluruh siswa per bulan.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Slate500,
            )
            report?.let { current ->
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { makePdf(current) },
                    enabled = !makingPdf && current.rows.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Brand900,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(42.dp),
                ) {
                    if (makingPdf) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Download, contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (makingPdf) "Mengunduh…" else "Unduh PDF",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Kartu filter kita (kelas + rentang) dalam bahasa visual referensi.
        RefCard {
            if (classes.isNotEmpty()) {
                FieldLabel("Kelas")
                SimpleDropdown(
                    label = "Kelas",
                    value = className.ifBlank { classes.first() },
                    options = classes,
                    onSelect = { className = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                FieldLabel("Kelas")
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it },
                    placeholder = {
                        Text("Contoh: X RPL 1", fontSize = 13.sp, color = Slate400)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (classesLoaded) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Daftar kelas dari server kosong/gagal dimuat, " +
                            "isi nama kelas manual.",
                        fontSize = 11.sp,
                        color = Slate400,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    FieldLabel("Dari tanggal")
                    DateField(
                        label = "Dari tanggal",
                        date = from,
                        onDateChange = { from = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(Modifier.weight(1f)) {
                    FieldLabel("Sampai tanggal")
                    DateField(
                        label = "Sampai tanggal",
                        date = to,
                        onDateChange = { to = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ChoiceChips(
                options = listOf("Bulan ini", "30 hari terakhir", "7 hari terakhir"),
                selected = "",
                onSelect = { label ->
                    val range = when (label) {
                        "30 hari terakhir" -> lastDaysRange(30)
                        "7 hari terakhir" -> lastDaysRange(7)
                        else -> currentMonthRange()
                    }
                    from = range.first
                    to = range.second
                },
            )
            Spacer(Modifier.height(14.dp))
            PrimaryActionButton(
                text = if (loading) "Memuat rekap..." else "Tampilkan Rekap",
                enabled = !loading,
                onClick = { loadReport() },
            )
        }

        MessageCard(errorMessage)

        if (loading && report == null) {
            RecapSkeleton()
        }

        report?.let { current ->
            val totalHadir = current.rows.sumOf { it.hadir }
            val totalTerlambat = current.rows.sumOf { it.terlambat }
            val totalIzin = current.rows.sumOf { it.izin }
            val totalSakit = current.rows.sumOf { it.sakit }
            val totalAlfa = current.rows.sumOf { it.alfa }
            val totalCatatan = current.rows.sumOf { it.total }
            val persen = if (totalCatatan > 0) {
                (totalHadir + totalTerlambat) * 100.0 / totalCatatan
            } else {
                0.0
            }
            val query = search.trim().lowercase()
            val filtered = if (query.isEmpty()) {
                current.rows
            } else {
                current.rows.filter {
                    it.name.lowercase().contains(query) ||
                        it.nit.lowercase().contains(query)
                }
            }
            val today = todayJakarta()
            val isCurrentMonth = from.year == today.year && from.month == today.month

            // Kartu periode referensi: chevron + bulan/kelas + badge.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xCCE2E8F0), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { shiftMonth(-1) }) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Bulan sebelumnya",
                                tint = Slate500,
                            )
                        }
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "${formatDateId(current.from)} – ${formatDateId(current.to)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Slate900,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                "Kelas ${current.className} · ${current.rows.size} siswa",
                                fontSize = 9.sp,
                                color = Slate400,
                                textAlign = TextAlign.Center,
                            )
                        }
                        IconButton(
                            onClick = { shiftMonth(1) },
                            enabled = !isCurrentMonth,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Bulan berikutnya",
                                tint = if (isCurrentMonth) Slate200 else Slate500,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppBadge(
                            "${persen.roundToInt()}% kehadiran",
                            if (persen >= 80) EmeraldDark to Emerald50 else AmberDark to Amber50,
                        )
                        AppBadge("$totalCatatan catatan", Slate600 to Slate100)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    Icons.Outlined.CheckCircle, "Hadir", "$totalHadir",
                    Emerald, Emerald50, Modifier.weight(1f),
                )
                StatTile(
                    Icons.Rounded.Schedule, "Terlambat", "$totalTerlambat",
                    Amber, Amber50, Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    Icons.Outlined.Description, "Izin", "$totalIzin",
                    Brand700, Brand50, Modifier.weight(1f),
                )
                StatTile(
                    Icons.Outlined.MedicalServices, "Sakit", "$totalSakit",
                    Violet, Violet50, Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    Icons.Outlined.Cancel, "Alfa", "$totalAlfa",
                    Rose, Rose50, Modifier.weight(1f),
                )
                Spacer(Modifier.weight(1f))
            }

            if (pdfMessage != null) {
                MessageCard(
                    pdfMessage,
                    if (pdfUri != null) MessageKind.Success else MessageKind.Error,
                )
            }
            pdfUri?.let { uri ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryButton(
                        text = "Buka PDF",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!PdfReport.openPdf(context, uri)) {
                                pdfMessage = "Tidak ada aplikasi pembaca PDF. " +
                                    "Berkas tetap ada di Downloads."
                            }
                        },
                    )
                    SecondaryButton(
                        text = "Bagikan PDF",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            PdfReport.sharePdf(
                                context,
                                uri,
                                "Rekap Kelas ${current.className}",
                            )
                        },
                    )
                }
            }

            RefCard {
                RefSectionTitle(
                    title = "Rekap per Siswa",
                    description = "${filtered.size} siswa ditampilkan",
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text("Cari nama atau NIT", fontSize = 13.sp, color = Slate400)
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search, contentDescription = null,
                            tint = Slate400, modifier = Modifier.size(19.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                if (filtered.isEmpty()) {
                    RefEmpty(
                        icon = Icons.Outlined.Groups,
                        title = "Data tidak ditemukan",
                        description = if (search.isNotEmpty()) {
                            "Coba kata kunci lain."
                        } else {
                            "Belum ada data absensi pada bulan ini."
                        },
                    )
                } else {
                    filtered.forEachIndexed { index, row ->
                        if (index > 0) Spacer(Modifier.height(8.dp))
                        RecapRowCard(row)
                    }
                }
            }

            // InfoNote slate referensi.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Slate50)
                    .border(1.dp, Slate500.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Icon(
                    Icons.Outlined.Info, contentDescription = null,
                    tint = Slate500, modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Persentase kehadiran dihitung dari jumlah hadir dan telat " +
                        "dibagi total catatan absensi pada bulan tersebut.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = Slate500,
                    modifier = Modifier.weight(1f),
                )
            }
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

/** AppBadge ui.dart. */
@Composable
private fun AppBadge(label: String, colors: Pair<Color, Color>) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.second)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            color = colors.first,
        )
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

/** Kartu per siswa _daftarKartu referensi (tampilan ponsel). */
@Composable
private fun RecapRowCard(row: ClassReportRow) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Slate100, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    row.name.ifBlank { "-" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate800,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("NIT ${row.nit.ifBlank { "-" }}", fontSize = 9.sp, color = Slate400)
            }
            AppBadge(
                "${row.percentage.roundToInt()}%",
                when {
                    row.percentage >= 80 -> EmeraldDark to Emerald50
                    row.percentage >= 60 -> AmberDark to Amber50
                    else -> RoseDark to Rose50
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CountBox("H", row.hadir, EmeraldDark, Modifier.weight(1f))
            CountBox("T", row.terlambat, AmberDark, Modifier.weight(1f))
            CountBox("I", row.izin, SkyDark, Modifier.weight(1f))
            CountBox("S", row.sakit, VioletDark, Modifier.weight(1f))
            CountBox("A", row.alfa, RoseDark, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CountBox(letter: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Slate50)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$value", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = color)
        Text(letter, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Slate400)
    }
}

@Composable
private fun RecapSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SkeletonBox(64, 16)
        SkeletonBox(82, 20)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { SkeletonBox(76, 16) }
            Box(Modifier.weight(1f)) { SkeletonBox(76, 16) }
            Box(Modifier.weight(1f)) { SkeletonBox(76, 16) }
        }
        SkeletonBox(340, 18)
    }
}

@Composable
private fun SkeletonBox(heightDp: Int, radiusDp: Int) {
    Box(
        Modifier.fillMaxWidth().height(heightDp.dp)
            .clip(RoundedCornerShape(radiusDp.dp)).background(Slate100),
    )
}
