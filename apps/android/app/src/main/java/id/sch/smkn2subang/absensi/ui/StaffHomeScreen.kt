package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.DashboardSummary
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Palet persis core/theme.dart referensi Flutter.
private val Brand50 = Color(0xFFEEF7FF)
private val Brand100 = Color(0xFFD8EDFF)
private val Brand300 = Color(0xFF89CDFF)
private val Brand700 = Color(0xFF0E5BBD)
private val Brand800 = Color(0xFF0E4C96)
private val Brand900 = Color(0xFF0B2E59)
private val Brand950 = Color(0xFF071F3D)
private val Leaf400 = Color(0xFF4CBD78)
private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate300 = Color(0xFFCBD5E1)
private val Slate400 = Color(0xFF94A3B8)
private val Slate500 = Color(0xFF64748B)
private val Slate600 = Color(0xFF475569)
private val Slate800 = Color(0xFF1E293B)
private val Slate900 = Color(0xFF0F172A)
private val Emerald = Color(0xFF10B981)
private val EmeraldDark = Color(0xFF047857)
private val Emerald50 = Color(0xFFECFDF5)
private val Amber = Color(0xFFF59E0B)
private val Amber50 = Color(0xFFFFFBEB)
private val Sky = Color(0xFF0EA5E9)
private val Violet = Color(0xFF8B5CF6)
private val Violet50 = Color(0xFFF5F3FF)
private val Rose = Color(0xFFF43F5E)
private val Rose50 = Color(0xFFFFF1F2)

/**
 * Dashboard guru/admin meniru guru_dashboard_screen.dart: header halaman,
 * hero gradien brand + ring persen hadir, stat tile, status hari ini,
 * siswa belum absen, dan akses cepat. Tanpa jadwal piket dan tanpa tren
 * 7 hari (API kita tidak mengirim data tren / daftar belum absen).
 */
@Composable
fun StaffHomeScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenApproval: () -> Unit,
    onOpenRecap: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var summary by remember { mutableStateOf<DashboardSummary?>(null) }

    fun load() {
        loading = true
        scope.launch {
            try {
                summary = ApiClient(baseUrl).dashboardSummary(session.token)
                errorMessage = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Ringkasan gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandBar()

        // AppPageHeader referensi: eyebrow tanggal, judul, deskripsi, aksi.
        Column {
            Text(
                formatDateLongId(
                    summary?.date?.takeIf { it.isNotBlank() }
                        ?: isoDate(todayJakarta()),
                ).uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = Slate400,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                if (session.user.isAdmin) "Dashboard Admin" else "Dashboard Wali Kelas",
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                color = Slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Pantau kehadiran dan pengajuan izin kelasmu.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Slate500,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenRecap,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Slate700Text,
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, Slate200),
                modifier = Modifier.height(42.dp),
            ) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Rekap kelas", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (loading && summary == null) {
            GuruSkeleton()
        } else if (summary == null) {
            RefCard {
                RefEmpty(
                    icon = Icons.Rounded.CloudOff,
                    title = "Gagal memuat dashboard wali kelas",
                    description = errorMessage ?: "Data tidak tersedia.",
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
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Coba lagi", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            val current = summary!!
            MessageCard(errorMessage)

            HeroGuru(
                kelas = session.user.className?.takeIf { it.isNotBlank() }
                    ?: "${roleLabel(session.user.role)} · SMKN 2 Subang",
                nama = session.user.name,
                total = current.totalTaruna,
                jumlahHadir = current.hadir + current.terlambat,
                belum = current.belumAbsen,
                izinMenunggu = current.pendingLeave,
                onApproval = onOpenApproval,
                onAttendance = onOpenAttendance,
            )

            // StatTile referensi, 2 kolom di ponsel.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.Groups, "Total taruna", "${current.totalTaruna}",
                    Brand700, Brand50,
                    hint = session.user.className?.takeIf { it.isNotBlank() } ?: "Semua kelas",
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    Icons.Outlined.CheckCircle, "Hadir", "${current.hadir}",
                    Emerald, Emerald50, hint = "Hari ini", modifier = Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Rounded.Schedule, "Terlambat", "${current.terlambat}",
                    Amber, Amber50, hint = "Hari ini", modifier = Modifier.weight(1f),
                )
                StatTile(
                    Icons.Outlined.PersonOff, "Belum absen", "${current.belumAbsen}",
                    Rose, Rose50, hint = "Hari ini", modifier = Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.Description, "Izin menunggu", "${current.pendingLeave}",
                    Violet, Violet50, hint = "Perlu approval", modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.weight(1f))
            }

            StatusHariIniCard(current)
            BelumAbsenCard(current.belumAbsen, onOpenApproval)
            AksesCepatCard(
                izinMenunggu = current.pendingLeave,
                onApproval = onOpenApproval,
                onRecap = onOpenRecap,
                onAttendance = onOpenAttendance,
            )
        }

        SecondaryButton(
            text = if (loading) "Memuat..." else "Muat Ulang",
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            onClick = { load() },
        )
    }
}

