package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

/**
 * Profil sesuai mockup `Profil`: kepala halaman, baris avatar lingkaran
 * 72dp latar brand50 + nama tebal 18sp, tumpukan kartu info putih
 * radius 16 bergaris (NIT, kelas, peran, status, jenis kelamin, lokasi
 * sekolah), tombol "Ganti password" gelap tinta, tombol "Keluar" merah,
 * kartu ubah password, dan kartu tentang aplikasi (termasuk pengaturan
 * server kita).
 */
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
    // Form ganti password disembunyikan dulu; tombol gelap di bawah
    // kartu info membukanya supaya tampilan mengikuti mockup.
    var showPasswordForm by remember { mutableStateOf(false) }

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
            .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 28.dp),
    ) {
        // --- Kepala halaman ---
        ScreenHeader(
            title = "Profil",
            subtitle = "Informasi akun dan pengaturan keamanan.",
        )
        Spacer(Modifier.height(20.dp))

        // --- Avatar 72dp + nama ---
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(AppColors.brand50),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Person,
                    contentDescription = null,
                    tint = AppColors.brand600,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                user.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 18.sp,
                fontWeight = FontWeight.W700,
                color = AppColors.ink,
            )
        }
        Spacer(Modifier.height(16.dp))

        // --- Kartu info akun (satu baris satu kartu, radius 16) ---
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfInfoRow(Icons.Outlined.Badge, "NIT: ${user.nit}")
            ProfInfoRow(
                Icons.Outlined.School,
                "Kelas: ${user.className ?: "-"}",
            )
            ProfInfoRow(Icons.Outlined.Shield, "Peran: ${roleLabel(user.role)}")
            ProfInfoRow(
                Icons.Outlined.CheckCircle,
                "Status: " + (if (user.isActive) "Aktif" else "Nonaktif"),
            )
            if (user.gender != null) {
                ProfInfoRow(
                    Icons.Outlined.Person,
                    "Jenis kelamin: ${genderLabel(user.gender)}",
                )
            }
            ProfInfoRow(Icons.Outlined.LocationOn, "SMKN 2 Subang")
        }
        Spacer(Modifier.height(16.dp))

        if (!successMessage.isNullOrBlank()) {
            MessageCard(successMessage, MessageKind.Success)
            Spacer(Modifier.height(16.dp))
        }

        // --- Ganti password: tombol gelap, formulir muncul saat diketuk ---
        if (showPasswordForm) {
            AppCard {
                Column {
                    SectionTitle(
                        title = "Ganti Password",
                        description = "Gunakan password yang kuat dan " +
                            "mudah kamu ingat.",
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
                        color = AppColors.slate500,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppDarkButton(
                            text = if (savingPassword) {
                                "Menyimpan..."
                            } else {
                                "Simpan password"
                            },
                            icon = Icons.Rounded.Key,
                            loading = savingPassword,
                            enabled = !savingPassword &&
                                currentPassword.isNotEmpty() &&
                                newPassword.isNotEmpty(),
                            onClick = { ubahPassword() },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = "Batal",
                            enabled = !savingPassword,
                            onClick = { showPasswordForm = false },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            AppDarkButton(
                text = "Ganti password",
                icon = Icons.Rounded.Key,
                enabled = !savingPassword,
                onClick = { showPasswordForm = true },
            )
        }
        Spacer(Modifier.height(12.dp))

        // --- Keluar (merah bahaya) ---
        Button(
            onClick = { showLogoutConfirm = true },
            enabled = !savingPassword,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AppColors.rose,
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
            Icon(
                Icons.Rounded.Logout,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Keluar", fontSize = 15.sp, fontWeight = FontWeight.W700)
        }
        Spacer(Modifier.height(16.dp))

        // --- Kartu tentang aplikasi ---
        AppCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                SectionTitle(title = "Tentang Aplikasi")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfAboutRow(
                        icon = Icons.Outlined.MenuBook,
                        color = AppColors.brand600,
                        label = "Sistem",
                        value = "STEMPERT · Absensi Taruna",
                    )
                    ProfAboutRow(
                        icon = Icons.Outlined.CheckCircle,
                        color = AppColors.emerald,
                        label = "Versi",
                        value = "1.0.0",
                    )
                    ProfAboutRow(
                        icon = Icons.Outlined.Dns,
                        color = AppColors.brand600,
                        label = "Pengaturan Server",
                        value = baseUrl,
                        onClick = onOpenServerSettings,
                    )
                    ProfAboutRow(
                        icon = Icons.Outlined.MailOutline,
                        color = AppColors.violet,
                        label = "Dukungan",
                        value = "Operator sekolah",
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "SMKN 2 Subang · Sistem Absensi Digital Taruna. Jaga " +
                        "kerahasiaan password dan segera hubungi operator jika " +
                        "akun bermasalah.",
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    color = AppColors.slate500,
                )
            }
        }

        if (onBack != null) {
            Spacer(Modifier.height(16.dp))
            SecondaryButton(text = "Kembali", onClick = onBack)
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    "Keluar dari akun?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.W700,
                    color = AppColors.ink,
                )
            },
            text = {
                Text(
                    "Sesi di HP ini dihapus. Kamu harus login lagi dengan " +
                        "NIT dan password untuk absen.",
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = AppColors.slate500,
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
                        color = AppColors.rose,
                        fontWeight = FontWeight.W700,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Batal", color = AppColors.slate600)
                }
            },
        )
    }
}

/** Tombol besar gelap tinta (radius 14, tinggi 52) sesuai mockup. */
@Composable
private fun AppDarkButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.ink,
            contentColor = Color.White,
            disabledContainerColor = AppColors.slate200,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(17.dp),
            )
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.W700)
    }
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
            .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 28.dp),
    ) {
        ScreenHeader(
            title = "Lainnya",
            subtitle = "${session.user.name} · ${roleLabel(session.user.role)}" +
                (session.user.className?.let { " · kelas $it" } ?: ""),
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

/** Kartu menu satu baris: putih radius 16, kotak ikon brand50 + chevron. */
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
    AppCard(onClick = onClick, padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.brand50),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    vector,
                    contentDescription = null,
                    tint = AppColors.brand700,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W700,
                    color = AppColors.ink,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = AppColors.slate500,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = AppColors.slate400,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Baris info profil mockup: kartu putih radius 16, ikon + teks 14 tinta. */
@Composable
private fun ProfInfoRow(icon: ImageVector, text: String) {
    AppCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = AppColors.ink,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 14.sp,
                color = AppColors.ink,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Baris tentang aplikasi: kotak ikon slate50 radius 12 + chevron bila bisa diketuk. */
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
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                },
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.slate50),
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
                fontSize = 10.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.4.sp,
                color = AppColors.slate400,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                fontWeight = FontWeight.W600,
                color = AppColors.ink,
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = AppColors.slate400,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Field password: label 13 w600 tinta + mata tampil/sembunyi, radius 14. */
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
        label,
        fontSize = 13.sp,
        fontWeight = FontWeight.W600,
        color = AppColors.ink,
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
                    tint = AppColors.slate400,
                    modifier = Modifier.size(19.dp),
                )
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = appFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}
