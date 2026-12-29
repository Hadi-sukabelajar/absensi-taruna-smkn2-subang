package id.sch.smkn2subang.absensi.ui

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.R
import id.sch.smkn2subang.absensi.data.AttendanceStatistics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Palet redesign STEMPERT (mockup `Redesign STEMPERT-project`):
 * latar `#F5F7FA`, tinta `#06254A`, abu `#5B6776`, garis `#E3E8EF`,
 * aksen `#0A62BD`, dan status hadir/terlambat/izin/alfa. Layar satu
 * paket bisa memakai [AppColors] langsung tanpa import.
 */
object AppColors {
    val brand50 = Color(0xFFE6F1FC)
    val brand100 = Color(0xFFD3E7FA)
    val brand200 = Color(0xFFB4D6F6)
    val brand300 = Color(0xFF86BCED)
    val brand400 = Color(0xFF4E97DD)
    val brand500 = Color(0xFF2379C9)
    val brand600 = Color(0xFF0A62BD)
    val brand700 = Color(0xFF0953A1)
    val brand800 = Color(0xFF0A4585)
    val brand900 = Color(0xFF083A6E)
    val brand950 = Color(0xFF06254A)

    val leaf50 = Color(0xFFE9F5EF)
    val leaf100 = Color(0xFFD6EBE0)
    val leaf200 = Color(0xFFB4DBC9)
    val leaf300 = Color(0xFF8AC5A9)
    val leaf400 = Color(0xFF4FA97F)
    val leaf500 = Color(0xFF17734A)
    val leaf600 = Color(0xFF14693B)
    val leaf700 = Color(0xFF0F5533)

    val slate50 = Color(0xFFFAFBFC)
    val slate100 = Color(0xFFF1F4F8)
    val slate200 = Color(0xFFE3E8EF)
    val slate300 = Color(0xFFD3DAE3)
    val slate400 = Color(0xFF97A2B1)
    val slate500 = Color(0xFF5B6776)
    val slate600 = Color(0xFF475466)
    val slate700 = Color(0xFF3A4557)
    val slate800 = Color(0xFF1F3348)
    val slate900 = Color(0xFF06254A)

    val emerald = Color(0xFF17734A)
    val emeraldDark = Color(0xFF14693B)
    val emerald50 = Color(0xFFE9F5EF)
    val amber = Color(0xFF8A5A00)
    val amberDark = Color(0xFF6E4800)
    val amber50 = Color(0xFFFAF1E2)
    val sky = Color(0xFF0A62BD)
    val skyDark = Color(0xFF0953A1)
    val sky50 = Color(0xFFE6F1FC)
    val violet = Color(0xFF6D43C9)
    val violetDark = Color(0xFF5B34AE)
    val violet50 = Color(0xFFF1EBFD)
    val rose = Color(0xFFB3261E)
    val roseDark = Color(0xFF8F1E18)
    val rose50 = Color(0xFFFBEAE9)

    /** Border pill status (hadir/terlambat/izin/sakit/alfa), pasangan 200 dari warna status. */
    val emerald200 = Color(0xFFA7F3D0)
    val amber200 = Color(0xFFFDE68A)
    val sky200 = Color(0xFFBAE6FD)
    val violet200 = Color(0xFFDDD6FE)
    val rose200 = Color(0xFFFECDD3)

    val background = Color(0xFFF5F7FA)
    val surface = Color.White

    /** Tinta utama desain (teks judul, kartu gelap, tombol gelap). */
    val ink = Color(0xFF06254A)

    /** Garis pemisah kartu/field sesuai desain (`#E3E8EF`). */
    val line = Color(0xFFE3E8EF)

    /** Teks sekunder di atas kartu gelap (`#C8D5E6`). */
    val onInkMuted = Color(0xFFC8D5E6)

    /** Latar area kamera selfie sesuai desain (`#25364A`). */
    val cameraPlaceholder = Color(0xFF25364A)

    /** Bayangan kartu aktif di riwayat: tinta 8% (`#1406254A`). */
    val shadow = Color(0x1406254A)
}

/**
 * Keluarga Plus Jakarta Sans (400/600/700/800) sesuai desain.
 * Dipakai seluruh [androidx.compose.material3.Typography] lewat
 * [androidx.compose.material3.MaterialTheme], jadi `Text` turunan
 * ikut memakai font ini tanpa menyetel `fontFamily` satu per satu.
 */