private val Slate700Text = Color(0xFF334155)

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
private fun RefSectionTitle(
    title: String,
    description: String? = null,
    action: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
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
        if (action != null) {
            Spacer(Modifier.width(12.dp))
            action()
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
private fun HeroGuru(
    kelas: String,
    nama: String,
    total: Int,
    jumlahHadir: Int,
    belum: Int,
    izinMenunggu: Int,
    onApproval: () -> Unit,
    onAttendance: () -> Unit,
) {
    val persen = if (total > 0) jumlahHadir * 100f / total else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Brand950, Brand900, Brand700),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            )
            .padding(20.dp),
    ) {
        // Lingkaran dekoratif kanan atas + noda leaf, seperti referensi.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 60.dp, y = (-80).dp)
                .size(220.dp)
                .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-70).dp, y = 40.dp)
                .size(120.dp)
                .clip(CircleShape)
                .background(Leaf400.copy(alpha = 0.15f)),
        )
        Column {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Groups, contentDescription = null,
                    tint = Brand100, modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    kelas,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    color = Brand100,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Selamat datang, ${nama.substringBefore(' ')}.",
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "$jumlahHadir dari $total siswa sudah tercatat hari ini." +
                    if (belum > 0) {
                        " Masih ada $belum siswa yang belum absen."
                    } else {
                        " Semua siswa sudah absen."
                    },
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = Brand100.copy(alpha = 0.78f),
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApproval,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Brand900,
                    ),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(
                        Icons.Outlined.FactCheck, contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Approval izin", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    if (izinMenunggu > 0) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Rose)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                "$izinMenunggu",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onAttendance,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, Color.White.copy(alpha = 0.2f),
                    ),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(
                        Icons.Outlined.Assignment, contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Daftar absensi", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ProgressRing(persen)
            }
        }
    }
}

/** ProgressRing ui.dart: trek putih 15%, gradien leaf400 → brand300. */
@Composable
private fun ProgressRing(persen: Float) {
    Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(120.dp)) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = Color.White.copy(alpha = 0.15f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke),
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(Leaf400, Brand300)),
                startAngle = -90f,
                sweepAngle = 360f * (persen.coerceIn(0f, 100f) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${persen.roundToInt()}%",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "HADIR HARI INI",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.62f),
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
    hint: String?,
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
            if (hint != null) {
                Spacer(Modifier.height(5.dp))
                Text(
                    hint,
                    fontSize = 10.sp,
                    color = Slate400,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatusHariIniCard(current: DashboardSummary) {
    RefCard {
        RefSectionTitle("Status Hari Ini", "Distribusi kehadiran kelas")
        val rows = listOf(
            Triple("Hadir", current.hadir, Emerald),
            Triple("Terlambat", current.terlambat, Amber),
            Triple("Izin", current.izin, Sky),
            Triple("Sakit", current.sakit, Violet),
            Triple("Alfa", current.alfa, Rose),
        )
        rows.forEach { (label, count, color) ->
            Column(Modifier.padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Slate600,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "$count",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Slate800,
                    )
                    Text(
                        " (${if (current.totalTaruna > 0) {
                            (count * 100f / current.totalTaruna).roundToInt()
                        } else {
                            0
                        }}%)",
                        fontSize = 10.sp,
                        color = Slate400,
                    )
                }
                Spacer(Modifier.height(6.dp))
                // LineBar ui.dart: trek slate100, tinggi 6.
                Box(
                    Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Slate100),
                ) {
                    val fraction = if (current.totalTaruna > 0) {
                        (count.toFloat() / current.totalTaruna).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    if (fraction > 0f) {
                        Box(
                            Modifier.fillMaxWidth(fraction).height(6.dp)
                                .clip(RoundedCornerShape(6.dp)).background(color),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Slate50)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Belum absen",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Slate500,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${current.belumAbsen}",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Slate900,
            )
        }
    }
}

