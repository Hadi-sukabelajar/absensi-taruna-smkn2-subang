package id.sch.smkn2subang.absensi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.ui.AbsensiApp
import id.sch.smkn2subang.absensi.ui.AppColors

/**
 * STEMPERT Attendance System — aplikasi absensi taruna SMKN 2 Subang:
 * login NIT, absensi masuk/pulang dengan GPS asli + selfie kamera depan
 * langsung, dikirim multipart ke API Workers yang menentukan status
 * akhir di server.
 *
 * Tema meniru persis referensi Flutter (`core/theme.dart`): palet
 * brand/leaf/slate, tipografi, dan radius komponen yang sama.
 * Palet lengkapnya ada di [AppColors] (ui/Components.kt) agar layar
 * satu paket bisa memakainya tanpa import tambahan.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AbsensiTarunaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AbsensiApp()
                }
            }
        }
    }
}

/**
 * Alias warna lama, dipertahankan agar layar yang belum beralih ke
 * [AppColors] tetap terkompilasi; nilainya sudah dipetakan ke palet
 * referensi Flutter terdekat.
 */
object BrandColors {
    val Navy = AppColors.brand900
    val NavyDark = AppColors.brand950
    val Blue = AppColors.brand600
    val BlueSoft = AppColors.brand50
    val Green = AppColors.leaf500
    val GreenSoft = AppColors.leaf50
    val Background = AppColors.background
    val Ink = AppColors.slate800
    val Muted = AppColors.slate500
    val AmberSoft = AppColors.amber50
    val AmberInk = AppColors.amberDark
}

/** Tipografi persis TextTheme referensi Flutter. */
private val AppTypography = Typography(
    // Slot di luar referensi diisi sekeluarga agar tidak jatuh ke
    // bawaan Material yang jauh lebih besar.
    displayLarge = TextStyle(
        fontSize = 32.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.8).sp, color = AppColors.slate900, lineHeight = 37.sp,
    ),
    displayMedium = TextStyle(
        fontSize = 28.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.7).sp, color = AppColors.slate900, lineHeight = 33.sp,
    ),
    displaySmall = TextStyle(
        fontSize = 25.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.7).sp, color = AppColors.slate900, lineHeight = 29.sp,
    ),
    headlineLarge = TextStyle(
        fontSize = 25.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.7).sp, color = AppColors.slate900, lineHeight = 29.sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 20.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.4).sp, color = AppColors.slate900, lineHeight = 24.sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 25.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.7).sp, color = AppColors.slate900, lineHeight = 29.sp,
    ),
    titleLarge = TextStyle(
        fontSize = 16.sp, fontWeight = FontWeight.W800,
        letterSpacing = (-0.2).sp, color = AppColors.slate900,
    ),
    titleMedium = TextStyle(
        fontSize = 14.sp, fontWeight = FontWeight.W700, color = AppColors.slate800,
    ),
    titleSmall = TextStyle(
        fontSize = 12.5.sp, fontWeight = FontWeight.W700, color = AppColors.slate800,
    ),
    bodyLarge = TextStyle(
        fontSize = 13.5.sp, lineHeight = 20.25.sp, color = AppColors.slate700,
    ),
    bodyMedium = TextStyle(
        fontSize = 12.5.sp, lineHeight = 18.75.sp, color = AppColors.slate600,
    ),
    bodySmall = TextStyle(
        fontSize = 11.sp, lineHeight = 15.95.sp, color = AppColors.slate500,
    ),
    labelLarge = TextStyle(
        fontSize = 12.5.sp, fontWeight = FontWeight.W700, color = AppColors.slate700,
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp, fontWeight = FontWeight.W700,
        letterSpacing = 0.2.sp, color = AppColors.slate500,
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp, fontWeight = FontWeight.W600,
        letterSpacing = 0.2.sp, color = AppColors.slate400,
    ),
)

@Composable
fun AbsensiTarunaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AppColors.brand900,
            onPrimary = Color.White,
            primaryContainer = AppColors.brand50,
            onPrimaryContainer = AppColors.brand900,
            secondary = AppColors.leaf500,
            onSecondary = Color.White,
            secondaryContainer = AppColors.leaf50,
            onSecondaryContainer = AppColors.leaf700,
            tertiary = AppColors.brand600,
            onTertiary = Color.White,
            tertiaryContainer = AppColors.brand50,
            onTertiaryContainer = AppColors.brand800,
            background = AppColors.background,
            onBackground = AppColors.slate800,
            surface = Color.White,
            onSurface = AppColors.slate800,
            surfaceVariant = AppColors.slate100,
            onSurfaceVariant = AppColors.slate600,
            surfaceTint = Color.Transparent,
            inverseSurface = AppColors.brand950,
            inverseOnSurface = Color.White,
            inversePrimary = AppColors.brand300,
            outline = AppColors.slate200,
            outlineVariant = AppColors.slate100,
            scrim = AppColors.brand950,
            error = AppColors.roseDark,
            onError = Color.White,
            errorContainer = AppColors.rose50,
            onErrorContainer = AppColors.roseDark,
        ),
        typography = AppTypography,
        shapes = Shapes(
            // Chip 8, tombol 10, input 12, kartu 18, dialog 20 —
            // radius persis theme.dart.
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(20.dp),
        ),
        content = content,
    )
}