object AppFont {
    val family = FontFamily(
        Font(R.font.plus_jakarta_sans_regular, FontWeight.W400),
        Font(R.font.plus_jakarta_sans_semibold, FontWeight.W600),
        Font(R.font.plus_jakarta_sans_bold, FontWeight.W700),
        Font(R.font.plus_jakarta_sans_extrabold, FontWeight.W800),
    )
}

/**
 * Kartu dasar sesuai desain: putih, radius 16, garis `#E3E8EF` 1px
 * tanpa bayangan. Varian [gradient] tanpa garis dengan bayangan
 * lebih dalam, seperti kartu hero.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    gradient: Brush? = null,
    borderRadius: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(borderRadius)
    val inner: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (gradient != null) Modifier.background(gradient) else Modifier,
                )
                .padding(padding),
        ) {
            content()
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = if (gradient == null) Color.White else Color.Transparent,
            border = if (gradient == null) {
                BorderStroke(1.dp, AppColors.line)
            } else {
                null
            },
            shadowElevation = if (gradient == null) 0.dp else 6.dp,
            content = inner,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = if (gradient == null) Color.White else Color.Transparent,
            border = if (gradient == null) {
                BorderStroke(1.dp, AppColors.line)
            } else {
                null
            },
            shadowElevation = if (gradient == null) 0.dp else 6.dp,
            content = inner,
        )
    }
}

/** Kepala layar: emblem STEMPERT + judul + subjudul, rata tengah. */
@Composable
fun BrandHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    emblemSize: Int = 88,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.logo_emblem),
            contentDescription = "Logo STEMPERT",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(emblemSize.dp),
        )
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.slate500,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Baris merek ringkas persis sisi kiri `_TopBar` referensi:
 * logo dalam kotak putih radius 12 + STEMPERT / Absensi Taruna.
 */
@Composable
fun BrandBar(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, AppColors.slate200, RoundedCornerShape(12.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.logo_emblem),
                contentDescription = "Logo STEMPERT",
                contentScale = ContentScale.Fit,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "STEMPERT",
                fontSize = 8.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = 1.4.sp,
                color = AppColors.brand600,
            )
            Text(
                "Absensi Taruna",
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.W800,
                color = AppColors.slate900,
            )
        }
    }
}

enum class MessageKind { Error, Success, Info, Warning }

/** Pesan sebaris gaya InfoNote referensi: tint lembut + ikon. */
@Composable
fun MessageCard(message: String?, kind: MessageKind = MessageKind.Error) {
    if (message.isNullOrBlank()) return
    val (container, content, icon) = when (kind) {
        MessageKind.Error -> Triple(AppColors.rose50, AppColors.roseDark, Icons.Filled.Error)
        MessageKind.Success -> Triple(
            AppColors.emerald50, AppColors.emeraldDark, Icons.Filled.CheckCircle,
        )
        MessageKind.Info -> Triple(AppColors.brand50, AppColors.brand700, Icons.Filled.Info)
        MessageKind.Warning -> Triple(
            AppColors.amber50, AppColors.amberDark, Icons.Filled.WarningAmber,
        )
    }
    InfoNote(icon = icon, color = content, background = container) {
        Text(
            message,
            fontSize = 12.sp,
            lineHeight = 18.6.sp,
            fontWeight = FontWeight.W500,
            color = content,
        )
    }
}

/** Kompatibilitas pemanggil lama: error tampil sebagai catatan merah muda. */
@Composable
fun ErrorText(message: String?) {
    MessageCard(message, MessageKind.Error)
}

/**
 * Catatan info referensi (`InfoNote`): radius 16, border warna ikon
 * 14%, ikon 18, teks 12/1.55 w500 sewarna ikon.
 */
@Composable
fun InfoNote(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = AppColors.brand700,
    background: Color = AppColors.brand50,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.dp, color.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Varian teks polos dari [InfoNote]. */
@Composable
fun InfoNote(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AppColors.brand700,
    background: Color = AppColors.brand50,
) {
    InfoNote(icon = icon, modifier = modifier, color = color, background = background) {
        Text(
            text,
            fontSize = 12.sp,
            lineHeight = 18.6.sp,
            fontWeight = FontWeight.W500,
            color = color,
        )
    }
}

/**
 * Tombol utama sesuai desain: aksen `#0A62BD`, radius 14, tinggi 52,
 * teks 15 w700 putih.
 */
@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = AppColors.brand600,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White,
            disabledContainerColor = AppColors.slate200,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.W700)
    }
}

