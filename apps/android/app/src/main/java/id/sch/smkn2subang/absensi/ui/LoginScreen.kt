package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.R

/**
 * Layar masuk sesuai mockup `Main.dc.html`: latar `#F5F7FA`, logo full
 * besar di atas + caption "SMKN 2 Subang", form lepas tanpa kartu putih,
 * input radius 14 tinggi 52, tombol "Masuk" biru tinggi 52, dan catatan
 * lupa password rata tengah. State, validasi, dan callback tetap lama.
 */
@Composable
fun LoginScreen(
    baseUrl: String,
    loading: Boolean,
    errorMessage: String?,
    onLogin: (nit: String, password: String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var nit by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordHidden by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LoginFullLogo()
        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.brand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Fingerprint,
                contentDescription = null,
                tint = AppColors.brand700,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Masuk ke akun",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Gunakan NIT dan password yang diberikan sekolah.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AppColors.slate500,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))

        AppField(label = "NIT") {
            OutlinedTextField(
                value = nit,
                onValueChange = { nit = it.trim() },
                placeholder = { Text("Contoh: siswa001", fontSize = 13.sp) },
                singleLine = true,
                enabled = !loading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(14.dp),
                colors = appFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            )
        }
        Spacer(Modifier.height(16.dp))

        AppField(label = "Password") {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = { Text("Masukkan password", fontSize = 13.sp) },
                singleLine = true,
                enabled = !loading,
                visualTransformation = if (passwordHidden) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (!loading && nit.isNotBlank() && password.isNotEmpty()) {
                            onLogin(nit, password)
                        }
                    },
                ),
                trailingIcon = {
                    IconButton(onClick = { passwordHidden = !passwordHidden }) {
                        Icon(
                            if (passwordHidden) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (passwordHidden) {
                                "Tampilkan password"
                            } else {
                                "Sembunyikan password"
                            },
                            tint = AppColors.slate400,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = appFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            ErrorText(errorMessage)
        }
        Spacer(Modifier.height(16.dp))

        LoginPrimaryButton(
            text = "Masuk",
            loading = loading,
            enabled = !loading && nit.isNotBlank() && password.isNotEmpty(),
            onClick = { onLogin(nit, password) },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "Lupa password? Hubungi wali kelas/admin untuk reset. " +
                "Password tidak disimpan di HP ini.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AppColors.slate500,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
        Text(
            "Server: $baseUrl",
            fontSize = 11.sp,
            color = AppColors.slate400,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = onOpenSettings,
            enabled = !loading,
        ) {
            Text(
                "Pengaturan Server",
                fontSize = 13.sp,
                fontWeight = FontWeight.W700,
                color = AppColors.brand600,
            )
        }
        Text(
            "Sistem Absensi Taruna · Versi 1.0",
            fontSize = 11.sp,
            color = AppColors.slate400,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Ganti password wajib (password awal): gaya visual mengikuti layar masuk —
 * logo full, form lepas tanpa kartu, label 13 w600, input radius 14 tinggi
 * 52. Validasi dan alur submit tetap seperti semula.
 */
@Composable
fun ChangePasswordScreen(
    loading: Boolean,
    errorMessage: String?,
    onSubmit: (current: String, next: String) -> Unit,
    onLogout: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordHidden by rememberSaveable { mutableStateOf(true) }

    fun submit() {
        localError = when {
            next.length < 8 -> "Password baru minimal 8 karakter."
            next != confirm -> "Password baru dan ulangannya tidak sama."
            else -> null
        }
        if (localError == null) onSubmit(current, next)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LoginFullLogo()
        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.brand50),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Fingerprint,
                contentDescription = null,
                tint = AppColors.brand700,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Ganti Password",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Password awal wajib diganti sebelum absensi. " +
                "Password baru minimal 8 karakter.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AppColors.slate500,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))

        LoginPasswordField(
            label = "Password saat ini",
            value = current,
            onValueChange = { current = it },
            placeholder = "Masukkan password lama",
            enabled = !loading,
            hidden = passwordHidden,
            onToggleHidden = { passwordHidden = !passwordHidden },
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(16.dp))
        LoginPasswordField(
            label = "Password baru",
            value = next,
            onValueChange = { next = it },
            placeholder = "Password baru",
            enabled = !loading,
            hidden = passwordHidden,
            onToggleHidden = { passwordHidden = !passwordHidden },
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Minimal 8 karakter.",
            fontSize = 11.sp,
            color = AppColors.slate400,
        )
        Spacer(Modifier.height(16.dp))
        LoginPasswordField(
            label = "Ulangi password baru",
            value = confirm,
            onValueChange = { confirm = it },
            placeholder = "Ulangi password baru",
            enabled = !loading,
            hidden = passwordHidden,
            onToggleHidden = { passwordHidden = !passwordHidden },
            imeAction = ImeAction.Done,
            onDone = {
                if (!loading && current.isNotEmpty() && next.isNotEmpty()) submit()
            },
        )

        val shownError = localError ?: errorMessage
        if (!shownError.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            ErrorText(shownError)
        }
        Spacer(Modifier.height(16.dp))

        LoginPrimaryButton(
            text = "Simpan Password Baru",
            loading = loading,
            enabled = !loading && current.isNotEmpty() && next.isNotEmpty(),
            onClick = { submit() },
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(
            text = "Keluar",
            onClick = onLogout,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(22.dp))
        Text(
            "Sistem Absensi Taruna · Versi 1.0",
            fontSize = 11.sp,
            color = AppColors.slate400,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Logo full besar + caption "SMKN 2 Subang" rata tengah (mockup Masuk). */
@Composable
private fun LoginFullLogo() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.logo_full),
            contentDescription = "Logo STEMPERT",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "SMKN 2 Subang",
            fontSize = 14.sp,
            fontWeight = FontWeight.W600,
            color = AppColors.slate500,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Tombol utama layar masuk: biru `#0A62BD`, radius 14, tinggi 52, teks
 * 15 w700 — dengan indikator muat saat proses login/ganti password.
 */
@Composable
private fun LoginPrimaryButton(
    text: String,
    loading: Boolean,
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
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text,
                fontSize = 15.sp,
                fontWeight = FontWeight.W700,
            )
        }
    }
}

/** Field password: label 13 w600 + input radius 14 tinggi 52 + mata. */
@Composable
private fun LoginPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    imeAction: ImeAction,
    onDone: (() -> Unit)? = null,
) {
    AppField(label = label) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, fontSize = 13.sp) },
            singleLine = true,
            enabled = enabled,
            visualTransformation = if (hidden) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            trailingIcon = {
                IconButton(onClick = onToggleHidden) {
                    Icon(
                        if (hidden) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = if (hidden) {
                            "Tampilkan password"
                        } else {
                            "Sembunyikan password"
                        },
                        tint = AppColors.slate400,
                        modifier = Modifier.size(19.dp),
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = appFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        )
    }
}
