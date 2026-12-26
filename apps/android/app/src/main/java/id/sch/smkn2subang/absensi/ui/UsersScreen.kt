package id.sch.smkn2subang.absensi.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.ManagedUser
import id.sch.smkn2subang.absensi.data.Session
import kotlinx.coroutines.launch

// Palet persis core/theme.dart referensi Flutter.
private val Brand50 = Color(0xFFEEF7FF)
private val Brand700 = Color(0xFF0E5BBD)
private val Brand800 = Color(0xFF0E4C96)
private val Brand900 = Color(0xFF0B2E59)
private val Brand950 = Color(0xFF071F3D)
private val Slate50 = Color(0xFFF8FAFC)
private val Slate100 = Color(0xFFF1F5F9)
private val Slate200 = Color(0xFFE2E8F0)
private val Slate300 = Color(0xFFCBD5E1)
private val Slate400 = Color(0xFF94A3B8)
private val Slate500 = Color(0xFF64748B)
private val Slate600 = Color(0xFF475569)
private val Slate700 = Color(0xFF334155)
private val Slate800 = Color(0xFF1E293B)
private val Slate900 = Color(0xFF0F172A)
private val AmberDark = Color(0xFFB45309)
private val SkyDark = Color(0xFF0369A1)
private val Sky50 = Color(0xFFF0F9FF)
private val VioletDark = Color(0xFF6D28D9)
private val Violet50 = Color(0xFFF5F3FF)
private val RoseDark = Color(0xFFBE123C)
private val Rose50 = Color(0xFFFFF1F2)

enum class UsersMode { Taruna, Akun }