/** Tombol utama padat: aksen `#0A62BD`, radius 12, tinggi 48. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = AppColors.brand600,
    contentColor: Color = Color.White,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = AppColors.slate200,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.W700)
    }
}

/** Tombol sekunder sesuai desain: putih, garis `#E3E8EF`, teks tinta. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (enabled) AppColors.line else AppColors.slate100,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = AppColors.slate900,
            disabledContainerColor = Color.White,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 11.dp),
        modifier = modifier.height(52.dp),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.W700)
    }
}

/** Label status kecil berbentuk pil, gaya AppBadge referensi. */
@Composable
fun StatusPill(text: String, container: Color, content: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text,
            color = content,
            fontSize = 10.sp,
            fontWeight = FontWeight.W700,
            letterSpacing = 0.2.sp,
        )
    }
}

enum class AppBadgeTone { Slate, Green, Amber, Blue, Rose, Violet, Brand }

/** Badge referensi (`AppBadge`): pil tint + teks 10 w700. */
@Composable
fun AppBadge(
    label: String,
    modifier: Modifier = Modifier,
    tone: AppBadgeTone = AppBadgeTone.Slate,
    icon: ImageVector? = null,
) {
    val (foreground, background) = when (tone) {
        AppBadgeTone.Green -> AppColors.emeraldDark to AppColors.emerald50
        AppBadgeTone.Amber -> AppColors.amberDark to AppColors.amber50
        AppBadgeTone.Blue -> AppColors.skyDark to AppColors.sky50
        AppBadgeTone.Rose -> AppColors.roseDark to AppColors.rose50
        AppBadgeTone.Violet -> AppColors.violetDark to AppColors.violet50
        AppBadgeTone.Brand -> AppColors.brand800 to AppColors.brand50
        AppBadgeTone.Slate -> AppColors.slate600 to AppColors.slate100
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            label,
            color = foreground,
            fontSize = 10.sp,
            fontWeight = FontWeight.W700,
            letterSpacing = 0.2.sp,
        )
    }
}

/** Inisial nama seperti `initials()` referensi: maks 2 kata. */
fun initialsOf(name: String?): String {
    val parts = name?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }
        ?: return "?"
    if (parts.isEmpty()) return "?"
    return parts.take(2).joinToString("") { it.first().uppercase() }
}

/** Avatar inisial referensi: lingkaran gradasi brand700 → brand950. */
@Composable
fun AvatarInitial(
    name: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    ring: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(AppColors.brand700, AppColors.brand950),
                ),
            )
            .then(
                if (ring) {
                    Modifier.border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initialsOf(name),
            color = Color.White,
            fontSize = (size.value * 0.28f).sp,
            fontWeight = FontWeight.W800,
            letterSpacing = 0.4.sp,
        )
    }
}

/**
 * Indikator langkah GPS -> Selfie -> Kirim.
 * [currentStep] 1..3 langkah aktif; langkah sebelum itu dianggap selesai.
 */
@Composable
fun StepIndicator(currentStep: Int, modifier: Modifier = Modifier) {
    val labels = listOf("GPS", "Selfie", "Kirim")
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val step = index + 1
            val done = step < currentStep
            val active = step == currentStep
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                done -> AppColors.leaf500
                                active -> AppColors.brand900
                                else -> AppColors.slate100
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            step.toString(),
                            color = if (active) Color.White else AppColors.slate400,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.W700,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.W700,
                    letterSpacing = 0.2.sp,
                    color = when {
                        active -> AppColors.brand800
                        done -> AppColors.leaf700
                        else -> AppColors.slate400
                    },
                )
            }
            if (index < labels.lastIndex) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (done) AppColors.leaf400 else AppColors.slate200,
                        ),
                )
            }
        }
    }
}

