package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.AttendanceRecord
import id.sch.smkn2subang.absensi.data.AttendanceStatistics
import id.sch.smkn2subang.absensi.data.SchoolSettings
import id.sch.smkn2subang.absensi.data.Session
import id.sch.smkn2subang.absensi.data.TodayResult
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Beranda taruna sesuai mockup `Beranda`: tanggal + sapaan, kartu gelap
 * status hari ini, tombol absen biru, kartu jam buka, lalu grid
 * "Bulan ini". Data & aksi tetap dari API yang sama (status hari ini +
 * statistik bulan ini); kartu Komposisi, Aktivitas, dan Pengajuan Izin
 * tetap tampil di bawahnya.
 */
@Composable
fun HomeScreen(
    session: Session,
    baseUrl: String,
    today: TodayResult?,
    loading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onAttendance: (type: String) -> Unit,
    onOpenLeave: () -> Unit,
    onUnauthorized: () -> Unit,
) {
    var statistics by remember { mutableStateOf<AttendanceStatistics?>(null) }
    var statisticsLoading by remember { mutableStateOf(true) }
    var statisticsError by remember { mutableStateOf<String?>(null) }
    var statisticsReload by remember { mutableStateOf(0) }

    LaunchedEffect(statisticsReload) {
        statisticsLoading = true
        try {
            val (from, to) = currentMonthRange()
            statistics = ApiClient(baseUrl).statistics(
                session.token,
                isoDate(from),
                isoDate(to),
            )
            statisticsError = null
        } catch (e: ApiException) {
            if (e.httpStatus == 401) {
                onUnauthorized()
            } else {
                statisticsError = e.message
            }
        } catch (e: Exception) {
            statisticsError = "Statistik bulan ini gagal dimuat."
        } finally {
            statisticsLoading = false
        }
    }
    var now by remember { mutableStateOf(ZonedDateTime.now(jakartaZone)) }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(jakartaZone)
            delay(1_000)
        }
    }

    val settings = today?.settings
    val checkIn = today?.records?.firstOrNull { it.type == "masuk" }
    val checkOut = today?.records?.firstOrNull { it.type == "pulang" }
    val persen = statistics?.percentage ?: 0.0
    val sudah = checkIn != null
    val selesai = sudah && checkOut != null
    val radiusMeters = settings?.radiusMeters?.toInt() ?: 150

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 28.dp),
    ) {
        // --- Tanggal + sapaan + muat ulang ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    now.format(
                        DateTimeFormatter.ofPattern(
                            "EEEE, d MMMM yyyy",
                            Locale.forLanguageTag("id-ID"),
                        ),
                    ),
                    fontSize = 13.sp,
                    color = AppColors.slate500,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${homeGreeting(now.hour)}, " +
                        session.user.name.trim().split(" ").first(),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    (session.user.className?.let { "Kelas $it · " } ?: "") +
                        "Semangat menjalani hari, taruna.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = AppColors.slate500,
                )
            }
            Spacer(Modifier.width(12.dp))
            HomeRefreshButton(
                loading = loading,
                onClick = {
                    statisticsReload += 1
                    onRefresh()
                },
            )
        }
        Spacer(Modifier.height(16.dp))

        // --- Kartu gelap status hari ini ---
        HomeStatusCard(
            value = when {
                checkIn == null -> "Belum absen"
                else -> statusLabel(checkIn.status)
            },
            sub = when {
                checkIn == null ->
                    "Tepat waktu sampai ${timeLabel(settings?.onTimeUntil ?: "07:30")}"
                checkOut == null ->
                    "Masuk pukul ${recordedTimeLabel(checkIn.recordedAt)} · " +
                        "pulang dibuka ${timeLabel(settings?.checkOutOpensAt ?: "15:30")}"
                else ->
                    "Masuk pukul ${recordedTimeLabel(checkIn.recordedAt)}, " +
                        "pulang pukul ${recordedTimeLabel(checkOut!!.recordedAt)}."
            },
        )
        Spacer(Modifier.height(16.dp))

        // --- Tombol absen (biru, radius 14, tinggi 52) ---
        HomePrimaryButton(
            text = when {
                selesai -> "Sudah tercatat"
                sudah -> "Absen pulang"
                else -> "Absen sekarang"
            },
            icon = if (sudah) {
                Icons.Rounded.ArrowForward
            } else {
                Icons.Outlined.PhotoCamera
            },
            enabled = !loading && !selesai,
            onClick = { onAttendance(if (sudah) "pulang" else "masuk") },
        )
        Spacer(Modifier.height(16.dp))

        // --- Kartu jam buka / status catatan hari ini ---
        if (loading && today == null) {
            AppSkeleton(height = 70.dp)
            Spacer(Modifier.height(16.dp))
            AppSkeleton(height = 150.dp)
        } else if (today == null) {
            MessageCard(
                "Status belum dapat dimuat dari server. Periksa internet lalu muat ulang.",
                MessageKind.Warning,
            )
        } else {
            HomeOpenCard(
                checkIn = checkIn,
                checkOut = checkOut,
                settings = settings,
                radiusMeters = radiusMeters,
            )
            if (settings?.schoolLocationSet == false) {
                Spacer(Modifier.height(12.dp))
                MessageCard(
                    "Titik koordinat sekolah belum diisi admin, absensi akan " +
                        "ditolak server sampai diisi.",
                    MessageKind.Warning,
                )
            }
        }
        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            ErrorText(errorMessage)
        }
        Spacer(Modifier.height(16.dp))

        // --- Bulan ini: grid statistik 2 kolom ---
        SectionTitle("Bulan ini")
        Spacer(Modifier.height(12.dp))
        when {
            statisticsLoading && statistics == null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppSkeleton(height = 84.dp, modifier = Modifier.weight(1f))
                    AppSkeleton(height = 84.dp, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                AppSkeleton(height = 300.dp)
            }
            statistics != null -> {
                HomeStatGrid(stats = statistics!!, persen = persen)
                Spacer(Modifier.height(16.dp))
                HomeCompositionCard(stats = statistics!!)
            }
            else -> MessageCard(
                statisticsError ?: "Statistik belum dapat dimuat dari server.",
                MessageKind.Warning,
            )
        }
        Spacer(Modifier.height(16.dp))

        // --- Aktivitas hari ini ---
        AppCard {
            SectionTitle(
                title = "Aktivitas Terbaru",
                description = "Riwayat absensi terakhir",
            )
            val records = today?.records.orEmpty()
                .sortedBy { it.recordedAt }
            if (records.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Belum ada riwayat",
                    description = "Mulai dengan absen hari ini.",
                    action = {
                        AppButton(
                            text = "Absen sekarang",
                            onClick = { onAttendance("masuk") },
                            enabled = !loading,
                            icon = Icons.Outlined.PhotoCamera,
                        )
                    },
                )
            } else {
                records.forEachIndexed { index, record ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(AppColors.slate100),
                        )
                    }
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.slate50),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = AppColors.slate400,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                formatDateLongId(record.date),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.W600,
                                color = AppColors.slate900,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                (if (record.type == "pulang") {
                                    "Pulang"
                                } else {
                                    "Masuk"
                                }) + " pukul ${recordedTimeLabel(record.recordedAt)}" +
                                    if (record.distanceMeters > 0) {
                                        " · ${record.distanceMeters.toInt()} m dari titik absen"
                                    } else {
                                        ""
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                color = AppColors.slate500,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        HomeStatusBadge(record.status)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // --- Kartu pengajuan izin ---
        AppCard {
            SectionTitle(
                title = "Pengajuan Izin",
                description = null,
                action = {
                    TextButton(
                        onClick = onOpenLeave,
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(
                            "Kelola",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.W700,
                            color = AppColors.brand600,
                        )
                    }
                },
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.slate50)
                    .padding(vertical = 16.dp, horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Tidak masuk hari ini? Ajukan izin atau sakit " +
                            "agar tercatat dan disetujui guru.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = AppColors.slate500,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onOpenLeave,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppColors.line),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = AppColors.slate700,
                        ),
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                            vertical = 11.dp,
                        ),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "Ajukan Izin / Sakit",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.W700,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun homeGreeting(hour: Int): String = when {
    hour < 11 -> "Selamat pagi"
    hour < 15 -> "Selamat siang"
    hour < 19 -> "Selamat sore"
    else -> "Selamat malam"
}

/** Tombol muat ulang ringkas: putih, garis `#E3E8EF`, radius 12. */
@Composable
private fun HomeRefreshButton(loading: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !loading,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AppColors.line),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = AppColors.slate600,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.height(40.dp),
    ) {
        Icon(
            Icons.Rounded.Refresh,
            contentDescription = null,
            tint = if (loading) AppColors.slate400 else AppColors.slate600,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            if (loading) "Memuat…" else "Muat ulang",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.W700,
        )
    }
}

