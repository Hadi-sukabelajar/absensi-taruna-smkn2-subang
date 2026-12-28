package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.DashboardSummary
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Dashboard guru/admin sesuai mockup `Guru: Beranda`: kepala halaman,
 * kartu gelap sapaan + cincin persen hadir, grid statistik 2 kolom
 * (angka 24 w800 warna status), status hari ini, siswa belum absen,
 * dan akses cepat. Tanpa jadwal piket dan tanpa tren 7 hari (API kita
 * tidak mengirim data tren / daftar belum absen).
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

        // Kepala halaman mockup: eyebrow tanggal, judul, deskripsi, aksi.
        Column {
            Text(
                formatDateLongId(
                    summary?.date?.takeIf { it.isNotBlank() }
                        ?: isoDate(todayJakarta()),
                ).uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.8.sp,
                color = AppColors.slate400,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                if (session.user.isAdmin) "Dashboard Admin" else "Dashboard Wali Kelas",
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.5).sp,
                color = AppColors.slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Pantau kehadiran dan pengajuan izin kelasmu.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = AppColors.slate500,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenRecap,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppColors.line),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = AppColors.slate700,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(
                    Icons.Rounded.BarChart, contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text("Rekap kelas", fontSize = 14.sp, fontWeight = FontWeight.W700)
            }
        }

        if (loading && summary == null) {
            GuruSkeleton()
        } else if (summary == null) {
            ErrorState(
                message = errorMessage ?: "Data tidak tersedia.",
                onRetry = { load() },
                title = "Gagal memuat dashboard wali kelas",
            )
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

            // Grid statistik 2 kolom gaya mockup: putih radius 16, angka status.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.Groups, "Total taruna", "${current.totalTaruna}",
                    Modifier.weight(1f), StatTone.Brand,
                    hint = session.user.className?.takeIf { it.isNotBlank() } ?: "Semua kelas",
                )
                StatTile(
                    Icons.Outlined.CheckCircle, "Hadir", "${current.hadir}",
                    Modifier.weight(1f), StatTone.Green, hint = "Hari ini",
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Rounded.Schedule, "Terlambat", "${current.terlambat}",
                    Modifier.weight(1f), StatTone.Amber, hint = "Hari ini",
                )
                StatTile(
                    Icons.Outlined.PersonOff, "Belum absen", "${current.belumAbsen}",
                    Modifier.weight(1f), StatTone.Rose, hint = "Hari ini",
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Outlined.Description, "Izin menunggu", "${current.pendingLeave}",
                    Modifier.weight(1f), StatTone.Brand, hint = "Perlu approval",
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

/** Kartu gelap sapaan (`#06254A`, radius 16): pill kelas, cta, cincin hadir. */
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.brand950)
            .padding(24.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Groups, contentDescription = null,
                tint = AppColors.brand300, modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                kelas,
                fontSize = 11.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.4.sp,
                color = AppColors.brand100,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Selamat datang, ${nama.substringBefore(' ')}.",
            fontSize = 22.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.W800,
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
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AppColors.onInkMuted,
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onApproval,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = AppColors.brand950,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(
                    Icons.Outlined.FactCheck, contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Approval izin",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W700,
                    maxLines = 1,
                )
                if (izinMenunggu > 0) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AppColors.rose)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            "$izinMenunggu",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.W800,
                            color = Color.White,
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onAttendance,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(
                    Icons.Outlined.Assignment, contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Daftar absensi",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W700,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ProgressRing(
                value = persen.toDouble(),
                size = 120.dp,
                sublabel = "Hadir hari ini",
            )
        }
    }
}

@Composable
private fun StatusHariIniCard(current: DashboardSummary) {
    AppCard {
        SectionTitle("Status Hari Ini", "Distribusi kehadiran kelas")
        val rows = listOf(
            Triple("Hadir", current.hadir, AppColors.emerald),
            Triple("Terlambat", current.terlambat, AppColors.amber),
            Triple("Izin", current.izin, AppColors.sky),
            Triple("Sakit", current.sakit, AppColors.violet),
            Triple("Alfa", current.alfa, AppColors.rose),
        )
        rows.forEach { (label, count, color) ->
            val fraction = if (current.totalTaruna > 0) {
                (count.toFloat() / current.totalTaruna).coerceIn(0f, 1f)
            } else {
                0f
            }
            Column(Modifier.padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.W600,
                        color = AppColors.slate600,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "$count",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.W800,
                        color = AppColors.slate900,
                    )
                    Text(
                        " (${if (current.totalTaruna > 0) {
                            (count * 100f / current.totalTaruna).roundToInt()
                        } else {
                            0
                        }}%)",
                        fontSize = 11.sp,
                        color = AppColors.slate400,
                    )
                }
                Spacer(Modifier.height(7.dp))
                LineBar(value = fraction, color = color)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.slate50)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Belum absen",
                fontSize = 13.sp,
                fontWeight = FontWeight.W600,
                color = AppColors.slate500,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${current.belumAbsen}",
                fontSize = 18.sp,
                fontWeight = FontWeight.W800,
                color = AppColors.slate900,
            )
        }
    }
}

@Composable
private fun BelumAbsenCard(belum: Int, onApproval: () -> Unit) {
    AppCard {
        SectionTitle(
            title = "Siswa Belum Absen",
            description = "$belum siswa perlu ditindaklanjuti",
            action = {
                TextButton(
                    onClick = onApproval,
                    modifier = Modifier.height(32.dp),
                ) {
                    Text(
                        "Approval",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.W700,
                        color = AppColors.brand600,
                    )
                }
            },
        )
        if (belum == 0) {
            EmptyState(
                icon = Icons.Outlined.CheckCircle,
                title = "Semua siswa sudah absen",
                description = "Tidak ada yang perlu ditindaklanjuti hari ini.",
            )
        } else {
            // API kita hanya memberi jumlah, bukan daftar nama seperti referensi.
            EmptyState(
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
    AppCard {
        SectionTitle("Akses Cepat")
        AksesItem(
            Icons.Outlined.FactCheck, AppColors.amber, AppColors.amber50,
            "Approval Izin", "$izinMenunggu menunggu", onApproval,
        )
        Spacer(Modifier.height(8.dp))
        AksesItem(
            Icons.Rounded.BarChart, AppColors.brand600, AppColors.brand50,
            "Rekap Kelas", "Lihat rekap bulanan", onRecap,
        )
        Spacer(Modifier.height(8.dp))
        AksesItem(
            Icons.Outlined.Assignment, AppColors.violet, AppColors.violet50,
            "Daftar Absensi", "Lihat & koreksi absensi taruna", onAttendance,
        )
        Spacer(Modifier.height(14.dp))
        InfoNote(
            icon = Icons.Outlined.CalendarMonth,
            text = "Absensi otomatis ditandai alfa oleh sistem setiap hari.",
        )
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
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.slate50)
            .border(1.dp, AppColors.line, RoundedCornerShape(14.dp))
            .clickable { onTap() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(latar),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = warna, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.W700,
                color = AppColors.slate900,
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = AppColors.slate500)
        }
        Icon(
            Icons.Rounded.ArrowForward, contentDescription = null,
            tint = AppColors.slate400, modifier = Modifier.size(16.dp),
        )
    }
}

/** Skeleton halaman referensi (`AppSkeleton`): blok putih-abu radius 16. */
@Composable
private fun GuruSkeleton() {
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