/** Kepala kartu langkah absensi: nomor/check + judul + badge status. */
@Composable
fun StepCardHeader(step: Int, title: String, done: Boolean, statusText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (done) AppColors.leaf500 else AppColors.brand900),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Text(
                    step.toString(),
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.W700,
                )
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        AppBadge(
            label = statusText,
            tone = if (done) AppBadgeTone.Green else AppBadgeTone.Brand,
        )
    }
}

fun statusLabel(status: String): String = when (status) {
    "tepat_waktu", "hadir" -> "Hadir"
    "terlambat", "telat" -> "Terlambat"
    "pulang" -> "Pulang tercatat"
    "perlu_verifikasi" -> "Perlu verifikasi guru"
    "izin" -> "Izin"
    "sakit" -> "Sakit"
    "alfa", "alpha" -> "Alfa"
    "belum_absen", "belum" -> "Belum absen"
    else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** Warna status persis `statusInfo()` referensi: (warna, latar, border). */
private data class StatusTone(val color: Color, val background: Color, val border: Color)

private fun statusTone(status: String): StatusTone = when (status) {
    "tepat_waktu", "hadir", "pulang" -> StatusTone(
        AppColors.emerald, AppColors.emerald50, AppColors.leaf200,
    )
    "terlambat", "telat", "perlu_verifikasi" -> StatusTone(
        AppColors.amber, AppColors.amber50, Color(0xFFE6D3A8),
    )
    "izin" -> StatusTone(AppColors.sky, AppColors.sky50, AppColors.brand200)
    "sakit" -> StatusTone(AppColors.violet, AppColors.violet50, Color(0xFFCFC0F5))
    "alfa", "alpha" -> StatusTone(AppColors.rose, AppColors.rose50, Color(0xFFEFC5C2))
    else -> StatusTone(AppColors.slate500, AppColors.slate100, AppColors.slate200)
}

/** Pasangan warna (latar, teks) pil status kehadiran. */
fun statusColors(status: String): Pair<Color, Color> {
    val tone = statusTone(status)
    return tone.background to tone.color
}

/** Badge status kehadiran persis `StatusBadge` referensi: titik + kapital. */
@Composable
fun AttendanceStatusPill(status: String) {
    val tone = statusTone(status)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tone.background)
            .border(1.dp, tone.border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(tone.color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            statusLabel(status).uppercase(),
            color = tone.color,
            fontSize = 9.sp,
            fontWeight = FontWeight.W800,
            letterSpacing = 0.4.sp,
        )
    }
}

fun leaveStatusLabel(status: String): String = when (status) {
    "menunggu" -> "Menunggu"
    "disetujui" -> "Disetujui"
    "ditolak" -> "Ditolak"
    else -> status.replaceFirstChar { it.uppercase() }
}

/** Badge pengajuan persis `PengajuanBadge` referensi: kapital, tanpa titik. */
@Composable
fun LeaveStatusPill(status: String) {
    val tone = when (status) {
        "disetujui" -> StatusTone(
            AppColors.emerald, AppColors.emerald50, AppColors.leaf200,
        )
        "ditolak" -> StatusTone(AppColors.rose, AppColors.rose50, Color(0xFFEFC5C2))
        else -> StatusTone(AppColors.amber, AppColors.amber50, Color(0xFFE6D3A8))
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tone.background)
            .border(1.dp, tone.border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            leaveStatusLabel(status).uppercase(),
            color = tone.color,
            fontSize = 9.sp,
            fontWeight = FontWeight.W800,
            letterSpacing = 0.4.sp,
        )
    }
}

fun roleLabel(role: String): String = when (role) {
    "guru" -> "Wali Kelas"
    "admin" -> "Admin"
    else -> "Taruna"
}

fun genderLabel(gender: String?): String = when (gender?.uppercase()) {
    "L" -> "Laki-laki"
    "P" -> "Perempuan"
    else -> "-"
}

/** Judul bagian di dalam layar (titleLarge referensi). */
@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier,
    )
}

/**
 * Judul bagian lengkap referensi (`SectionTitle` ui.dart): judul +
 * deskripsi 11.5 slate500 + aksi di kanan, margin bawah 16.
 * [description] sengaja tanpa nilai bawaan agar tidak ambigu dengan
 * varian ringkas di atas.
 */
