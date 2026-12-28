package id.sch.smkn2subang.absensi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.MaterialTheme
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
                if (mode == UsersMode.Taruna) "Kelola taruna" else "Kelola Akun",
                style = MaterialTheme.typography.headlineSmall,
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
                color = AppColors.slate500,
            )
        }

        Column {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text("Cari nama atau NIT", fontSize = 14.sp, color = AppColors.slate400)
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search, contentDescription = null,
                        tint = AppColors.slate400, modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = AppColors.slate400,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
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
                ChoiceChips(
                    options = listOf("Semua", "Wali Kelas", "Admin"),
                    selected = roleFilter,
                    onSelect = { roleFilter = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        AppButton(
            text = if (mode == UsersMode.Taruna) "Tambah taruna" else "Tambah Akun",
            onClick = { showAddForm = true },
            enabled = !loading,
            icon = Icons.Rounded.PersonAddAlt1,
        )

        MessageCard(successMessage, MessageKind.Success)

        when {
            loading -> {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = AppColors.brand700)
                }
            }
            errorMessage != null && users.isEmpty() -> {
                AppCard(padding = PaddingValues(0.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.CloudOff,
                        title = if (mode == UsersMode.Taruna) {
                            "Gagal memuat data taruna"
                        } else {
                            "Gagal memuat data akun"
                        },
                        description = errorMessage,
                        action = {
                            AppButton(
                                text = "Coba lagi",
                                onClick = { load() },
                                icon = Icons.Rounded.Refresh,
                            )
                        },
                    )
                }
            }
            visible.isEmpty() -> {
                if (errorMessage != null) MessageCard(errorMessage)
                AppCard(padding = PaddingValues(0.dp)) {
                    EmptyState(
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
                SectionTitle(
                    title = if (mode == UsersMode.Taruna) {
                        "Daftar Taruna"
                    } else {
                        "Daftar Akun"
                    },
                    description = if (mode == UsersMode.Taruna) {
                        "${visible.size} taruna"
                    } else {
                        "${visible.size} akun"
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    visible.forEach { user ->
                        UserCard(
                            mode = mode,
                            user = user,
                            onTap = { editing = user },
                            onResetPassword = { resetting = user },
                        )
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
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    "Reset password?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.slate900,
                )
            },
            text = {
                Text(
                    "Password ${user.name} (NIT ${user.nit}) akan diganti " +
                        "password awal baru dan wajib diganti saat login berikutnya.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = AppColors.slate600,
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
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.rose,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Reset", fontSize = 14.sp, fontWeight = FontWeight.W700)
                }
            },
            dismissButton = {
                TextButton(onClick = { resetting = null }) {
                    Text(
                        "Batal",
                        color = AppColors.slate700,
                        fontWeight = FontWeight.W700,
                    )
                }
            },
        )
    }

    initialPasswordInfo?.let { (who, password) ->
        AlertDialog(
            onDismissRequest = { initialPasswordInfo = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    "Password awal",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.slate900,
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
                        color = AppColors.slate600,
                    )
                    Box(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppColors.brand50)
                            .padding(16.dp),
                    ) {
                        Text(
                            password,
                            fontSize = 18.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.W800,
                            color = AppColors.slate900,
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
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.brand600,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Salin & Tutup", fontSize = 14.sp, fontWeight = FontWeight.W700)
                }
            },
            dismissButton = {
                TextButton(onClick = { initialPasswordInfo = null }) {
                    Text(
                        "Tutup",
                        color = AppColors.slate700,
                        fontWeight = FontWeight.W700,
                    )
                }
            },
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.W600,
        color = AppColors.slate900,
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun FieldHint(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(text, fontSize = 11.sp, color = AppColors.slate500)
}

/** Kartu daftar referensi: nama + NIT di kiri, aksi gelap di kanan. */
@Composable
private fun UserCard(
    mode: UsersMode,
    user: ManagedUser,
    onTap: () -> Unit,
    onResetPassword: () -> Unit,
) {
    val showBadge = !user.isActive ||
        (mode == UsersMode.Taruna && user.gender != null) ||
        mode == UsersMode.Akun
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, AppColors.line, RoundedCornerShape(16.dp))
            .clickable { onTap() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                user.name.ifBlank { if (mode == UsersMode.Taruna) "Taruna" else "Akun" },
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.W700,
                color = AppColors.slate900,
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
                fontSize = 13.sp,
                color = AppColors.slate500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.mustChangePassword) {
                Spacer(Modifier.height(3.dp))
                Text(
                    "Password awal belum diganti",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.W600,
                    color = AppColors.amber,
                    maxLines = 1,
                )
            }
            if (showBadge) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        !user.isActive -> AppBadge("Nonaktif", tone = AppBadgeTone.Rose)
                        mode == UsersMode.Taruna && user.gender != null -> AppBadge(
                            genderLabel(user.gender),
                            tone = if (user.gender?.uppercase() == "L") {
                                AppBadgeTone.Blue
                            } else {
                                AppBadgeTone.Violet
                            },
                        )
                        mode == UsersMode.Akun -> AppBadge(
                            roleLabel(user.role),
                            tone = if (user.role == "admin") {
                                AppBadgeTone.Rose
                            } else {
                                AppBadgeTone.Brand
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Outlined.Edit, contentDescription = "Edit",
            tint = AppColors.slate300, modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(8.dp))
        DarkActionButton(text = "Reset password", onClick = onResetPassword)
    }
}

/** Tombol aksi padat gelap `#06254A`: radius 12, tinggi 48. */
@Composable
private fun DarkActionButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.ink,
            contentColor = Color.White,
            disabledContainerColor = AppColors.slate200,
            disabledContentColor = AppColors.slate400,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = Modifier.height(48.dp),
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.W700, maxLines = 1)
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
                    .clip(RoundedCornerShape(99.dp)).background(AppColors.slate200),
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
                    color = AppColors.slate900,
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
                    color = AppColors.slate500,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Rounded.Close, contentDescription = "Tutup",
                    tint = AppColors.slate400, modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = AppColors.slate100)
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
                        color = AppColors.slate400,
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
                            color = AppColors.slate400,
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
                            Text("Pilih kelas", fontSize = 13.sp, color = AppColors.slate400)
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
                        .background(AppColors.brand50)
                        .border(1.dp, AppColors.brand700.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Icon(
                        Icons.Outlined.AdminPanelSettings, contentDescription = null,
                        tint = AppColors.brand700, modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Akun admin tidak terikat kelas dan bisa mengelola semua akun.",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.brand700,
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
                            color = AppColors.slate700,
                        )
                        Text(
                            "Nonaktif tidak bisa login/absen.",
                            fontSize = 11.sp,
                            color = AppColors.slate500,
                        )
                    }
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        enabled = !saving,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AppColors.brand700,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = AppColors.slate300,
                            uncheckedBorderColor = AppColors.slate300,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.brand50)
                    .border(1.dp, AppColors.brand700.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Icon(
                    Icons.Outlined.Lock, contentDescription = null,
                    tint = AppColors.brand700, modifier = Modifier.size(18.dp),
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
                    color = AppColors.brand700,
                    modifier = Modifier.weight(1f),
                )
            }

            if (localError != null) {
                Spacer(Modifier.height(14.dp))
                MessageCard(localError)
            }

            if (!isNew && onResetPassword != null) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onResetPassword,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.rose,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(
                        Icons.Outlined.Lock, contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Password", fontSize = 14.sp, fontWeight = FontWeight.W700)
                }
            }
        }
        HorizontalDivider(color = AppColors.line)
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !saving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = AppColors.slate900,
                ),
                border = BorderStroke(1.dp, AppColors.line),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text("Batal", fontSize = 14.sp, fontWeight = FontWeight.W700)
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
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.brand600,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f).height(48.dp),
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
                Text("Simpan", fontSize = 14.sp, fontWeight = FontWeight.W700)
            }
        }
    }
}

@Composable
private fun FieldValueBox(value: String) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.slate50)
            .border(1.dp, AppColors.slate200, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.W600,
            color = AppColors.slate800,
        )
    }
}
