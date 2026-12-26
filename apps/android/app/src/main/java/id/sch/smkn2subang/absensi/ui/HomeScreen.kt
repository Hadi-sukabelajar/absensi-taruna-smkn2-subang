package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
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
import id.sch.smkn2subang.absensi.data.TodayResult
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Palet persis core/theme.dart referensi Flutter.
private val HomeBrand50 = Color(0xFFEEF7FF)
private val HomeBrand100 = Color(0xFFD8EDFF)
private val HomeBrand200 = Color(0xFFB9E0FF)
private val HomeBrand300 = Color(0xFF89CDFF)
private val HomeBrand700 = Color(0xFF0E5BBD)
private val HomeBrand900 = Color(0xFF0B2E59)
private val HomeBrand950 = Color(0xFF071F3D)
private val HomeLeaf200 = Color(0xFFB5E9C5)
private val HomeLeaf300 = Color(0xFF84D7A1)
private val HomeLeaf400 = Color(0xFF4CBD78)
private val HomeSlate50 = Color(0xFFF8FAFC)
private val HomeSlate100 = Color(0xFFF1F5F9)
private val HomeSlate200 = Color(0xFFE2E8F0)
private val HomeSlate400 = Color(0xFF94A3B8)
private val HomeSlate500 = Color(0xFF64748B)
private val HomeSlate600 = Color(0xFF475569)
private val HomeSlate800 = Color(0xFF1E293B)
private val HomeSlate900 = Color(0xFF0F172A)
private val HomeEmerald = Color(0xFF10B981)
private val HomeEmeraldDark = Color(0xFF047857)
private val HomeEmerald50 = Color(0xFFECFDF5)
private val HomeAmber = Color(0xFFF59E0B)
private val HomeAmberDark = Color(0xFFB45309)
private val HomeAmber50 = Color(0xFFFFFBEB)
private val HomeSky = Color(0xFF0EA5E9)
private val HomeSky50 = Color(0xFFF0F9FF)
private val HomeViolet = Color(0xFF8B5CF6)
private val HomeViolet50 = Color(0xFFF5F3FF)
private val HomeRose = Color(0xFFF43F5E)
private val HomeRose50 = Color(0xFFFFF1F2)

