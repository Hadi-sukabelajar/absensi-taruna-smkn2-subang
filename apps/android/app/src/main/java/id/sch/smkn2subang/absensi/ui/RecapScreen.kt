package id.sch.smkn2subang.absensi.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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

/**
 * Rekap kelas guru/admin sesuai mockup `Guru: Rekap kelas`: kepala
 * halaman + aksi Unduh PDF, kartu filter (kelas + rentang tanggal),
 * kartu periode berchevron bulan + badge, grid statistik 2 kolom, dan
 * kartu Rekap per Siswa dengan pencarian + daftar kartu H/T/I/S/A.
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

        // Kepala halaman mockup: judul + deskripsi + aksi Unduh PDF.
        Column {
            Text(
                "Rekap Kelas",
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.5).sp,
                color = AppColors.slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Rekap kehadiran seluruh siswa per bulan.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = AppColors.slate500,
            )
            report?.let { current ->
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { makePdf(current) },
                    enabled = !makingPdf && current.rows.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.brand600,
                        contentColor = Color.White,
                        disabledContainerColor = AppColors.slate200,
                        disabledContentColor = AppColors.slate400,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier.height(48.dp),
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
                        fontSize = 14.sp,
                        fontWeight = FontWeight.W700,
                    )
                }
            }
        }

        // Kartu filter kita (kelas + rentang) gaya field mockup radius 12.
        AppCard {
            if (classes.isNotEmpty()) {
                SimpleDropdown(
                    label = "Kelas",
                    value = className.ifBlank { classes.first() },
                    options = classes,
                    onSelect = { className = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it },
                    label = { Text("Kelas") },
                    placeholder = {
                        Text("Contoh: X RPL 1", fontSize = 13.sp, color = AppColors.slate400)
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
                        color = AppColors.slate400,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    DateField(
                        label = "Dari tanggal",
                        date = from,
                        onDateChange = { from = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(Modifier.weight(1f)) {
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

            // Kartu periode referensi: chevron + rentang/kelas + badge.
            AppCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { shiftMonth(-1) }) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Bulan sebelumnya",
                                tint = AppColors.slate500,
                            )
                        }
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "${formatDateId(current.from)} – ${formatDateId(current.to)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.W700,
                                color = AppColors.slate900,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                "Kelas ${current.className} · ${current.rows.size} siswa",
                                fontSize = 11.sp,
                                color = AppColors.slate500,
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
                                tint = if (isCurrentMonth) {
                                    AppColors.slate300
                                } else {
                                    AppColors.slate500
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppBadge(
                            "${persen.roundToInt()}% kehadiran",
                            tone = if (persen >= 80) {
                                AppBadgeTone.Green
                            } else {
                                AppBadgeTone.Amber
                            },
                        )
                        AppBadge("$totalCatatan catatan", tone = AppBadgeTone.Slate)
                    }
                }
            }

            // Grid statistik 2 kolom gaya mockup: putih radius 16.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.CheckCircle, "Hadir", "$totalHadir",
                    Modifier.weight(1f), StatTone.Green,
                )
                StatTile(
                    Icons.Rounded.Schedule, "Terlambat", "$totalTerlambat",
                    Modifier.weight(1f), StatTone.Amber,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.Description, "Izin", "$totalIzin",
                    Modifier.weight(1f), StatTone.Brand,
                )
                StatTile(
                    Icons.Outlined.MedicalServices, "Sakit", "$totalSakit",
                    Modifier.weight(1f), StatTone.Violet,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.Cancel, "Alfa", "$totalAlfa",
                    Modifier.weight(1f), StatTone.Rose,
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

            AppCard {
                SectionTitle(
                    title = "Rekap per Siswa",
                    description = "${filtered.size} siswa ditampilkan",
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text("Cari nama atau NIT", fontSize = 13.sp, color = AppColors.slate400)
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search, contentDescription = null,
                            tint = AppColors.slate400, modifier = Modifier.size(19.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                if (filtered.isEmpty()) {
                    EmptyState(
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

            // Catatan info gaya InfoNote referensi (slate).
            InfoNote(
                icon = Icons.Outlined.Info,
                text = "Persentase kehadiran dihitung dari jumlah hadir dan telat " +
                    "dibagi total catatan absensi pada bulan tersebut.",
                color = AppColors.slate500,
                background = AppColors.slate50,
            )
        }
    }
}

/** Kartu per siswa `_daftarKartu` referensi (tampilan ponsel). */
@Composable
private fun RecapRowCard(row: ClassReportRow) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, AppColors.line, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    row.name.ifBlank { "-" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.W800,
                    color = AppColors.slate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "NIT ${row.nit.ifBlank { "-" }}",
                    fontSize = 11.sp,
                    color = AppColors.slate500,
                )
            }
            AppBadge(
                "${row.percentage.roundToInt()}%",
                tone = when {
                    row.percentage >= 80 -> AppBadgeTone.Green
                    row.percentage >= 60 -> AppBadgeTone.Amber
                    else -> AppBadgeTone.Rose
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CountBox("H", row.hadir, AppColors.emeraldDark, Modifier.weight(1f))
            CountBox("T", row.terlambat, AppColors.amberDark, Modifier.weight(1f))
            CountBox("I", row.izin, AppColors.skyDark, Modifier.weight(1f))
            CountBox("S", row.sakit, AppColors.violetDark, Modifier.weight(1f))
            CountBox("A", row.alfa, AppColors.roseDark, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CountBox(letter: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.slate50)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$value", fontSize = 13.sp, fontWeight = FontWeight.W800, color = color)
        Text(letter, fontSize = 9.sp, fontWeight = FontWeight.W700, color = AppColors.slate400)
    }
}

@Composable
private fun RecapSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppSkeleton(height = 70.dp, radius = 16.dp)
        AppSkeleton(height = 200.dp, radius = 16.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppSkeleton(height = 84.dp, radius = 16.dp, modifier = Modifier.weight(1f))
            AppSkeleton(height = 84.dp, radius = 16.dp, modifier = Modifier.weight(1f))
        }
        AppSkeleton(height = 300.dp, radius = 16.dp)
    }
}