/** Kartu gelap hero (`#06254A`, radius 16): status hari ini. */
@Composable
private fun HomeStatusCard(value: String, sub: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.brand950)
            .padding(24.dp),
    ) {
        Text(
            "Status hari ini",
            fontSize = 13.sp,
            color = AppColors.onInkMuted,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.5).sp,
            fontWeight = FontWeight.W800,
            color = Color.White,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            sub,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AppColors.onInkMuted,
        )
    }
}

/** Tombol utama absen: biru `#0A62BD`, radius 14, tinggi 52. */
@Composable
private fun HomePrimaryButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.brand600,
            contentColor = Color.White,
            disabledContainerColor = AppColors.slate200,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.W700)
    }
}

/**
 * Kartu putih baris "Masuk/Pulang": label + detail di kiri, waktu/nilai
 * tebal tinta di kanan, badge status bila sudah tercatat, plus baris
 * radius absen.
 */
@Composable
private fun HomeOpenCard(
    checkIn: AttendanceRecord?,
    checkOut: AttendanceRecord?,
    settings: SchoolSettings?,
    radiusMeters: Int,
) {
    AppCard {
        HomeOpenRow(
            label = "Masuk",
            value = checkIn?.let { recordedTimeLabel(it.recordedAt) }
                ?: "Belum tercatat",
            sub = checkIn?.let { statusLabel(it.status) }
                ?: "Dibuka ${timeLabel(settings?.checkInOpensAt ?: "06:10")}, " +
                    "tepat waktu s.d. ${timeLabel(settings?.onTimeUntil ?: "07:30")}",
            status = checkIn?.status,
        )
        Spacer(Modifier.height(12.dp))
        HomeOpenRow(
            label = "Pulang",
            value = checkOut?.let { recordedTimeLabel(it.recordedAt) }
                ?: "Belum tercatat",
            sub = checkOut?.let { statusLabel(it.status) }
                ?: "Dibuka ${timeLabel(settings?.checkOutOpensAt ?: "15:30")}",
            status = checkOut?.status,
        )
        Spacer(Modifier.height(12.dp))
        InfoRow(label = "Radius absen", value = "$radiusMeters m")
    }
}