/**
 * Dashboard taruna meniru dashboard_screen.dart: sapaan, hero absen
 * gradien navy + ring kehadiran, grid statistik, komposisi donut,
 * aktivitas, dan kartu pengajuan. Data tetap dari API yang sama
 * (status hari ini + statistik bulan ini).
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        // --- Sapaan (AppPageHeader referensi) ---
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
                    ).uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = HomeSlate400,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "${homeGreeting(now.hour)}, " +
                        session.user.name.trim().split(" ").first(),
                    fontSize = 25.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.7).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HomeSlate900,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    (session.user.className?.let { "Kelas $it · " } ?: "") +
                        "Semangat menjalani hari, taruna.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = HomeSlate500,
                )
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton(
                onClick = {
                    statisticsReload += 1
                    onRefresh()
                },
                enabled = !loading,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(42.dp),
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = HomeSlate600,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (loading) "Memuat…" else "Muat ulang",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = HomeSlate600,
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        // --- Hero absen ---
        HomeHero(
            now = now,
            checkIn = checkIn,
            checkOut = checkOut,
            radiusMeters = settings?.radiusMeters?.toInt() ?: 150,
            persen = persen,
            loading = loading,
            onAttendance = onAttendance,
        )
        Spacer(Modifier.height(16.dp))

        if (loading && today == null) {
            HomeSkeleton(70)
            Spacer(Modifier.height(16.dp))
            HomeSkeleton(220)
        } else if (today == null) {
            MessageCard(
                "Status belum dapat dimuat dari server. Periksa internet lalu muat ulang.",
                MessageKind.Warning,
            )
        } else {
            // Status masuk/pulang hari ini (data kita punya dua catatan).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HomeTodayCard(
                    title = "Masuk",
                    record = checkIn,
                    emptyDetail = "Dibuka ${timeLabel(settings?.checkInOpensAt ?: "06:10")}, " +
                        "tepat waktu s.d. ${timeLabel(settings?.onTimeUntil ?: "07:30")}",
                    modifier = Modifier.weight(1f),
                )
                HomeTodayCard(
                    title = "Pulang",
                    record = checkOut,
                    emptyDetail = "Dibuka ${timeLabel(settings?.checkOutOpensAt ?: "15:30")}",
                    modifier = Modifier.weight(1f),
                )
            }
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

        // --- Grid statistik (StatTile referensi, 2 kolom di HP) ---
        when {
            statisticsLoading && statistics == null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSkeleton(76, Modifier.weight(1f))
                    HomeSkeleton(76, Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
                HomeSkeleton(300)
            }
            statistics != null -> {
                val stats = statistics!!
                HomeStatGrid(stats)
                Spacer(Modifier.height(16.dp))
                HomeCompositionCard(stats)
            }
            else -> MessageCard(
                statisticsError ?: "Statistik belum dapat dimuat dari server.",
                MessageKind.Warning,
            )
        }
        Spacer(Modifier.height(16.dp))

        // --- Aktivitas hari ini ---
        HomeCard {
            HomeSectionTitle(
                title = "Aktivitas Terbaru",
                description = "Riwayat absensi terakhir",
            )
            val records = today?.records.orEmpty()
                .sortedBy { it.recordedAt }
            if (records.isEmpty()) {
                HomeEmptyState(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Belum ada riwayat",
                    description = "Mulai dengan absen hari ini.",
                ) {
                    Button(
                        onClick = { onAttendance("masuk") },
                        enabled = !loading,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HomeBrand900,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.height(38.dp),
                    ) {
                        Text(
                            "Absen sekarang",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else {
                records.forEachIndexed { index, record ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(HomeSlate100),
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
                                .background(HomeSlate50),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = HomeSlate400,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                formatDateLongId(record.date),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = HomeSlate800,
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
                                fontSize = 10.sp,
                                color = HomeSlate400,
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
        HomeCard {
            HomeSectionTitle(
                title = "Pengajuan Izin",
                action = {
                    TextButton(
                        onClick = onOpenLeave,
                        modifier = Modifier.height(30.dp),
                    ) {
                        Text(
                            "Kelola",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HomeBrand700,
                        )
                    }
                },
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(HomeSlate50)
                    .padding(vertical = 16.dp, horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Tidak masuk hari ini? Ajukan izin atau sakit " +
                            "agar tercatat dan disetujui guru.",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = HomeSlate500,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenLeave,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(38.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Description,
                            contentDescription = null,
                            tint = HomeSlate600,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Ajukan Izin / Sakit",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HomeSlate600,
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

/** Hero gradien brand950→brand900→brand700 + lingkaran dekorasi + ring. */
@Composable
private fun HomeHero(
    now: ZonedDateTime,
    checkIn: AttendanceRecord?,
    checkOut: AttendanceRecord?,
    radiusMeters: Int,
    persen: Double,
    loading: Boolean,
    onAttendance: (String) -> Unit,
) {
    val sudah = checkIn != null
    val selesai = sudah && checkOut != null
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = Color(0x1A0B2E59),
                spotColor = Color(0x1A0B2E59),
            )
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(HomeBrand950, HomeBrand900, HomeBrand700),
                ),
            ),
    ) {
        // Lingkaran dekorasi kanan atas & kiri bawah.
        Box(
            Modifier
                .size(220.dp)
                .align(Alignment.TopEnd)
                .offset(x = 55.dp, y = (-80).dp)
                .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape),
        )
        Box(
            Modifier
                .size(130.dp)
                .align(Alignment.TopEnd)
                .offset(x = 10.dp, y = 15.dp)
                .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape),
        )
        Box(
            Modifier
                .size(110.dp)
                .align(Alignment.BottomStart)
                .offset(x = 120.dp, y = 30.dp)
                .clip(CircleShape)
                .background(HomeLeaf400.copy(alpha = 0.15f)),
        )

        Column(modifier = Modifier.padding(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (sudah) {
                                HomeLeaf400.copy(alpha = 0.15f)
                            } else {
                                Color(0xFFFBBF24).copy(alpha = 0.15f)
                            },
                        )
                        .border(
                            1.dp,
                            if (sudah) {
                                HomeLeaf300.copy(alpha = 0.3f)
                            } else {
                                Color(0xFFFCD34D).copy(alpha = 0.3f)
                            },
                            RoundedCornerShape(999.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (sudah) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Rounded.Schedule
                        },
                        contentDescription = null,
                        tint = if (sudah) HomeLeaf200 else Color(0xFFFDE68A),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (sudah) "SUDAH ABSEN" else "BELUM ABSEN",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                        color = if (sudah) HomeLeaf200 else Color(0xFFFDE68A),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        now.format(
                            DateTimeFormatter.ofPattern(
                                "d MMMM yyyy",
                                Locale.forLanguageTag("id-ID"),
                            ),
                        ),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HomeBrand100,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("HH:mm")),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 38.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-1.5).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    now.format(DateTimeFormatter.ofPattern(":ss")),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HomeBrand200,
                    modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
                )
                Text(
                    "WIB",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp,
                    color = HomeBrand300,
                    modifier = Modifier.padding(start = 8.dp, bottom = 5.dp),
                )
            }
            Spacer(Modifier.height(16.dp))

            Text(
                when {
                    selesai -> "Kehadiranmu sudah tercatat lengkap."
                    sudah -> "Absen masuk tercatat. Jangan lupa absen pulang."
                    else -> "Waktunya absen masuk."
                },
                fontSize = 19.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                when {
                    selesai ->
                        "Masuk pukul ${recordedTimeLabel(checkIn!!.recordedAt)}, " +
                            "pulang pukul ${recordedTimeLabel(checkOut!!.recordedAt)}. " +
                            "Terima kasih sudah disiplin."
                    sudah ->
                        "Absen pukul ${recordedTimeLabel(checkIn!!.recordedAt)} dengan " +
                            "status ${statusLabel(checkIn.status).lowercase()}. " +
                            "Terima kasih sudah disiplin."
                    else ->
                        "Pastikan GPS aktif dan izinkan kamera. Foto diambil " +
                            "langsung dari kamera depan sebagai bukti kehadiran."
                },
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = HomeBrand100.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(18.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onAttendance(if (sudah) "pulang" else "masuk")
                    },
                    enabled = !loading && !selesai,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = HomeBrand900,
                        disabledContainerColor = Color.White.copy(alpha = 0.55f),
                        disabledContentColor = HomeBrand900,
                    ),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(
                        if (sudah) {
                            Icons.Rounded.ArrowForward
                        } else {
                            Icons.Outlined.CheckCircle
                        },
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        when {
                            selesai -> "Sudah tercatat"
                            sudah -> "Absen pulang"
                            else -> "Absen sekarang"
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (radiusMeters > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = HomeLeaf300,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Radius $radiusMeters m dari sekolah",
                            fontSize = 10.sp,
                            color = HomeBrand100,
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                HomeProgressRing(persen = persen, size = 120)
            }
        }
    }
}