@Composable
fun SectionTitle(
    title: String,
    description: String?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    description,
                    fontSize = 11.5.sp,
                    lineHeight = 16.7.sp,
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

/**
 * Kepala halaman referensi (`AppPageHeader`): eyebrow kapital kecil,
 * judul headlineSmall, deskripsi 13 slate500, aksi di kanan/bawah.
 */
@Composable
fun AppPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    description: String? = null,
    bottomPadding: Dp = 20.dp,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                if (eyebrow != null) {
                    Text(
                        eyebrow,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.W700,
                        letterSpacing = 0.8.sp,
                        color = AppColors.slate400,
                    )
                    Spacer(Modifier.height(5.dp))
                }
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (description != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        description,
                        fontSize = 13.sp,
                        lineHeight = 18.85.sp,
                        color = AppColors.slate500,
                    )
                }
            }
            if (action != null) {
                Spacer(Modifier.width(16.dp))
                action()
            }
        }
    }
}

/**
 * Kepala layar dalam. Merek sudah tampil di top bar shell, jadi di
 * sini cukup kepala halaman gaya referensi tanpa pengulangan logo.
 */
@Composable
fun ScreenHeader(title: String, subtitle: String) {
    AppPageHeader(
        title = title,
        description = subtitle.ifBlank { null },
        bottomPadding = 0.dp,
    )
}

enum class StatTone { Brand, Green, Amber, Rose, Violet }

/** Ubin statistik sesuai desain: putih radius 16, angka 24 w800 warna status. */
@Composable
fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    tone: StatTone = StatTone.Brand,
    hint: String? = null,
) {
    val (foreground, background) = when (tone) {
        StatTone.Green -> AppColors.emerald to AppColors.emerald50
        StatTone.Amber -> AppColors.amber to AppColors.amber50
        StatTone.Rose -> AppColors.rose to AppColors.rose50
        StatTone.Violet -> AppColors.violet to AppColors.violet50
        StatTone.Brand -> AppColors.brand600 to AppColors.brand50
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, AppColors.line, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.W600,
                color = AppColors.slate500,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 24.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.W800,
                color = foreground,
            )
            if (hint != null) {
                Spacer(Modifier.height(5.dp))
                Text(
                    hint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    color = AppColors.slate400,
                )
            }
        }
    }
}

/** Kartu angka ringkas (statistik dashboard/rekap), gaya StatTile. */
@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    container: Color = Color.White,
    valueColor: Color = AppColors.slate900,
) {
    val onDark = container == AppColors.brand900 || container == AppColors.brand950
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .then(
                if (container == Color.White) {
                    Modifier.border(1.dp, AppColors.line, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            )
            .padding(16.dp),
    ) {
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.W600,
            color = if (onDark) AppColors.onInkMuted else AppColors.slate500,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 24.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.4).sp,
            fontWeight = FontWeight.W800,
            color = valueColor,
        )
    }
}

/** Grid statistik kehadiran: ubin StatTile dua kolom. */
@Composable
fun StatisticsGrid(stats: AttendanceStatistics, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatTile(
                Icons.Filled.CheckCircle, "Hadir", stats.hadir.toString(),
                Modifier.weight(1f), tone = StatTone.Green,
            )
            StatTile(
                Icons.Filled.Schedule, "Terlambat", stats.terlambat.toString(),
                Modifier.weight(1f), tone = StatTone.Amber,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatTile(
                Icons.Filled.Description, "Izin", stats.izin.toString(),
                Modifier.weight(1f), tone = StatTone.Brand,
            )
            StatTile(
                Icons.Filled.MedicalServices, "Sakit", stats.sakit.toString(),
                Modifier.weight(1f), tone = StatTone.Violet,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatTile(
                Icons.Filled.Cancel, "Alfa", stats.alfa.toString(),
                Modifier.weight(1f), tone = StatTone.Rose,
            )
            StatTile(
                Icons.Filled.Percent, "Kehadiran", percentLabel(stats.percentage),
                Modifier.weight(1f), tone = StatTone.Brand,
            )
        }
    }
}

fun percentLabel(percentage: Double): String =
    String.format(Locale.US, "%.0f%%", percentage)

/** Baris memuat dengan indikator putar brand700. */
@Composable
fun LoadingRow(text: String = "Memuat data dari server...") {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            color = AppColors.brand700,
            trackColor = AppColors.slate100,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.slate500)
    }
}