@Composable
private fun BelumAbsenCard(belum: Int, onApproval: () -> Unit) {
    RefCard {
        RefSectionTitle(
            title = "Siswa Belum Absen",
            description = "$belum siswa perlu ditindaklanjuti",
            action = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brand50)
                        .clickable { onApproval() }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.ArrowForward, contentDescription = null,
                        tint = Brand800, modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Approval",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Brand800,
                    )
                }
            },
        )
        if (belum == 0) {
            RefEmpty(
                icon = Icons.Outlined.CheckCircle,
                title = "Semua siswa sudah absen",
                description = "Tidak ada yang perlu ditindaklanjuti hari ini.",
            )
        } else {
            // API kita hanya memberi jumlah, bukan daftar nama seperti referensi.
            RefEmpty(
                icon = Icons.Outlined.PersonOff,
                title = "$belum taruna belum absen",
                description = "Buka daftar absensi untuk melihat dan menindaklanjutinya.",
            )
        }
    }
}

@Composable
private fun AksesCepatCard(
    izinMenunggu: Int,
    onApproval: () -> Unit,
    onRecap: () -> Unit,
    onAttendance: () -> Unit,
) {
    RefCard {
        RefSectionTitle("Akses Cepat")
        AksesItem(
            Icons.Outlined.FactCheck, Amber, Amber50,
            "Approval Izin", "$izinMenunggu menunggu", onApproval,
        )
        Spacer(Modifier.height(8.dp))
        AksesItem(
            Icons.Rounded.BarChart, Brand700, Brand50,
            "Rekap Kelas", "Lihat rekap bulanan", onRecap,
        )
        Spacer(Modifier.height(8.dp))
        AksesItem(
            Icons.Outlined.Assignment, Violet, Violet50,
            "Daftar Absensi", "Lihat & koreksi absensi taruna", onAttendance,
        )
        Spacer(Modifier.height(14.dp))
        // InfoNote ui.dart.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brand50)
                .border(1.dp, Brand700.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                .padding(14.dp),
        ) {
            Icon(
                Icons.Outlined.CalendarMonth, contentDescription = null,
                tint = Brand700, modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "Absensi otomatis ditandai alfa oleh sistem setiap hari.",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = Brand700,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AksesItem(
    icon: ImageVector,
    warna: Color,
    latar: Color,
    title: String,
    subtitle: String,
    onTap: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Slate100, RoundedCornerShape(16.dp))
            .clickable { onTap() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(latar),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = warna, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Slate800)
            Text(subtitle, fontSize = 9.sp, color = Slate400)
        }
        Icon(
            Icons.Rounded.ArrowForward, contentDescription = null,
            tint = Slate300, modifier = Modifier.size(16.dp),
        )
    }
}

/** Skeleton _GuruSkeleton referensi. */
@Composable
private fun GuruSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SkeletonBox(70, 16)
        SkeletonBox(220, 20)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { SkeletonBox(76, 12) }
            Box(Modifier.weight(1f)) { SkeletonBox(76, 12) }
        }
        SkeletonBox(300, 18)
    }
}

@Composable
private fun SkeletonBox(heightDp: Int, radiusDp: Int) {
    Box(
        Modifier.fillMaxWidth().height(heightDp.dp)
            .clip(RoundedCornerShape(radiusDp.dp)).background(Slate100),
    )
}