/** ProgressRing ui.dart: track putih 15%, busur leaf400→brand300. */
@Composable
private fun HomeProgressRing(persen: Double, size: Int) {
    Box(
        modifier = Modifier.size(size.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(
                this.size.width - stroke,
                this.size.height - stroke,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.15f),
                radius = (this.size.minDimension - stroke) / 2,
                style = Stroke(width = stroke),
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(HomeLeaf400, HomeBrand300),
                    center = Offset(this.size.width / 2, this.size.height / 2),
                ),
                startAngle = -90f,
                sweepAngle = (persen.coerceIn(0.0, 100.0) / 100.0 * 360.0).toFloat(),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${persen.roundToInt()}%",
                fontSize = (size * 0.18f).sp,
                lineHeight = (size * 0.18f).sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "KEHADIRAN",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

/** Kartu status masuk/pulang gaya item referensi. */
@Composable
private fun HomeTodayCard(
    title: String,
    record: AttendanceRecord?,
    emptyDetail: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x0F0B2E59),
                spotColor = Color(0x0F0B2E59),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, HomeSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = HomeSlate400,
                modifier = Modifier.weight(1f),
            )
            HomeStatusBadge(record?.status ?: "belum")
        }
        Spacer(Modifier.height(10.dp))
        if (record == null) {
            Text(
                "Belum tercatat",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeSlate800,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                emptyDetail,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                color = HomeSlate400,
            )
        } else {
            Text(
                recordedTimeLabel(record.recordedAt),
                fontSize = 22.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeSlate900,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                statusLabel(record.status),
                fontSize = 10.sp,
                color = HomeSlate500,
            )
        }
    }
}