/** Blok skeleton referensi (`AppSkeleton`): slate100 radius 12. */
@Composable
fun AppSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    width: Dp? = null,
    radius: Dp = 12.dp,
) {
    Box(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height)
            .clip(RoundedCornerShape(radius))
            .background(AppColors.slate100),
    )
}

/** Keadaan kosong referensi (`EmptyState`). */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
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
            Icon(icon, contentDescription = null, tint = AppColors.brand700, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            title,
            textAlign = TextAlign.Center,
            fontSize = 13.sp,
            fontWeight = FontWeight.W800,
            color = AppColors.slate800,
        )
        if (description != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = AppColors.slate500,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

/** Keadaan gagal memuat referensi (`ErrorState`) dengan tombol coba lagi. */
@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Gagal memuat data",
) {
    EmptyState(
        icon = Icons.Filled.CloudOff,
        title = title,
        modifier = modifier,
        description = message,
        action = {
            AppButton(text = "Coba lagi", onClick = onRetry, icon = Icons.Filled.Refresh)
        },
    )
}

/** Keadaan kosong dalam kartu, bukan layar blank. */
@Composable
fun EmptyCard(title: String, subtitle: String) {
    AppCard(padding = PaddingValues(0.dp)) {
        EmptyState(
            icon = Icons.Outlined.Inbox,
            title = title,
            description = subtitle.ifBlank { null },
        )
    }
}

/**
 * Warna field teks sesuai desain: isi putih, garis `#E3E8EF`,
 * fokus aksen `#0A62BD`, error merah, label tinta / aksen saat
 * fokus, placeholder slate400.
 */
@Composable
fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AppColors.slate900,
    unfocusedTextColor = AppColors.slate900,
    disabledTextColor = AppColors.slate400,
    errorTextColor = AppColors.slate900,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    disabledContainerColor = Color.White,
    errorContainerColor = Color.White,
    cursorColor = AppColors.brand600,
    errorCursorColor = AppColors.roseDark,
    focusedBorderColor = AppColors.brand600,
    unfocusedBorderColor = AppColors.line,
    disabledBorderColor = AppColors.line,
    errorBorderColor = AppColors.rose,
    focusedLabelColor = AppColors.brand700,
    unfocusedLabelColor = AppColors.slate500,
    disabledLabelColor = AppColors.slate400,
    errorLabelColor = AppColors.roseDark,
    focusedPlaceholderColor = AppColors.slate400,
    unfocusedPlaceholderColor = AppColors.slate400,
    focusedSupportingTextColor = AppColors.slate400,
    unfocusedSupportingTextColor = AppColors.slate400,
    errorSupportingTextColor = AppColors.roseDark,
)

/**
 * Pembungkus field sesuai desain: label 13 w600 sewarna tinta di
 * atas field, lalu hint slate400 atau error roseDark di bawahnya.
 */
@Composable
fun AppField(
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.W600,
            color = AppColors.slate900,
        )
        Spacer(Modifier.height(6.dp))
        content()
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                error,
                fontSize = 11.sp,
                fontWeight = FontWeight.W500,
                color = AppColors.roseDark,
            )
        } else if (hint != null) {
            Spacer(Modifier.height(6.dp))
            Text(hint, fontSize = 11.sp, color = AppColors.slate500)
        }
    }
}

/** Chip pilihan tunggal sesuai desain: radius 12, aktif `#E6F1FC`. */
@Composable
fun ChoiceChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) AppColors.brand50 else Color.White,
                    )
                    .then(
                        if (isSelected) Modifier else Modifier.border(
                            1.dp, AppColors.line, RoundedCornerShape(12.dp),
                        ),
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    option,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.W700,
                    color = if (isSelected) AppColors.brand700 else AppColors.slate600,
                )
            }
        }
    }
}

/** Dropdown sederhana berbasis field + menu (tanpa API eksperimental). */
@Composable
fun SimpleDropdown(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = {
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = AppColors.slate400,
                    modifier = Modifier.size(20.dp),
                )
            },
            shape = RoundedCornerShape(12.dp),
            colors = appFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        // Lapisan klik di atas field agar menu terbuka saat diketuk.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(enabled = enabled) { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** Field tanggal: ketuk untuk membuka pemilih tanggal bawaan Android. */
