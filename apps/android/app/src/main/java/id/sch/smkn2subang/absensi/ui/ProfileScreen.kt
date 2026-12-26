package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.R
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

// Palet persis core/theme.dart referensi Flutter.
private val ProfBrand50 = Color(0xFFEEF7FF)
private val ProfBrand600 = Color(0xFF1473E6)
private val ProfBrand700 = Color(0xFF0E5BBD)
private val ProfBrand800 = Color(0xFF0E4C96)
private val ProfBrand900 = Color(0xFF0B2E59)
private val ProfBrand950 = Color(0xFF071F3D)
private val ProfLeaf400 = Color(0xFF4CBD78)
private val ProfSlate50 = Color(0xFFF8FAFC)
private val ProfSlate100 = Color(0xFFF1F5F9)
private val ProfSlate200 = Color(0xFFE2E8F0)
private val ProfSlate300 = Color(0xFFCBD5E1)
private val ProfSlate400 = Color(0xFF94A3B8)
private val ProfSlate500 = Color(0xFF64748B)
private val ProfSlate600 = Color(0xFF475569)
private val ProfSlate800 = Color(0xFF1E293B)
private val ProfSlate900 = Color(0xFF0F172A)
private val ProfEmerald = Color(0xFF10B981)
private val ProfEmeraldDark = Color(0xFF047857)
private val ProfEmerald50 = Color(0xFFECFDF5)
private val ProfSkyDark = Color(0xFF0369A1)
private val ProfSky50 = Color(0xFFF0F9FF)
private val ProfViolet = Color(0xFF8B5CF6)
private val ProfRoseDark = Color(0xFFBE123C)