/**
 * Kelola taruna (guru/admin) dan kelola akun guru/admin (khusus admin)
 * meniru taruna_screen.dart + akun_screen.dart: header + tombol tambah,
 * pencarian, filter kelas/peran, daftar kartu beravatar yang diketuk
 * untuk edit, form bottom sheet. Password awal dibuat server dan
 * ditampilkan sekali; reset password dari form edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersScreen(
    mode: UsersMode,
    session: Session,
    baseUrl: String,
    onUnauthorized: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var users by remember { mutableStateOf<List<ManagedUser>>(emptyList()) }
    var classes by remember { mutableStateOf<List<String>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("Semua kelas") }
    var roleFilter by remember { mutableStateOf("Semua") }

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    var showAddForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ManagedUser?>(null) }
    var resetting by remember { mutableStateOf<ManagedUser?>(null) }
    var initialPasswordInfo by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun load() {
        loading = true
        scope.launch {
            try {
                val api = ApiClient(baseUrl)
                if (classes.isEmpty()) {
                    classes = try {
                        api.classes(session.token)
                    } catch (e: ApiException) {
                        if (e.httpStatus == 401) throw e
                        emptyList()
                    }
                }
                val fetched = when (mode) {
                    UsersMode.Taruna -> api.listUsers(
                        token = session.token,
                        role = "taruna",
                        className = classFilter.takeIf { it != "Semua kelas" },
                        queryText = null,
                    )
                    UsersMode.Akun -> api.listUsers(
                        token = session.token,
                        role = null,
                        className = null,
                        queryText = null,
                    ).filter { it.role == "guru" || it.role == "admin" }
                }
                users = fetched.sortedWith(
                    compareBy<ManagedUser> { it.className ?: "" }
                        .thenBy { it.name },
                )
                errorMessage = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) onUnauthorized() else errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = "Daftar pengguna gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(classFilter) { load() }

    val visible = users.filter { user ->
        val matchesSearch = search.isBlank() ||
            user.name.contains(search, ignoreCase = true) ||
            user.nit.contains(search, ignoreCase = true)
        val matchesRole = mode == UsersMode.Taruna || when (roleFilter) {
            "Wali Kelas" -> user.role == "guru"
            "Admin" -> user.role == "admin"
            else -> true
        }
        matchesSearch && matchesRole
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandBar()
        Column {
            Text(
                if (mode == UsersMode.Taruna) "Kelola Taruna" else "Kelola Akun",
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                color = Slate900,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (mode == UsersMode.Taruna) {
                    "Tambah, edit, dan atur ulang password akun taruna."
                } else {
                    "Tambah, edit, dan atur ulang password akun guru dan admin."
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Slate500,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { showAddForm = true },
                enabled = !loading,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand900,
                    contentColor = Color.White,
                ),
                modifier = Modifier.height(42.dp),
            ) {
                Icon(
                    Icons.Rounded.PersonAddAlt1, contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (mode == UsersMode.Taruna) "Tambah Taruna" else "Tambah Akun",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text("Cari nama atau NIT", fontSize = 13.sp, color = Slate400)
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search, contentDescription = null,
                        tint = Slate400, modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = Slate400,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (mode == UsersMode.Taruna && classes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FieldLabel("Kelas")
                SimpleDropdown(
                    label = "Kelas",
                    value = classFilter,
                    options = listOf("Semua kelas") + classes,
                    onSelect = { classFilter = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (mode == UsersMode.Akun) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Semua", "Wali Kelas", "Admin").forEach { label ->
                        val selected = roleFilter == label
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Brand50 else Slate100)
                                .clickable { roleFilter = label }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Brand800 else Slate600,
                            )
                        }
                    }
                }
            }
        }

        MessageCard(successMessage, MessageKind.Success)

        when {
            loading -> {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Brand700)
                }
            }
            errorMessage != null && users.isEmpty() -> {
                RefCard {
                    RefEmpty(
                        icon = Icons.Rounded.CloudOff,
                        title = if (mode == UsersMode.Taruna) {
                            "Gagal memuat data taruna"
                        } else {
                            "Gagal memuat data akun"
                        },
                        description = errorMessage,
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
                            Icon(
                                Icons.Rounded.Refresh, contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Coba lagi", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            visible.isEmpty() -> {
                if (errorMessage != null) MessageCard(errorMessage)
                RefCard {
                    RefEmpty(
                        icon = if (mode == UsersMode.Taruna) {
                            Icons.Outlined.Groups2
                        } else {
                            Icons.Outlined.ManageAccounts
                        },
                        title = when {
                            mode == UsersMode.Taruna && search.isEmpty() -> "Belum ada taruna"
                            mode == UsersMode.Taruna -> "Taruna tidak ditemukan"
                            search.isEmpty() && roleFilter == "Semua" -> "Belum ada akun"
                            else -> "Akun tidak ditemukan"
                        },
                        description = when {
                            mode == UsersMode.Taruna && search.isEmpty() ->
                                "Tambahkan taruna pertama lewat tombol di atas."
                            mode == UsersMode.Taruna -> "Coba kata kunci atau kelas lain."
                            search.isEmpty() && roleFilter == "Semua" ->
                                "Tambahkan akun pertama lewat tombol di atas."
                            else -> "Coba kata kunci atau filter peran lain."
                        },
                    )
                }
            }
            else -> {
                if (errorMessage != null) MessageCard(errorMessage)
                Column {
                    Text(
                        if (mode == UsersMode.Taruna) "Daftar Taruna" else "Daftar Akun",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp,
                        color = Slate900,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (mode == UsersMode.Taruna) {
                            "${visible.size} taruna"
                        } else {
                            "${visible.size} akun"
                        },
                        fontSize = 11.5.sp,
                        color = Slate500,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visible.forEach { user ->
                        UserCard(mode, user) { editing = user }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecondaryButton(
                text = "Kembali",
                modifier = Modifier.weight(1f),
                onClick = onBack,
            )
            SecondaryButton(
                text = "Muat Ulang",
                modifier = Modifier.weight(1f),
                onClick = { load() },
            )
        }
    }

    if (showAddForm) {
        UserFormSheet(
            mode = mode,
            existing = null,
            classes = classes,
            defaultClass = session.user.className ?: "",
            saving = saving,
            onDismiss = { showAddForm = false },
            onResetPassword = null,
            onSubmit = { form ->
                saving = true
                errorMessage = null
                successMessage = null
                scope.launch {
                    try {
                        val result = ApiClient(baseUrl).createUser(
                            token = session.token,
                            nit = form.nit,
                            name = form.name,
                            role = form.role,
                            className = form.className,
                            gender = form.gender,
                        )
                        showAddForm = false
                        successMessage = result.message
                        val password = result.initialPassword
                        if (password != null) {
                            initialPasswordInfo =
                                "${form.name} (NIT ${form.nit})" to password
                        }
                        load()
                    } catch (e: ApiException) {
                        if (e.httpStatus == 401) {
                            onUnauthorized()
                        } else {
                            errorMessage = e.message
                        }
                    } catch (e: Exception) {
                        errorMessage =
                            "Pengguna gagal ditambah. Periksa internet lalu coba lagi."
                    } finally {
                        saving = false
                    }
                }
            },
        )
    }

    editing?.let { user ->
        UserFormSheet(
            mode = mode,
            existing = user,
            classes = classes,
            defaultClass = user.className ?: "",
            saving = saving,
            onDismiss = { editing = null },
            onResetPassword = {
                editing = null
                resetting = user
            },
            onSubmit = { form ->
                saving = true
                errorMessage = null
                successMessage = null
                scope.launch {
                    try {
                        successMessage = ApiClient(baseUrl).patchUser(
                            token = session.token,
                            id = user.id,
                            name = form.name,
                            className = form.className,
                            isActive = form.isActive,
                            gender = form.gender,
                        )
                        editing = null
                        load()
                    } catch (e: ApiException) {
                        if (e.httpStatus == 401) {
                            onUnauthorized()
                        } else {
                            errorMessage = e.message
                        }
                    } catch (e: Exception) {
                        errorMessage =
                            "Perubahan gagal disimpan. Periksa internet lalu coba lagi."
                    } finally {
                        saving = false
                    }
                }
            },
        )
    }

    resetting?.let { user ->
        AlertDialog(
            onDismissRequest = { resetting = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    "Reset password?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate900,
                )
            },
            text = {
                Text(
                    "Password ${user.name} (NIT ${user.nit}) akan diganti " +
                        "password awal baru dan wajib diganti saat login berikutnya.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Slate600,
                )
            },
            confirmButton = {
                Button(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        errorMessage = null
                        successMessage = null
                        scope.launch {
                            try {
                                val result = ApiClient(baseUrl)
                                    .resetUserPassword(session.token, user.id)
                                resetting = null
                                successMessage = result.message
                                val password = result.initialPassword
                                if (password != null) {
                                    initialPasswordInfo =
                                        "${user.name} (NIT ${user.nit})" to password
                                }
                                load()
                            } catch (e: ApiException) {
                                if (e.httpStatus == 401) {
                                    onUnauthorized()
                                } else {
                                    errorMessage = e.message
                                }
                            } catch (e: Exception) {
                                errorMessage =
                                    "Reset gagal. Periksa internet lalu coba lagi."
                            } finally {
                                saving = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Brand900,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(42.dp),
                ) {
                    Text("Reset", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { resetting = null }) {
                    Text("Batal", color = Slate600, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    initialPasswordInfo?.let { (who, password) ->
        AlertDialog(
            onDismissRequest = { initialPasswordInfo = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    "Password awal",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate900,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Untuk $who. Sampaikan ke pemilik akun. " +
                            "Password ini hanya ditampilkan sekali dan wajib " +
                            "diganti saat login pertama.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Slate600,
                    )
                    Box(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brand50)
                            .padding(16.dp),
                    ) {
                        Text(
                            password,
                            fontSize = 18.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Brand900,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(password))
                        initialPasswordInfo = null
                        successMessage = "Password awal tersalin."
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Brand900,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(42.dp),
                ) {
                    Text("Salin & Tutup", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { initialPasswordInfo = null }) {
                    Text("Tutup", color = Slate600, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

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
private fun FieldLabel(text: String, hint: String? = null) {
    Text(
        text.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = Slate500,
    )
    Spacer(Modifier.height(6.dp))
    if (hint != null) {
        // Hint AppField tampil di bawah field; di sini disimpan untuk pemanggil
        // yang menaruhnya setelah field lewat FieldHint.
    }
}

@Composable
private fun FieldHint(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(text, fontSize = 11.sp, color = Slate400)
}

/** Avatar ui.dart: lingkaran gradien brand700 → brand950, inisial putih. */
@Composable
private fun RefAvatar(name: String, sizeDp: Int) {
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Brand700, Brand950)))
            .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            fontSize = (sizeDp * 0.28f).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            color = Color.White,
        )
    }
}