@Composable
fun DateField(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    Box(modifier = modifier) {
        OutlinedTextField(
            value = formatDateId(date),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = {
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = AppColors.slate400,
                    modifier = Modifier.size(20.dp),
                )
            },
            shape = RoundedCornerShape(12.dp),
            colors = appFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(enabled = enabled) {
                    showDatePicker(context, date, onDateChange)
                },
        )
    }
}

fun showDatePicker(
    context: Context,
    initial: LocalDate,
    onPick: (LocalDate) -> Unit,
) {
    DatePickerDialog(
        context,
        { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

/** Baris label-nilai untuk kartu info (lokasi, profil). */
@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.slate500,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.W700,
            color = AppColors.slate800,
            textAlign = TextAlign.End,
        )
    }
}

/** Kotak label-nilai referensi (`FieldValue`): slate50 radius 14. */
@Composable
fun FieldValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.slate50)
            .padding(12.dp),
    ) {
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.W700,
            letterSpacing = 0.4.sp,
            color = AppColors.slate400,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.W700,
            color = AppColors.slate800,
        )
    }
}

/**
 * Cincin progres referensi (`ProgressRing`) untuk di atas kartu gelap:
 * trek putih 15%, busur gradasi leaf400 → brand300, label putih.
 * [value] dalam persen 0..100.
 */
@Composable
fun ProgressRing(
    value: Double,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    stroke: Dp = 10.dp,
    label: String? = null,
    sublabel: String? = null,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val strokePx = stroke.toPx()
            val inset = strokePx / 2
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            withTransform({ rotate(-90f) }) {
                drawArc(
                    color = Color.White.copy(alpha = 0.15f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(AppColors.leaf400, AppColors.brand300),
                    ),
                    startAngle = 0f,
                    sweepAngle = (value.coerceIn(0.0, 100.0) / 100.0 * 360.0).toFloat(),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label ?: "${value.roundToInt()}%",
                color = Color.White,
                fontSize = (size.value * 0.18f).sp,
                fontWeight = FontWeight.W800,
                lineHeight = (size.value * 0.18f).sp,
            )
            if (sublabel != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    sublabel.uppercase(),
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.W700,
                    letterSpacing = 0.8.sp,
                )
            }
        }
    }
}

/** Bilah progres tipis referensi (`LineBar`), [value] 0..1. */
@Composable
fun LineBar(
    value: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(AppColors.slate100),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(value.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(height))
                .background(color),
        )
    }
}

data class DonutSlice(val label: String, val value: Double, val color: Color)

/** Grafik donat referensi (`DonutChart`) dengan teks tengah. */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    size: Dp = 190.dp,
    centerTop: String = "",
    centerBottom: String = "HARI",
) {
    val total = slices.sumOf { it.value }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val inner = this.size.minDimension * 0.29f
            val outer = this.size.minDimension * 0.41f
            val radius = (inner + outer) / 2
            val strokeWidth = outer - inner
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2, radius * 2)
            if (total <= 0.0) {
                drawArc(
                    color = AppColors.slate100,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth),
                )
            } else {
                var start = -90f
                val gap = 2.6f
                slices.forEach { slice ->
                    val sweep = (slice.value / total * 360.0).toFloat()
                    drawArc(
                        color = slice.color,
                        startAngle = start + gap / 2,
                        sweepAngle = max(0f, sweep - gap),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth),
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerTop,
                fontSize = 24.sp,
                fontWeight = FontWeight.W800,
                lineHeight = 24.sp,
                color = AppColors.slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                centerBottom,
                fontSize = 9.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.8.sp,
                color = AppColors.slate400,
            )
        }
    }
}

data class BarSeries(val label: String, val color: Color, val values: List<Double>)