/**
 * Profil meniru profil_screen.dart: kepala halaman, kartu identitas
 * berbanner gradien + avatar inisial tumpang tindih, tile info akun,
 * kartu ubah password, dan kartu tentang aplikasi (termasuk pengaturan
 * server kita). Logo STEMPERT tampil di banner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onLogout: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var savingPassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    fun ubahPassword() {
        passwordError = when {
            newPassword.length < 8 -> "Password baru minimal 8 karakter."
            newPassword != confirmPassword ->
                "Password baru dan ulangannya tidak sama."
            newPassword == currentPassword ->
                "Password baru harus berbeda dari yang lama."
            else -> null
        }
        if (passwordError != null) return
        savingPassword = true
        successMessage = null
        scope.launch {
            try {
                val message = ApiClient(baseUrl).changePassword(
                    token = session.token,
                    current = currentPassword,
                    next = newPassword,
                )
                currentPassword = ""
                newPassword = ""
                confirmPassword = ""
                successMessage = message
            } catch (e: ApiException) {
                if (e.httpStatus == 401) {
                    onUnauthorized()
                } else {
                    passwordError = e.message
                }
            } catch (e: Exception) {
                passwordError =
                    "Password gagal diganti. Periksa internet lalu coba lagi."
            } finally {
                savingPassword = false
            }
        }
    }

    val user = session.user

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            "Profil Saya",
            fontSize = 25.sp,
            lineHeight = 29.sp,
            letterSpacing = (-0.7).sp,
            fontWeight = FontWeight.ExtraBold,
            color = ProfSlate900,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Informasi akun dan pengaturan keamanan.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = ProfSlate500,
        )
        Spacer(Modifier.height(20.dp))

        // --- Kartu identitas berbanner ---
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
                .border(
                    1.dp,
                    ProfSlate200.copy(alpha = 0.8f),
                    RoundedCornerShape(18.dp),
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(ProfBrand950, ProfBrand800, ProfBrand600),
                        ),
                    ),
            ) {
                Box(
                    Modifier
                        .size(170.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 28.dp, y = (-44).dp)
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.12f),
                            CircleShape,
                        ),
                )
                Box(
                    Modifier
                        .size(110.dp)
                        .align(Alignment.BottomStart)
                        .offset(x = 90.dp, y = 30.dp)
                        .clip(CircleShape)
                        .background(ProfLeaf400.copy(alpha = 0.18f)),
                )
                // Logo STEMPERT di banner.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_emblem),
                        contentDescription = "Logo STEMPERT",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // Avatar inisial tumpang tindih tepi bawah banner.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 20.dp, y = 46.dp)
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(ProfBrand700, ProfBrand950),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            profInitials(user.name),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            color = Color.White,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(
                    start = 20.dp,
                    top = 64.dp,
                    end = 20.dp,
                    bottom = 20.dp,
                ),
            ) {
                Text(
                    user.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 19.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ProfSlate900,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    "NIT ${user.nit}",
                    fontSize = 11.sp,
                    color = ProfSlate500,
                )
                Spacer(Modifier.height(7.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfBadge(roleLabel(user.role), ProfSkyDark, ProfSky50)
                    user.className?.let { kelas ->
                        ProfBadge(kelas, ProfEmeraldDark, ProfEmerald50)
                    }
                    ProfBadge(
                        if (user.isActive) "Aktif" else "Nonaktif",
                        if (user.isActive) ProfEmeraldDark else ProfRoseDark,
                        if (user.isActive) ProfEmerald50 else Color(0xFFFFF1F2),
                    )
                }
                Spacer(Modifier.height(18.dp))
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    enabled = !savingPassword,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) {
                    Icon(
                        Icons.Rounded.Logout,
                        contentDescription = null,
                        tint = ProfRoseDark,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Keluar akun",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ProfRoseDark,
                    )
                }
            }

            Column(
                modifier = Modifier.padding(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = 20.dp,
                ),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfInfoTile(
                        icon = Icons.Outlined.Person,
                        label = "Nama",
                        value = user.name,
                        modifier = Modifier.weight(1f),
                    )
                    ProfInfoTile(
                        icon = Icons.Outlined.Badge,
                        label = "NIT",
                        value = user.nit,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfInfoTile(
                        icon = Icons.Outlined.School,
                        label = "Kelas",
                        value = user.className ?: "-",
                        modifier = Modifier.weight(1f),
                    )
                    ProfInfoTile(
                        icon = Icons.Outlined.Shield,
                        label = "Peran",
                        value = roleLabel(user.role),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (user.gender != null) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ProfInfoTile(
                            icon = Icons.Outlined.Person,
                            label = "Jenis kelamin",
                            value = genderLabel(user.gender),
                            modifier = Modifier.weight(1f),
                        )
                        ProfInfoTile(
                            icon = Icons.Outlined.CheckCircle,
                            label = "Status akun",
                            value = if (user.isActive) "Aktif" else "Nonaktif",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        if (!successMessage.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            MessageCard(successMessage, MessageKind.Success)
        }
        Spacer(Modifier.height(20.dp))

        // --- Kartu ubah password ---
        ProfCard {
            ProfSectionTitle(
                title = "Ubah Password",
                description = "Gunakan password yang kuat dan mudah kamu ingat.",
            )
            ProfPasswordField(
                label = "Password saat ini",
                value = currentPassword,
                onValueChange = { currentPassword = it },
                placeholder = "Masukkan password lama",
                enabled = !savingPassword,
                visible = passwordVisible,
                onToggleVisible = { passwordVisible = !passwordVisible },
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(14.dp))
            ProfPasswordField(
                label = "Password baru",
                value = newPassword,
                onValueChange = { newPassword = it },
                placeholder = "Password baru",
                enabled = !savingPassword,
                visible = passwordVisible,
                onToggleVisible = { passwordVisible = !passwordVisible },
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Minimal 8 karakter.",
                fontSize = 11.sp,
                color = ProfSlate400,
            )
            Spacer(Modifier.height(14.dp))
            ProfPasswordField(
                label = "Konfirmasi password",
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                placeholder = "Ulangi password baru",
                enabled = !savingPassword,
                visible = passwordVisible,
                onToggleVisible = { passwordVisible = !passwordVisible },
                imeAction = ImeAction.Done,
                onDone = {
                    if (!savingPassword && currentPassword.isNotEmpty() &&
                        newPassword.isNotEmpty()
                    ) {
                        ubahPassword()
                    }
                },
            )
            if (!passwordError.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                ErrorText(passwordError)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { ubahPassword() },
                enabled = !savingPassword && currentPassword.isNotEmpty() &&
                    newPassword.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProfBrand900,
                    contentColor = Color.White,
                    disabledContainerColor = ProfSlate200,
                    disabledContentColor = ProfSlate400,
                ),
                modifier = Modifier.height(42.dp),
            ) {
                if (savingPassword) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Key,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(7.dp))
                Text(
                    if (savingPassword) "Menyimpan..." else "Simpan password",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        // --- Kartu tentang aplikasi ---
        ProfCard {
            ProfSectionTitle(title = "Tentang Aplikasi")
            ProfAboutRow(
                icon = Icons.Outlined.MenuBook,
                color = ProfBrand700,
                label = "Sistem",
                value = "STEMPERT · Absensi Taruna",
            )
            Spacer(Modifier.height(10.dp))
            ProfAboutRow(
                icon = Icons.Outlined.CheckCircle,
                color = ProfEmerald,
                label = "Versi",
                value = "1.0.0",
            )
            Spacer(Modifier.height(10.dp))
            ProfAboutRow(
                icon = Icons.Outlined.Dns,
                color = ProfBrand700,
                label = "Pengaturan Server",
                value = baseUrl,
                onClick = onOpenServerSettings,
            )
            Spacer(Modifier.height(10.dp))
            ProfAboutRow(
                icon = Icons.Outlined.MailOutline,
                color = ProfViolet,
                label = "Dukungan",
                value = "Operator sekolah",
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "SMKN 2 Subang · Sistem Absensi Digital Taruna. Jaga " +
                    "kerahasiaan password dan segera hubungi operator jika " +
                    "akun bermasalah.",
                fontSize = 11.sp,
                lineHeight = 18.sp,
                color = ProfSlate400,
            )
        }

        if (onBack != null) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
            ) {
                Text(
                    "Kembali",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ProfSlate600,
                )
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    "Keluar dari akun?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ProfSlate900,
                )
            },
            text = {
                Text(
                    "Sesi di HP ini dihapus. Kamu harus login lagi dengan " +
                        "NIT dan password untuk absen.",
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = ProfSlate500,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                ) {
                    Text(
                        "Keluar",
                        color = ProfRoseDark,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Batal", color = ProfSlate600)
                }
            },
        )
    }
}

private fun profInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "?"
    return parts.take(2).joinToString("") { it.first().uppercase() }
}

/** Menu "Lainnya" guru/admin: taruna, akun (admin), lokasi (admin), profil. */
@Composable
fun MoreScreen(
    session: Session,
    onOpenUsers: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            "Lainnya",
            fontSize = 25.sp,
            lineHeight = 29.sp,
            letterSpacing = (-0.7).sp,
            fontWeight = FontWeight.ExtraBold,
            color = ProfSlate900,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "${session.user.name} · ${roleLabel(session.user.role)}" +
                (session.user.className?.let { " · kelas $it" } ?: ""),
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = ProfSlate500,
        )
        Spacer(Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MenuItemCard(
                icon = "🎓",
                title = "Kelola Taruna",
                subtitle = if (session.user.isAdmin) {
                    "Data taruna semua kelas, tambah/ubah/reset password."
                } else {
                    "Data taruna kelasmu, tambah/ubah/reset password."
                },
                onClick = onOpenUsers,
            )
            if (session.user.isAdmin) {
                MenuItemCard(
                    icon = "👥",
                    title = "Kelola Akun",
                    subtitle = "Akun wali kelas dan admin.",
                    onClick = onOpenAccounts,
                )
                MenuItemCard(
                    icon = "📍",
                    title = "Pengaturan Lokasi",
                    subtitle = "Titik absen sekolah, radius, dan jam aturan.",
                    onClick = onOpenLocationSettings,
                )
            }
            MenuItemCard(
                icon = "👤",
                title = "Profil",
                subtitle = "Data akun, ganti password, pengaturan server, keluar.",
                onClick = onOpenProfile,
            )
        }
    }
}