/** AppBadge ui.dart. */
@Composable
private fun AppBadge(label: String, foreground: Color, background: Color) {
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
            maxLines = 1,
        )
    }
}

/** Kartu daftar _kartuTaruna/_kartuAkun referensi. */
@Composable
private fun UserCard(mode: UsersMode, user: ManagedUser, onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, Slate100, RoundedCornerShape(16.dp))
            .clickable { onTap() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RefAvatar(user.name, 42)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                user.name.ifBlank { if (mode == UsersMode.Taruna) "Taruna" else "Akun" },
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Slate800,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append(user.nit.ifBlank { "-" })
                    append(" · ")
                    append(user.className?.takeIf { it.isNotBlank() } ?: "Tanpa kelas")
                },
                fontSize = 11.sp,
                color = Slate500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.mustChangePassword) {
                Spacer(Modifier.height(2.dp))
                Text(
                    "Password awal belum diganti",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberDark,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            !user.isActive -> AppBadge("Nonaktif", RoseDark, Rose50)
            mode == UsersMode.Taruna && user.gender != null -> AppBadge(
                genderLabel(user.gender),
                if (user.gender?.uppercase() == "L") SkyDark else VioletDark,
                if (user.gender?.uppercase() == "L") Sky50 else Violet50,
            )
            mode == UsersMode.Akun -> AppBadge(
                roleLabel(user.role),
                if (user.role == "admin") RoseDark else Brand800,
                if (user.role == "admin") Rose50 else Brand50,
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.Outlined.Edit, contentDescription = "Edit",
            tint = Slate300, modifier = Modifier.size(17.dp),
        )
    }
}