/** Grafik batang berkelompok referensi (`GroupedBarChart`) + legenda. */
@Composable
fun GroupedBarChart(
    labels: List<String>,
    series: List<BarSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            if (labels.isEmpty() || series.isEmpty()) return@Canvas
            val left = 30.dp.toPx()
            val bottom = 24.dp.toPx()
            val top = 8.dp.toPx()
            val chartWidth = size.width - left
            val chartHeight = size.height - bottom - top
            if (chartWidth <= 0 || chartHeight <= 0) return@Canvas

            val maxValue = series.flatMap { it.values }.maxOrNull() ?: 0.0
            val batas = max(1.0, kotlin.math.ceil(maxValue / 4.0) * 4.0)
            val tickCount = 4
            val labelPaint = Paint().apply {
                color = AppColors.slate400.toArgb()
                textSize = 9.sp.toPx()
                isAntiAlias = true
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.NORMAL,
                )
            }
            for (i in 0..tickCount) {
                val value = batas * i / tickCount
                val y = top + chartHeight - chartHeight * i / tickCount
                drawLine(
                    color = Color(0xFFEEF2F7),
                    start = Offset(left, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
                labelPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    value.roundToInt().toString(),
                    left - 7.dp.toPx(),
                    y + labelPaint.textSize / 3,
                    labelPaint,
                )
            }

            val groupWidth = chartWidth / labels.size
            val barGap = 3.dp.toPx()
            val barWidth = minOf(
                12.dp.toPx(),
                (groupWidth * 0.62f - barGap * (series.size - 1)) / series.size,
            )
            labels.forEachIndexed { i, label ->
                val groupCenter = left + groupWidth * i + groupWidth / 2
                val totalWidth = barWidth * series.size + barGap * (series.size - 1)
                val startX = groupCenter - totalWidth / 2
                series.forEachIndexed { s, item ->
                    val value = item.values.getOrElse(i) { 0.0 }
                    val barHeight = (chartHeight * value / batas).toFloat()
                    val x = startX + s * (barWidth + barGap)
                    val drawnHeight = max(barHeight, if (value > 0) 2.dp.toPx() else 0f)
                    if (drawnHeight > 0f) {
                        drawRoundRect(
                            color = item.color,
                            topLeft = Offset(x, top + chartHeight - drawnHeight),
                            size = Size(barWidth, drawnHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                4.dp.toPx(), 4.dp.toPx(),
                            ),
                        )
                    }
                }
                labelPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    groupCenter,
                    size.height - bottom + 16.dp.toPx(),
                    labelPaint,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            series.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(item.color),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        item.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.W500,
                        color = AppColors.slate500,
                    )
                }
            }
        }
    }
}

// ---------- Format tanggal & rentang (Asia/Jakarta, Bahasa Indonesia) ----------

val jakartaZone: ZoneId = ZoneId.of("Asia/Jakarta")
private val indonesiaLocale: Locale = Locale.forLanguageTag("id-ID")

fun todayJakarta(): LocalDate = LocalDate.now(jakartaZone)

fun isoDate(date: LocalDate): String = date.format(DateTimeFormatter.ISO_LOCAL_DATE)

fun parseIsoDate(value: String): LocalDate? = try {
    LocalDate.parse(value.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
} catch (e: Exception) {
    null
}

/** "2026-12-25" -> "25 Des 2026". */
fun formatDateId(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMM yyyy", indonesiaLocale))

fun formatDateId(iso: String): String =
    parseIsoDate(iso)?.let { formatDateId(it) } ?: iso.ifBlank { "-" }

/** "2026-12-25" -> "Jumat, 25 Desember 2026". */
fun formatDateLongId(iso: String): String {
    val date = parseIsoDate(iso) ?: return iso.ifBlank { "-" }
    return date.format(
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", indonesiaLocale),
    )
}

/** Rentang bulan berjalan: tanggal 1 s.d. hari ini. */
fun currentMonthRange(): Pair<LocalDate, LocalDate> {
    val today = todayJakarta()
    return today.withDayOfMonth(1) to today
}

/** Rentang N hari terakhir termasuk hari ini. */
fun lastDaysRange(days: Int): Pair<LocalDate, LocalDate> {
    val today = todayJakarta()
    return today.minusDays((days - 1).toLong()) to today
}

/** Jam "06:10" dari server ditampilkan "06.10". */
fun timeLabel(value: String): String = value.replace(':', '.')

/** Waktu server ISO UTC ditampilkan sebagai jam Asia/Jakarta. */
fun recordedTimeLabel(isoUtc: String): String = try {
    Instant.parse(isoUtc)
        .atZone(ZoneId.of("Asia/Jakarta"))
        .format(DateTimeFormatter.ofPattern("HH.mm"))
} catch (e: Exception) {
    "-"
}
