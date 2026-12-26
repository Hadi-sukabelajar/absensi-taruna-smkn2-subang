package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ArrowForward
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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

// Palet persis core/theme.dart referensi Flutter.
private val LoginBrand50 = Color(0xFFEEF7FF)
private val LoginBrand600 = Color(0xFF1473E6)
private val LoginBrand700 = Color(0xFF0E5BBD)
private val LoginBrand900 = Color(0xFF0B2E59)
private val LoginSlate200 = Color(0xFFE2E8F0)
private val LoginSlate400 = Color(0xFF94A3B8)
private val LoginSlate500 = Color(0xFF64748B)
private val LoginSlate600 = Color(0xFF475569)
private val LoginSlate900 = Color(0xFF0F172A)

/**
 * Layar masuk meniru login_screen.dart (tampilan mobile): baris logo di
 * atas, kartu form putih radius 18, lalu keterangan versi di bawah.
 * Logo yang dipakai tetap emblem STEMPERT di tempat logo referensi.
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
            .padding(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 28.dp),
    ) {
        LoginLogoRow()
        Spacer(Modifier.height(26.dp))

        LoginCard {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoginBrand50),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    tint = LoginBrand700,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Masuk ke akun",
                fontSize = 24.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.6).sp,
                fontWeight = FontWeight.ExtraBold,
                color = LoginSlate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Gunakan NIT dan password yang diberikan sekolah.",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = LoginSlate500,
            )
            Spacer(Modifier.height(22.dp))

            LoginFieldLabel("NIT")
            Spacer(Modifier.height(6.dp))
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
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))

            LoginFieldLabel("Password")
            Spacer(Modifier.height(6.dp))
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
                            tint = LoginSlate400,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                ErrorText(errorMessage)
            }
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { onLogin(nit, password) },
                enabled = !loading && nit.isNotBlank() && password.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoginBrand900,
                    contentColor = Color.White,
                    disabledContainerColor = LoginBrand900.copy(alpha = 0.45f),
                    disabledContentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        "Masuk",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Lupa password? Hubungi wali kelas/admin untuk reset. " +
                    "Password tidak disimpan di HP ini.",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = LoginSlate500,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(22.dp))
        Text(
            "Server: $baseUrl",
            fontSize = 10.sp,
            color = LoginSlate400,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = onOpenSettings,
            enabled = !loading,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                "Pengaturan Server",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = LoginBrand700,
            )
        }
        Text(
            "Sistem Absensi Taruna · Versi 1.0",
            fontSize = 10.sp,
            color = LoginSlate400,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Ganti password wajib (password awal): bahasa visual sama dengan form
 * login referensi — baris logo, kartu form, label kapital kecil.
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
            .padding(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 28.dp),
    ) {
        LoginLogoRow()
        Spacer(Modifier.height(26.dp))

        LoginCard {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoginBrand50),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    tint = LoginBrand700,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Ganti Password",
                fontSize = 24.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.6).sp,
                fontWeight = FontWeight.ExtraBold,
                color = LoginSlate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Password awal wajib diganti sebelum absensi. " +
                    "Password baru minimal 8 karakter.",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = LoginSlate500,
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
                color = LoginSlate400,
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

            Button(
                onClick = { submit() },
                enabled = !loading && current.isNotEmpty() && next.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoginBrand900,
                    contentColor = Color.White,
                    disabledContainerColor = LoginBrand900.copy(alpha = 0.45f),
                    disabledContentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        "Simpan Password Baru",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLogout,
                enabled = !loading,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Text(
                    "Keluar",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = LoginSlate600,
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Text(
            "Sistem Absensi Taruna · Versi 1.0",
            fontSize = 10.sp,
            color = LoginSlate400,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Baris logo mobile referensi: kotak putih 46 + nama sekolah. */
@Composable
private fun LoginLogoRow() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(15.dp),
                    ambientColor = Color(0x140B2E59),
                    spotColor = Color(0x140B2E59),
                )
                .clip(RoundedCornerShape(15.dp))
                .background(Color.White)
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.logo_emblem),
                contentDescription = "Logo STEMPERT",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                "SMKN 2 SUBANG",
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.8.sp,
                color = LoginBrand600,
            )
            Text(
                "Absensi Taruna",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = LoginSlate900,
            )
        }
    }
}

/** AppCard referensi: putih, radius 18, border slate200 tipis, padding 24. */
@Composable
private fun LoginCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x0F0B2E59),
                spotColor = Color(0x0F0B2E59),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, LoginSlate200.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(24.dp),
    ) {
        content()
    }
}

/** Label AppField referensi: kapital 10,5sp slate500. */
@Composable
private fun LoginFieldLabel(label: String) {
    Text(
        label.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = LoginSlate500,
    )
}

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
    LoginFieldLabel(label)
    Spacer(Modifier.height(6.dp))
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
                    tint = LoginSlate400,
                    modifier = Modifier.size(19.dp),
                )
            }
        },
        shape = RoundedCornerShape(12.dp),
        colors = appFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}