@Composable
private fun HomeOpenRow(
    label: String,
    value: String,
    sub: String,
    status: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                fontSize = 14.sp,
                color = AppColors.slate500,
                modifier = Modifier.weight(1f),
            )
            if (status != null) {
                HomeStatusBadge(status)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                value,
                fontSize = 15.sp,
                fontWeight = FontWeight.W700,
                color = AppColors.slate900,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            sub,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = AppColors.slate400,
        )
    }
}

/** Grid "Bulan ini": ubin 2 kolom, angka 24 w800 warna status. */
@Composable
private fun HomeStatGrid(stats: AttendanceStatistics, persen: Double) {
    val items = listOf(
        HomeStatData("Hadir", stats.hadir.toString(), AppColors.emerald),
        HomeStatData("Telat", stats.terlambat.toString(), AppColors.amber),
        HomeStatData("Izin", stats.izin.toString(), AppColors.sky),
        HomeStatData("Sakit", stats.sakit.toString(), AppColors.violet),
        HomeStatData("Alpha", stats.alfa.toString(), AppColors.rose),
        HomeStatData("Kehadiran", "${persen.roundToInt()}%", AppColors.brand600),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { item ->
                    HomeStatTile(item, Modifier.weight(1f))
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private data class HomeStatData(
    val label: String,
    val value: String,
    val color: Color,
)

/** Ubin statistik mockup: putih radius 16, angka lalu label. */
@Composable
private fun HomeStatTile(item: HomeStatData, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, AppColors.line, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(
            item.value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 24.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.4).sp,
            fontWeight = FontWeight.W800,
            color = item.color,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            item.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp,
            fontWeight = FontWeight.W600,
            color = AppColors.slate500,
        )
    }
}

/** Kartu Komposisi: donut + legenda dari statistik bulan ini. */
@Composable
private fun HomeCompositionCard(stats: AttendanceStatistics) {
    val slices = listOf(
        Triple("Hadir", stats.hadir, AppColors.emerald),
        Triple("Telat", stats.terlambat, AppColors.amber),
        Triple("Izin", stats.izin, AppColors.sky),
        Triple("Sakit", stats.sakit, AppColors.violet),
        Triple("Alpha", stats.alfa, AppColors.rose),
    ).filter { it.second > 0 }
    val total = slices.sumOf { it.second }

    AppCard {
        SectionTitle(
            title = "Komposisi",
            description = "Kehadiran bulan ini",
            action = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (stats.percentage >= 80) {
                                AppColors.emerald50
                            } else {
                                AppColors.amber50
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = if (stats.percentage >= 80) {
                            AppColors.emeraldDark
                        } else {
                            AppColors.amberDark
                        },
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${stats.percentage.roundToInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.W700,
                        letterSpacing = 0.2.sp,
                        color = if (stats.percentage >= 80) {
                            AppColors.emeraldDark
                        } else {
                            AppColors.amberDark
                        },
                    )
                }
            },
        )
        if (slices.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.CalendarMonth,
                title = "Belum ada data",
                description = "Data kehadiran bulan ini akan tampil setelah kamu absen.",
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.size(190.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = size.minDimension * 0.12f
                        val inset = stroke / 2 + size.minDimension * 0.09f
                        val arcSize = Size(
                            size.width - inset * 2,
                            size.height - inset * 2,
                        )
                        var start = -90f
                        slices.forEach { (_, value, color) ->
                            val sweep = value.toFloat() / total * 360f
                            drawArc(
                                color = color,
                                startAngle = start + 1.3f,
                                sweepAngle = (sweep - 2.6f).coerceAtLeast(0f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke),
                            )
                            start += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            total.toString(),
                            fontSize = 24.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.W800,
                            color = AppColors.slate900,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "HARI",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.W700,
                            letterSpacing = 0.8.sp,
                            color = AppColors.slate400,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            slices.forEach { (label, value, color) ->
                Row(
                    modifier = Modifier.padding(bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.W500,
                        color = AppColors.slate600,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        value.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.W700,
                        color = AppColors.slate800,
                    )
                }
            }
        }
    }
}

/** Badge status: titik + label kapital, warna token status. */
@Composable
private fun HomeStatusBadge(status: String) {
    val (label, color, background, border) = when (status) {
        "tepat_waktu", "hadir", "pulang" -> HomeBadgeColors(
            statusLabel(status), AppColors.emerald, AppColors.emerald50,
            AppColors.emerald200,
        )
        "terlambat" -> HomeBadgeColors(
            "Telat", AppColors.amber, AppColors.amber50, AppColors.amber200,
        )
        "izin" -> HomeBadgeColors(
            "Izin", AppColors.sky, AppColors.sky50, AppColors.sky200,
        )
        "sakit" -> HomeBadgeColors(
            "Sakit", AppColors.violet, AppColors.violet50, AppColors.violet200,
        )
        "alfa" -> HomeBadgeColors(
            "Alpha", AppColors.rose, AppColors.rose50, AppColors.rose200,
        )
        "perlu_verifikasi" -> HomeBadgeColors(
            statusLabel(status), AppColors.amber, AppColors.amber50,
            AppColors.amber200,
        )
        else -> HomeBadgeColors(
            statusLabel(status), AppColors.slate500, AppColors.slate100,
            AppColors.slate200,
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
            fontWeight = FontWeight.W800,
            letterSpacing = 0.4.sp,
            color = color,
        )
    }
}

private data class HomeBadgeColors(
    val label: String,
    val color: Color,
    val background: Color,
    val border: Color,
)