/** Grid StatTile referensi: 2 kolom, ikon 36 di kotak 10. */
@Composable
private fun HomeStatGrid(stats: AttendanceStatistics) {
    val items = listOf(
        HomeStatItem(
            Icons.Outlined.CheckCircle, "Hadir", stats.hadir,
            HomeEmerald, HomeEmerald50,
        ),
        HomeStatItem(
            Icons.Rounded.Schedule, "Telat", stats.terlambat,
            HomeAmber, HomeAmber50,
        ),
        HomeStatItem(
            Icons.Outlined.Description, "Izin", stats.izin,
            HomeBrand700, HomeBrand50,
        ),
        HomeStatItem(
            Icons.Outlined.EventAvailable, "Sakit", stats.sakit,
            HomeViolet, HomeViolet50,
        ),
        HomeStatItem(
            Icons.Outlined.Cancel, "Alpha", stats.alfa,
            HomeRose, HomeRose50,
        ),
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

private data class HomeStatItem(
    val icon: ImageVector,
    val label: String,
    val value: Int,
    val foreground: Color,
    val background: Color,
)

@Composable
private fun HomeStatTile(item: HomeStatItem, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, HomeSlate200.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(item.background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                item.icon,
                contentDescription = null,
                tint = item.foreground,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                item.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HomeSlate500,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                item.value.toString(),
                maxLines = 1,
                fontSize = 22.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeSlate900,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "Bulan ini",
                maxLines = 1,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = HomeSlate400,
            )
        }
    }
}

/** Kartu Komposisi: donut + legenda dari statistik bulan ini. */
@Composable
private fun HomeCompositionCard(stats: AttendanceStatistics) {
    val slices = listOf(
        Triple("Hadir", stats.hadir, HomeEmerald),
        Triple("Telat", stats.terlambat, HomeAmber),
        Triple("Izin", stats.izin, HomeSky),
        Triple("Sakit", stats.sakit, HomeViolet),
        Triple("Alpha", stats.alfa, HomeRose),
    ).filter { it.second > 0 }
    val total = slices.sumOf { it.second }

    HomeCard {
        HomeSectionTitle(
            title = "Komposisi",
            description = "Kehadiran bulan ini",
            action = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (stats.percentage >= 80) HomeEmerald50 else HomeAmber50,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = if (stats.percentage >= 80) {
                            HomeEmeraldDark
                        } else {
                            HomeAmberDark
                        },
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${stats.percentage.roundToInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                        color = if (stats.percentage >= 80) {
                            HomeEmeraldDark
                        } else {
                            HomeAmberDark
                        },
                    )
                }
            },
        )
        if (slices.isEmpty()) {
            HomeEmptyState(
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
                            fontWeight = FontWeight.ExtraBold,
                            color = HomeSlate900,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "HARI",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = HomeSlate400,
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = HomeSlate600,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        value.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HomeSlate800,
                    )
                }
            }
        }
    }
}

/** StatusBadge ui.dart: titik + label kapital 9sp, border tipis. */
@Composable
private fun HomeStatusBadge(status: String) {
    val (label, color, background, border) = when (status) {
        "tepat_waktu", "hadir", "pulang" -> HomeBadgeColors(
            statusLabel(status), HomeEmerald, HomeEmerald50, Color(0xFFA7F3D0),
        )
        "terlambat" -> HomeBadgeColors(
            "Telat", HomeAmber, HomeAmber50, Color(0xFFFDE68A),
        )
        "izin" -> HomeBadgeColors(
            "Izin", HomeSky, HomeSky50, Color(0xFFBAE6FD),
        )
        "sakit" -> HomeBadgeColors(
            "Sakit", HomeViolet, HomeViolet50, Color(0xFFDDD6FE),
        )
        "alfa" -> HomeBadgeColors(
            "Alpha", HomeRose, HomeRose50, Color(0xFFFECDD3),
        )
        "perlu_verifikasi" -> HomeBadgeColors(
            statusLabel(status), HomeAmber, HomeAmber50, Color(0xFFFDE68A),
        )
        else -> HomeBadgeColors(
            statusLabel(status), HomeSlate500, HomeSlate100, HomeSlate200,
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

private data class HomeBadgeColors(
    val label: String,
    val color: Color,
    val background: Color,
    val border: Color,
)

/** AppCard referensi: putih radius 18 border slate200, padding 20. */
@Composable
private fun HomeCard(content: @Composable () -> Unit) {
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
            .border(1.dp, HomeSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(20.dp),
    ) {
        content()
    }
}

/** SectionTitle ui.dart: judul 16 w800 + deskripsi 11,5 + aksi kanan. */
@Composable
private fun HomeSectionTitle(
    title: String,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.padding(bottom = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 16.sp,
                letterSpacing = (-0.2).sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeSlate900,
            )
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    description,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = HomeSlate500,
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
private fun HomeEmptyState(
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
                .background(HomeBrand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = HomeBrand700,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = HomeSlate800,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = HomeSlate500,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

/** AppSkeleton ui.dart: blok slate100. */
@Composable
private fun HomeSkeleton(heightDp: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(HomeSlate100),
    )
}