private data class UserForm(
    val nit: String,
    val name: String,
    val role: String,
    val className: String?,
    val gender: String?,
    val isActive: Boolean,
)

/** Form _FormTaruna/_FormAkun dalam showAppSheet referensi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserFormSheet(
    mode: UsersMode,
    existing: ManagedUser?,
    classes: List<String>,
    defaultClass: String,
    saving: Boolean,
    onDismiss: () -> Unit,
    onResetPassword: (() -> Unit)?,
    onSubmit: (UserForm) -> Unit,
) {
    val isNew = existing == null
    var nit by remember { mutableStateOf(existing?.nit ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var roleLabel by remember {
        mutableStateOf(
            when (existing?.role) {
                "admin" -> "Admin"
                "guru" -> "Wali Kelas"
                else -> if (mode == UsersMode.Akun) "Wali Kelas" else "Taruna"
            },
        )
    }
    var className by remember { mutableStateOf(existing?.className ?: defaultClass) }
    var genderLabel by remember {
        mutableStateOf(
            when (existing?.gender?.uppercase()) {
                "L" -> "Laki-laki"
                "P" -> "Perempuan"
                else -> "Tidak diisi"
            },
        )
    }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }
    var localError by remember { mutableStateOf<String?>(null) }

    val showClass = mode == UsersMode.Taruna || roleLabel == "Wali Kelas"
    val classOptions = (classes + listOf(className))
        .filter { it.isNotBlank() }
        .distinct()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp).size(width = 42.dp, height = 4.dp)
                    .clip(RoundedCornerShape(99.dp)).background(Slate200),
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 20.dp, top = 16.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        isNew && mode == UsersMode.Taruna -> "Tambah Taruna"
                        isNew -> "Tambah Akun"
                        mode == UsersMode.Taruna -> "Edit Taruna"
                        else -> "Edit Akun"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate900,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        isNew && mode == UsersMode.Taruna ->
                            "Buat akun taruna baru untuk login ke aplikasi."
                        isNew -> "Buat akun guru atau admin baru."
                        mode == UsersMode.Taruna -> "Perbarui data taruna."
                        else -> "Perbarui data akun."
                    },
                    fontSize = 12.sp,
                    color = Slate500,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Rounded.Close, contentDescription = "Tutup",
                    tint = Slate400, modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = Slate100)
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
        ) {
            if (mode == UsersMode.Akun) {
                FieldLabel("Role")
                if (isNew) {
                    SimpleDropdown(
                        label = "Role",
                        value = roleLabel,
                        options = listOf("Wali Kelas", "Admin"),
                        onSelect = { roleLabel = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                    )
                    FieldHint("Role menentukan menu dan akses akun.")
                } else {
                    FieldValueBox(roleLabel(existing?.role ?: "guru"))
                    FieldHint("Role tidak bisa diubah setelah akun dibuat.")
                }
                Spacer(Modifier.height(14.dp))
            }

            FieldLabel("Nama lengkap")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = {
                    Text(
                        if (mode == UsersMode.Taruna) "Nama taruna" else "Nama akun",
                        fontSize = 13.sp,
                        color = Slate400,
                    )
                },
                singleLine = true,
                enabled = !saving,
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))

            FieldLabel("NIT")
            if (isNew) {
                OutlinedTextField(
                    value = nit,
                    onValueChange = { nit = it.trim() },
                    placeholder = {
                        Text(
                            if (mode == UsersMode.Taruna) {
                                "Contoh: siswa002"
                            } else {
                                "Contoh: guru002"
                            },
                            fontSize = 13.sp,
                            color = Slate400,
                        )
                    },
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldHint("Dipakai untuk login, harus unik.")
            } else {
                FieldValueBox(existing?.nit ?: "-")
                FieldHint("Dipakai untuk login, harus unik.")
            }

            if (showClass) {
                Spacer(Modifier.height(14.dp))
                FieldLabel("Kelas")
                if (classOptions.isNotEmpty()) {
                    SimpleDropdown(
                        label = "Kelas",
                        value = className.ifBlank { classOptions.first() },
                        options = classOptions,
                        onSelect = { className = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                    )
                } else {
                    OutlinedTextField(
                        value = className,
                        onValueChange = { className = it },
                        placeholder = {
                            Text("Pilih kelas", fontSize = 13.sp, color = Slate400)
                        },
                        singleLine = true,
                        enabled = !saving,
                        shape = RoundedCornerShape(12.dp),
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (mode == UsersMode.Akun) {
                    FieldHint("Wajib: satu akun wali kelas menempel pada satu kelas.")
                }
            }

            if (mode == UsersMode.Akun && roleLabel == "Admin") {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brand50)
                        .border(1.dp, Brand700.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Icon(
                        Icons.Outlined.AdminPanelSettings, contentDescription = null,
                        tint = Brand700, modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Akun admin tidak terikat kelas dan bisa mengelola semua akun.",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = Brand700,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            FieldLabel("Jenis kelamin")
            SimpleDropdown(
                label = "Jenis kelamin",
                value = genderLabel,
                options = listOf("Tidak diisi", "Laki-laki", "Perempuan"),
                onSelect = { genderLabel = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )

            if (!isNew) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Akun aktif",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Slate700,
                        )
                        Text(
                            "Nonaktif tidak bisa login/absen.",
                            fontSize = 11.sp,
                            color = Slate500,
                        )
                    }
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        enabled = !saving,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Brand700,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Slate300,
                            uncheckedBorderColor = Slate300,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brand50)
                    .border(1.dp, Brand700.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Icon(
                    Icons.Outlined.Lock, contentDescription = null,
                    tint = Brand700, modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    if (isNew) {
                        "Password awal dibuat server dan ditampilkan sekali " +
                            "setelah disimpan. Berikan ke pemilik akun untuk login."
                    } else {
                        "Password tidak diubah dari form ini. Gunakan Reset " +
                            "Password bila pemilik akun lupa password."
                    },
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = Brand700,
                    modifier = Modifier.weight(1f),
                )
            }

            if (localError != null) {
                Spacer(Modifier.height(14.dp))
                MessageCard(localError)
            }

            if (!isNew && onResetPassword != null) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onResetPassword,
                    enabled = !saving,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = RoseDark,
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, Color(0xFFFECDD3),
                    ),
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                ) {
                    Icon(
                        Icons.Outlined.Lock, contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Password", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        HorizontalDivider(color = Slate100)
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !saving,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Slate700,
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, Slate200),
                modifier = Modifier.weight(1f).height(42.dp),
            ) {
                Text("Batal", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                enabled = !saving,
                onClick = {
                    val effectiveClass = if (showClass) {
                        className.ifBlank { classOptions.firstOrNull() ?: "" }
                    } else {
                        ""
                    }
                    localError = when {
                        isNew && nit.isBlank() -> "NIT wajib diisi."
                        name.isBlank() -> "Nama wajib diisi."
                        showClass && effectiveClass.isBlank() -> "Kelas wajib diisi."
                        else -> null
                    }
                    if (localError == null) {
                        onSubmit(
                            UserForm(
                                nit = nit.trim(),
                                name = name.trim(),
                                role = when (roleLabel) {
                                    "Admin" -> "admin"
                                    "Wali Kelas" -> "guru"
                                    else -> "taruna"
                                },
                                className = effectiveClass.takeIf { it.isNotBlank() },
                                gender = when (genderLabel) {
                                    "Laki-laki" -> "L"
                                    "Perempuan" -> "P"
                                    else -> null
                                },
                                isActive = isActive,
                            ),
                        )
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand900,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f).height(42.dp),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Check, contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("Simpan", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FieldValueBox(value: String) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Slate50)
            .border(1.dp, Slate200, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
    }
}
