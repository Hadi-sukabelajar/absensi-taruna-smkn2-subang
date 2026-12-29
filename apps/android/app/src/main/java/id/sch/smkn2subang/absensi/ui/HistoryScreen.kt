package id.sch.smkn2subang.absensi.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import id.sch.smkn2subang.absensi.data.AttendanceRecord
import id.sch.smkn2subang.absensi.data.AttendanceStatistics
import id.sch.smkn2subang.absensi.data.Session
import id.sch.smkn2subang.absensi.util.PdfReport
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Riwayat presensi meniru riwayat_screen.dart: kepala + Unduh PDF, kartu
 * periode ber-badge statistik, kalender kehadiran, daftar absensi dengan
 * filter status, detail bottom sheet, dan catatan PDF. Rentang data dan
 * pembuatan PDF tetap logika lama (bulan ini / 30 hari terakhir).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rangeLabel by remember { mutableStateOf("Bulan ini") }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var records by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var statistics by remember { mutableStateOf<AttendanceStatistics?>(null) }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfMessage by remember { mutableStateOf<String?>(null) }
    var makingPdf by remember { mutableStateOf(false) }
    var statusFilter by remember { mutableStateOf("semua") }
    var detailDate by remember { mutableStateOf<String?>(null) }

    fun range(): Pair<LocalDate, LocalDate> =
        if (rangeLabel == "30 hari terakhir") lastDaysRange(30) else currentMonthRange()

    fun load() {
        val (from, to) = range()
        loading = true
        errorMessage = null
        scope.launch {
            try {
                val api = ApiClient(baseUrl)
                records = api.history(session.token, isoDate(from), isoDate(to))
                statistics = try {
                    api.statistics(session.token, isoDate(from), isoDate(to))
                } catch (e: ApiException) {
                    if (e.httpStatus == 401) throw e
                    null // statistik gagal tidak menggagalkan daftar riwayat
                }
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Riwayat gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(rangeLabel) { load() }

    val (from, to) = range()
    val grouped = records
        .groupBy { it.date }
        .entries
        .sortedByDescending { it.key }
    val filteredGrouped = grouped.filter { (_, dayRecords) ->
        statusFilter == "semua" ||
            dayRecords.any { histStatusKey(it.status) == statusFilter }
    }

    fun unduhPdf() {
        makingPdf = true
        pdfMessage = null
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                PdfReport.createTablePdf(
                    context = context,
                    fileName = "rekap-pribadi-${session.user.nit}-" +
                        "${isoDate(from)}-${isoDate(to)}.pdf",
                    title = "Rekap Kehadiran ${session.user.name}",
                    subtitle = "NIT ${session.user.nit}" +
                        (session.user.className?.let { " · $it" } ?: "") +
                        "\nPeriode ${formatDateId(from)} – " +
                        "${formatDateId(to)} · SMKN 2 Subang",
                    headers = listOf(
                        "Tanggal", "Masuk", "Pulang", "Status",
                    ),
                    columnWeights = listOf(2.2f, 1.2f, 1.2f, 2f),
                    rows = grouped
                        .sortedBy { it.key }
                        .map { (date, dayRecords) ->
                            val masuk = dayRecords
                                .firstOrNull { it.type == "masuk" }
                            val pulang = dayRecords
                                .firstOrNull { it.type == "pulang" }
                            val status = masuk?.status
                                ?: dayRecords.firstOrNull()?.status
                                ?: ""
                            listOf(
                                formatDateId(date),
                                masuk?.let {
                                    recordedTimeLabel(it.recordedAt)
                                } ?: "-",
                                pulang?.let {
                                    recordedTimeLabel(it.recordedAt)
                                } ?: "-",
                                statusLabel(status),
                            )
                        },
                    footerLines = statistics?.let { stats ->
                        listOf(
                            "Hadir ${stats.hadir} · Terlambat " +
                                "${stats.terlambat} · Izin ${stats.izin} · " +
                                "Sakit ${stats.sakit} · Alfa ${stats.alfa}",
                            "Persentase kehadiran: " +
                                percentLabel(stats.percentage),
                        )
                    } ?: emptyList(),
                )
            }
            makingPdf = false
            pdfUri = uri
            pdfMessage = if (uri != null) {
                "PDF tersimpan di folder Downloads."
            } else {
                "PDF gagal dibuat. Coba lagi."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        // --- Kepala halaman ---
        ScreenHeader(
            title = "Riwayat",
            subtitle = "Kalender dan rekap kehadiran bulananmu.",
        )
        Spacer(Modifier.height(20.dp))

        // --- Baris filter di atas daftar ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChoiceChips(
                options = listOf("Bulan ini", "30 hari terakhir"),
                selected = rangeLabel,
                onSelect = { rangeLabel = it },
                modifier = Modifier.weight(1f),
            )
            HistStatusFilter(
                selected = statusFilter,
                onSelect = { statusFilter = it },
            )
        }
        Spacer(Modifier.height(16.dp))

        when {
            loading -> {
                HistSkeleton(64)
                Spacer(Modifier.height(16.dp))
                HistSkeleton(82)
                Spacer(Modifier.height(16.dp))
                HistSkeleton(380)
            }
            errorMessage != null -> {
                HistCard {
                    HistEmptyState(
                        icon = Icons.Outlined.CalendarMonth,
                        title = "Gagal memuat riwayat",
                        description = errorMessage,
                    ) {
                        AppButton(
                            text = "Coba lagi",
                            onClick = { load() },
                            icon = Icons.Rounded.Refresh,
                        )
                    }
                }
            }
            else -> {
                // --- Kartu periode + badge statistik ---
                HistCard(horizontalPadding = 14, verticalPadding = 12) {
                    Column {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                if (rangeLabel == "30 hari terakhir") {
                                    "${formatDateId(from)} – ${formatDateId(to)}"
                                } else {
                                    to.format(
                                        DateTimeFormatter.ofPattern(
                                            "MMMM yyyy",
                                            Locale.forLanguageTag("id-ID"),
                                        ),
                                    )
                                },
                                textAlign = TextAlign.Center,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.slate900,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                "Periode presensi",
                                fontSize = 9.sp,
                                color = AppColors.slate400,
                            )
                        }
                        statistics?.let { stats ->
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                HistBadge(
                                    "${stats.hadir} hadir",
                                    AppColors.emeraldDark, AppColors.emerald50,
                                )
                                HistBadge(
                                    "${stats.terlambat} telat",
                                    AppColors.amberDark, AppColors.amber50,
                                )
                                HistBadge(
                                    "${stats.izin} izin",
                                    AppColors.skyDark, AppColors.sky50,
                                )
                                HistBadge(
                                    "${stats.sakit} sakit",
                                    AppColors.violetDark, AppColors.violet50,
                                )
                                HistBadge(
                                    "${stats.alfa} alpha",
                                    AppColors.roseDark, AppColors.rose50,
                                )
                                HistBadge(
                                    "${stats.percentage.roundToInt()}%",
                                    if (stats.percentage >= 80) {
                                        AppColors.emeraldDark
                                    } else {
                                        AppColors.amberDark
                                    },
                                    if (stats.percentage >= 80) {
                                        AppColors.emerald50
                                    } else {
                                        AppColors.amber50
                                    },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                // --- Kalender kehadiran ---
                HistCard {
                    HistSectionTitle(
                        title = "Kalender Kehadiran",
                        description = "Klik tanggal berwarna untuk melihat detail",
                        action = statistics?.percentage?.let { persen ->
                            val badge: @Composable () -> Unit = {
                                HistBadge(
                                    "${persen.roundToInt()}%",
                                    if (persen >= 80) {
                                        AppColors.emeraldDark
                                    } else {
                                        AppColors.amberDark
                                    },
                                    if (persen >= 80) {
                                        AppColors.emerald50
                                    } else {
                                        AppColors.amber50
                                    },
                                )
                            }
                            badge
                        },
                    )
                    HistCalendar(
                        month = YearMonth.from(to),
                        grouped = grouped.associate { it.key to it.value },
                        onPick = { detailDate = it },
                    )
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AppColors.slate100),
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HistLegend(AppColors.emerald, "Hadir")
                        HistLegend(AppColors.amber, "Telat")
                        HistLegend(AppColors.sky, "Izin")
                        HistLegend(AppColors.violet, "Sakit")
                        HistLegend(AppColors.rose, "Alpha")
                        HistLegend(AppColors.brand500, "Hari ini", ring = true)
                    }
                }
                Spacer(Modifier.height(16.dp))

                // --- Daftar absensi: satu kartu per hari ---
                HistSectionTitle(
                    title = "Daftar Absensi",
                    description = "${filteredGrouped.size} catatan",
                )
                if (filteredGrouped.isEmpty()) {
                    AppCard {
                        HistEmptyState(
                            icon = Icons.Outlined.CalendarMonth,
                            title = "Belum ada absensi",
                            description = if (grouped.isEmpty()) {
                                "Belum ada catatan pada periode ini."
                            } else {
                                "Tidak ada catatan dengan status tersebut."
                            },
                        )
                    }
                } else {
                    filteredGrouped.forEachIndexed { index, (date, dayRecords) ->
                        if (index > 0) Spacer(Modifier.height(12.dp))
                        HistDayItem(
                            date = date,
                            dayRecords = dayRecords,
                            onClick = { detailDate = date },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))

                // --- Unduh rekap PDF (tombol putih tinggi 52) ---
                OutlinedButton(
                    onClick = { unduhPdf() },
                    enabled = !makingPdf && records.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (!makingPdf && records.isNotEmpty()) {
                            AppColors.line
                        } else {
                            AppColors.slate100
                        },
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = AppColors.ink,
                        disabledContainerColor = Color.White,
                        disabledContentColor = AppColors.slate400,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    if (makingPdf) {
                        CircularProgressIndicator(
                            color = AppColors.brand600,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            tint = AppColors.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (makingPdf) "Mengunduh…" else "Unduh rekap PDF",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.W700,
                    )
                }
                Spacer(Modifier.height(16.dp))

                if (pdfMessage != null) {
                    MessageCard(
                        pdfMessage,
                        if (pdfUri != null) MessageKind.Success else MessageKind.Error,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                pdfUri?.let { uri ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                PdfReport.sharePdf(context, uri, "Rekap Kehadiran")
                            },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                HistInfoNote(
                    text = "Rekap PDF berisi seluruh absensi periode " +
                        "${formatDateId(from)} – ${formatDateId(to)} dan dapat " +
                        "langsung diserahkan ke wali kelas.",
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { load() },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AppColors.line),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = AppColors.ink,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = AppColors.ink,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Muat Ulang",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.W700,
                    )
                }
            }
        }
    }

    // --- Detail absensi (bottom sheet referensi) ---
    detailDate?.let { date ->
        val dayRecords = records.filter { it.date == date }
            .sortedBy { it.recordedAt }
        ModalBottomSheet(
            onDismissRequest = { detailDate = null },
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
                            "Detail Absensi",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.slate900,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            formatDateLongId(date),
                            fontSize = 12.sp,
                            color = AppColors.slate500,
                        )
                    }
                    IconButton(onClick = { detailDate = null }) {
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
                        .background(AppColors.slate100),
                )
                Spacer(Modifier.height(18.dp))

                // Foto selfie tidak diekspos API riwayat kita.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppColors.slate50),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.FaceRetouchingNatural,
                            contentDescription = null,
                            tint = AppColors.slate300,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Foto tidak tersedia",
                            fontSize = 11.sp,
                            color = AppColors.slate400,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))

                if (dayRecords.isEmpty()) {
                    Text(
                        "Tidak ada catatan pada tanggal ini.",
                        fontSize = 12.sp,
                        color = AppColors.slate500,
                    )
                } else {
                    dayRecords.forEachIndexed { index, record ->
                        if (index > 0) Spacer(Modifier.height(14.dp))
                        Text(
                            if (record.type == "pulang") {
                                "ABSEN PULANG"
                            } else {
                                "ABSEN MASUK"
                            },
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = AppColors.slate400,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppColors.slate50)
                                    .padding(12.dp),
                            ) {
                                Text(
                                    "STATUS",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = AppColors.slate400,
                                )
                                Spacer(Modifier.height(6.dp))
                                HistStatusBadge(record.status)
                            }
                            HistFieldValue(
                                label = if (record.type == "pulang") {
                                    "Jam pulang"
                                } else {
                                    "Jam masuk"
                                },
                                value = recordedTimeLabel(record.recordedAt),
                                valueSize = 16,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HistFieldValue(
                                label = "Jarak",
                                value = if (record.distanceMeters > 0) {
                                    "${record.distanceMeters.toInt()} m"
                                } else {
                                    "-"
                                },
                                modifier = Modifier.weight(1f),
                            )
                            HistFieldValue(
                                label = "Catatan",
                                value = record.note?.takeIf { it.isNotBlank() }
                                    ?: "-",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Status server kita dipetakan ke kunci status referensi. */
private fun histStatusKey(status: String): String = when (status) {
    "tepat_waktu", "hadir", "pulang" -> "hadir"
    "terlambat", "perlu_verifikasi" -> "telat"
    "izin" -> "izin"
    "sakit" -> "sakit"
    "alfa" -> "alpha"
    else -> status
}

private fun histStatusColor(status: String): Color = when (histStatusKey(status)) {
    "hadir" -> AppColors.emerald
    "telat" -> AppColors.amber
    "izin" -> AppColors.sky
    "sakit" -> AppColors.violet
    else -> AppColors.rose
}

/** Kalender _KartuKalender: header hari + sel tanggal berwarna status. */
@Composable
private fun HistCalendar(
    month: YearMonth,
    grouped: Map<String, List<AttendanceRecord>>,
    onPick: (String) -> Unit,
) {
    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value - 1 // Senin = 0
    val daysInMonth = month.lengthOfMonth()
    val today = todayJakarta()
    val dayNames = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = 6.dp
        val cellWidth = (maxWidth - gap * 6) / 7
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                dayNames.forEach { name ->
                    Text(
                        name.uppercase(),
                        modifier = Modifier.width(cellWidth),
                        textAlign = TextAlign.Center,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                        color = AppColors.slate400,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val cells = offset + daysInMonth
            val rows = (cells + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                repeat(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(7) { column ->
                            val index = row * 7 + column
                            val day = index - offset + 1
                            if (day !in 1..daysInMonth) {
                                Spacer(
                                    Modifier
                                        .width(cellWidth)
                                        .aspectRatio(1f),
                                )
                            } else {
                                val date = month.atDay(day)
                                val dayRecords = grouped[isoDate(date)]
                                val status = dayRecords
                                    ?.firstOrNull { it.type == "masuk" }?.status
                                    ?: dayRecords?.firstOrNull()?.status
                                val aktif = status != null
                                val hariIni = date == today
                                Box(
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .aspectRatio(1f)
                                        .then(
                                            if (aktif) {
                                                Modifier.shadow(
                                                    elevation = 2.dp,
                                                    shape = RoundedCornerShape(12.dp),
                                                    ambientColor = AppColors.shadow,
                                                    spotColor = AppColors.shadow,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (aktif) {
                                                histStatusColor(status!!)
                                            } else {
                                                AppColors.slate50
                                            },
                                        )
                                        .then(
                                            if (hariIni) {
                                                Modifier.border(
                                                    2.dp,
                                                    if (aktif) {
                                                        Color.White
                                                    } else {
                                                        AppColors.brand500
                                                    },
                                                    RoundedCornerShape(12.dp),
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(enabled = aktif) {
                                            onPick(isoDate(date))
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            day.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (aktif) {
                                                Color.White
                                            } else {
                                                AppColors.slate500
                                            },
                                        )
                                        if (hariIni) {
                                            Spacer(Modifier.height(2.dp))
                                            Box(
                                                Modifier
                                                    .size(3.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (aktif) {
                                                            Color.White
                                                        } else {
                                                            AppColors.brand500
                                                        },
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistLegend(color: Color, label: String, ring: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (ring) Color.Transparent else color)
                .then(
                    if (ring) {
                        Modifier.border(2.dp, color, RoundedCornerShape(3.dp))
                    } else {
                        Modifier
                    },
                ),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.slate500,
        )
    }
}

/** Item daftar _ItemAbsensi: kartu per hari — nama hari + badge + sub jam. */
@Composable
private fun HistDayItem(
    date: String,
    dayRecords: List<AttendanceRecord>,
    onClick: () -> Unit,
) {
    val parsed = parseIsoDate(date)
    val masuk = dayRecords.firstOrNull { it.type == "masuk" }
    val pulang = dayRecords.firstOrNull { it.type == "pulang" }
    val status = masuk?.status ?: dayRecords.firstOrNull()?.status ?: ""
    val detail = buildString {
        if (masuk == null) {
            append("Tanpa jam masuk")
        } else {
            append("Masuk ${recordedTimeLabel(masuk.recordedAt)}")
            if (masuk.distanceMeters > 0) {
                append(" · ${masuk.distanceMeters.toInt()} m")
            }
        }
        if (pulang != null) {
            append(" · Pulang ${recordedTimeLabel(pulang.recordedAt)}")
        }
    }

    AppCard(
        padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.brand50),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        parsed?.dayOfMonth?.toString() ?: "-",
                        fontSize = 15.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.W800,
                        color = AppColors.slate900,
                    )
                    Text(
                        parsed?.month
                            ?.getDisplayName(
                                JavaTextStyle.SHORT,
                                Locale.forLanguageTag("id-ID"),
                            )
                            ?.uppercase()
                            ?: "",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.W600,
                        color = AppColors.brand600,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    parsed?.dayOfWeek?.getDisplayName(
                        JavaTextStyle.FULL,
                        Locale.forLanguageTag("id-ID"),
                    ) ?: formatDateLongId(date),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W700,
                    color = AppColors.slate900,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    detail,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = AppColors.slate500,
                )
            }
            Spacer(Modifier.width(10.dp))
            HistStatusBadge(status)
        }
    }
}

/** Dropdown filter status di kepala daftar referensi. */
@Composable
private fun HistStatusFilter(selected: String, onSelect: (String) -> Unit) {
    val options = listOf(
        "semua" to "Semua status",
        "hadir" to "Hadir",
        "telat" to "Telat",
        "izin" to "Izin",
        "sakit" to "Sakit",
        "alpha" to "Alpha",
    )
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, AppColors.line, RoundedCornerShape(12.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                options.firstOrNull { it.first == selected }?.second
                    ?: "Semua status",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.W600,
                color = AppColors.slate600,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = AppColors.slate400,
                modifier = Modifier.size(16.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 12.sp) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

/** AppBadge ui.dart: pil 10sp bold. */
@Composable
private fun HistBadge(label: String, foreground: Color, background: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            color = foreground,
        )
    }
}

/** StatusBadge ui.dart: titik + label kapital 9sp, border tipis. */
@Composable
private fun HistStatusBadge(status: String) {
    val (label, color, background, border) = when (histStatusKey(status)) {
        "hadir" -> HistBadgeColors(
            statusLabel(status), AppColors.emerald, AppColors.emerald50,
            AppColors.emerald200,
        )
        "telat" -> HistBadgeColors(
            if (status == "perlu_verifikasi") statusLabel(status) else "Telat",
            AppColors.amber, AppColors.amber50, AppColors.amber200,
        )
        "izin" -> HistBadgeColors(
            "Izin", AppColors.sky, AppColors.sky50, AppColors.sky200,
        )
        "sakit" -> HistBadgeColors(
            "Sakit", AppColors.violet, AppColors.violet50, AppColors.violet200,
        )
        else -> HistBadgeColors(
            "Alpha", AppColors.rose, AppColors.rose50, AppColors.rose200,
        )
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            color = color,
        )
    }
}

private data class HistBadgeColors(
    val label: String,
    val color: Color,
    val background: Color,
    val border: Color,
)

/** Kartu putih radius 16 + garis `#E3E8EF` tanpa bayangan (token desain). */
@Composable
private fun HistCard(
    horizontalPadding: Int = 20,
    verticalPadding: Int = 20,
    content: @Composable () -> Unit,
) {
    AppCard(
        padding = PaddingValues(
            horizontal = horizontalPadding.dp,
            vertical = verticalPadding.dp,
        ),
    ) {
        content()
    }
}

@Composable
private fun HistSectionTitle(
    title: String,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
            )
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    description,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = AppColors.slate500,
                )
            }
        }
        if (action != null) {
            Spacer(Modifier.width(12.dp))
            action()
        }
    }
}

/** EmptyState ui.dart: kotak ikon brand50 50 + judul + deskripsi. */
@Composable
private fun HistEmptyState(
    icon: ImageVector,
    title: String,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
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
                .background(AppColors.brand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = AppColors.brand700,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = AppColors.slate800,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = AppColors.slate500,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

/** InfoNote ui.dart dengan ikon dokumen. */
@Composable
private fun HistInfoNote(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.brand50)
            .border(
                1.dp,
                AppColors.brand700.copy(alpha = 0.14f),
                RoundedCornerShape(16.dp),
            )
            .padding(14.dp),
    ) {
        Icon(
            Icons.Outlined.Description,
            contentDescription = null,
            tint = AppColors.brand700,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontSize = 12.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.brand700,
            modifier = Modifier.weight(1f),
        )
    }
}

/** FieldValue ui.dart: kotak slate50 radius 14. */
@Composable
private fun HistFieldValue(
    label: String,
    value: String,
    valueSize: Int = 13,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.slate50)
            .padding(12.dp),
    ) {
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = AppColors.slate400,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = valueSize.sp,
            fontWeight = FontWeight.ExtraBold,
            color = AppColors.slate900,
        )
    }
}

/** AppSkeleton ui.dart: blok slate100. */
@Composable
private fun HistSkeleton(heightDp: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.slate100),
    )
}