/** Kartu menu satu baris gaya baris tentang referensi. */
@Composable
fun MenuItemCard(
    icon: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val vector = when (icon) {
        "🎓" -> Icons.Outlined.School
        "👥" -> Icons.Outlined.Groups
        "📍" -> Icons.Outlined.LocationOn
        "👤" -> Icons.Outlined.Person
        "🔑" -> Icons.Rounded.Key
        "🖥️" -> Icons.Outlined.Dns
        else -> Icons.Outlined.MenuBook
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x0F0B2E59),
                spotColor = Color(0x0F0B2E59),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, ProfSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ProfBrand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                vector,
                contentDescription = null,
                tint = ProfBrand700,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ProfSlate800,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = ProfSlate500,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Rounded.ArrowForward,
            contentDescription = null,
            tint = ProfSlate300,
            modifier = Modifier.size(17.dp),
        )
    }
}

/** AppCard referensi: putih radius 18 border slate200 tipis, padding 20. */
@Composable
private fun ProfCard(content: @Composable () -> Unit) {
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
            .border(1.dp, ProfSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(20.dp),
    ) {
        content()
    }
}

@Composable
private fun ProfSectionTitle(title: String, description: String? = null) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            title,
            fontSize = 16.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = FontWeight.ExtraBold,
            color = ProfSlate900,
        )
        if (description != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = ProfSlate500,
            )
        }
    }
}

/** AppBadge ui.dart: pil 10sp bold. */
@Composable
private fun ProfBadge(label: String, foreground: Color, background: Color) {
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

/** Tile info profil referensi: border slate100 radius 16. */
@Composable
private fun ProfInfoTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ProfSlate100, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                contentDescription = null,
                tint = ProfSlate400,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label.uppercase(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = ProfSlate400,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ProfSlate800,
        )
    }
}

/** Baris tentang referensi: kotak slate50 + ikon putih. */
@Composable
private fun ProfAboutRow(
    icon: ImageVector,
    color: Color,
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ProfSlate50)
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                },
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .shadow(
                    elevation = 2.dp,
                    shape = RoundedCornerShape(12.dp),
                    ambientColor = Color(0x140B2E59),
                    spotColor = Color(0x140B2E59),
                )
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                color = ProfSlate400,
            )
            Text(
                value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ProfSlate800,
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = ProfSlate300,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/** Field password label kapital + mata tampil/sembunyi. */
@Composable
private fun ProfPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    imeAction: ImeAction,
    onDone: (() -> Unit)? = null,
) {
    Text(
        label.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = ProfSlate500,
    )
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = 13.sp) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    if (visible) {
                        Icons.Outlined.VisibilityOff
                    } else {
                        Icons.Outlined.Visibility
                    },
                    contentDescription = "Tampilkan password",
                    tint = ProfSlate400,
                    modifier = Modifier.size(19.dp),
                )
            }
        },
        shape = RoundedCornerShape(12.dp),
        colors = appFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}
