package id.sch.smkn2subang.absensi.ui

import android.app.Activity
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sch.smkn2subang.absensi.BuildConfig
import id.sch.smkn2subang.absensi.R
import id.sch.smkn2subang.absensi.data.ApiClient
import id.sch.smkn2subang.absensi.data.ApiException
import id.sch.smkn2subang.absensi.data.LocalSettings
import id.sch.smkn2subang.absensi.data.Session
import id.sch.smkn2subang.absensi.data.SessionStore
import id.sch.smkn2subang.absensi.data.TodayResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Screen { Splash, Login, ChangePassword, Main, ServerSettings }

private enum class SubScreen { None, Users, Accounts, LocationSettings, Profile }

private data class TabItem(
    val id: String,
    val label: String,
    val short: String,
    val icon: ImageVector,
    val activeIcon: ImageVector,
)

/**
 * Pengatur alur aplikasi STEMPERT:
 * splash berlogo -> login / langsung masuk bila sesi ada -> ganti
 * password awal bila wajib -> layar utama dengan navigasi bawah
 * sesuai peran (taruna vs guru/admin).
 */
@Composable
fun AbsensiApp() {
    val context = LocalContext.current
    val store = remember { SessionStore(context) }
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf(Screen.Splash) }
    var settingsReturn by remember { mutableStateOf(Screen.Login) }
    var session by remember { mutableStateOf<Session?>(null) }
    var localSettings by remember {
        mutableStateOf(LocalSettings(BuildConfig.API_BASE_URL, null, null))
    }
    var today by remember { mutableStateOf<TodayResult?>(null) }
    var attendanceType by remember { mutableStateOf("masuk") }
    var selectedTab by remember { mutableStateOf("beranda") }
    var subScreen by remember { mutableStateOf(SubScreen.None) }

    var busy by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var changePasswordError by remember { mutableStateOf<String?>(null) }

    fun logout(message: String? = null) {
        scope.launch {
            store.clearSession()
            session = null
            today = null
            homeError = null
            subScreen = SubScreen.None
            selectedTab = "beranda"
            loginError = message
            screen = Screen.Login
        }
    }

    fun sessionExpired() {
        logout("Sesi berakhir, silakan login lagi.")
    }

    fun refreshToday(activeSession: Session, settings: LocalSettings) {
        if (activeSession.user.isStaff) return
        busy = true
        scope.launch {
            try {
                today = ApiClient(settings.baseUrl).today(activeSession.token)
                homeError = null
            } catch (e: ApiException) {
                if (e.httpStatus == 401) {
                    sessionExpired()
                } else {
                    homeError = e.message
                }
            } catch (e: Exception) {
                homeError = "Status gagal dimuat. Periksa internet lalu coba lagi."
            } finally {
                busy = false
            }
        }
    }

    fun enterMain(activeSession: Session, settings: LocalSettings) {
        selectedTab = "beranda"
        subScreen = SubScreen.None
        screen = Screen.Main
        refreshToday(activeSession, settings)
    }

    // Splash singkat: muat sesi + pengaturan, segarkan profil dari /me.
    LaunchedEffect(Unit) {
        val startedAt = System.currentTimeMillis()
        localSettings = store.loadLocalSettings()
        val saved = store.loadSession()
        var active = saved
        if (saved != null) {
            try {
                val freshUser = ApiClient(localSettings.baseUrl).me(saved.token)
                // Pertahankan flag wajib ganti password bila server
                // tidak mengirimnya di /me tetapi sesi lokal mencatatnya.
                val merged = freshUser.copy(
                    mustChangePassword = freshUser.mustChangePassword ||
                        saved.user.mustChangePassword,
                )
                active = saved.copy(user = merged)
                store.saveSession(active)
            } catch (e: ApiException) {
                if (e.httpStatus == 401) {
                    store.clearSession()
                    active = null
                    loginError = "Sesi berakhir, silakan login lagi."
                }
                // Error lain (offline dll.): tetap masuk dengan profil lokal.
            } catch (e: Exception) {
                // Offline: tetap masuk dengan profil lokal.
            }
        }
        val elapsed = System.currentTimeMillis() - startedAt
        if (elapsed < 1300) delay(1300 - elapsed)

        if (active == null) {
            session = null
            screen = Screen.Login
        } else {
            session = active
            if (active.user.mustChangePassword) {
                screen = Screen.ChangePassword
            } else {
                enterMain(active, localSettings)
            }
        }
    }

    when (screen) {
        Screen.Splash -> SplashScreen()

        Screen.Login -> LoginScreen(
            baseUrl = localSettings.baseUrl,
            loading = busy,
            errorMessage = loginError,
            onLogin = { nit, password ->
                busy = true
                loginError = null
                scope.launch {
                    try {
                        val result = ApiClient(localSettings.baseUrl).login(nit, password)
                        val newSession = Session(result.token, result.user)
                        store.saveSession(newSession)
                        session = newSession
                        if (result.user.mustChangePassword) {
                            screen = Screen.ChangePassword
                        } else {
                            enterMain(newSession, localSettings)
                        }
                    } catch (e: ApiException) {
                        loginError = e.message
                    } catch (e: Exception) {
                        loginError =
                            "Login gagal. Periksa internet dan alamat server, lalu coba lagi."
                    } finally {
                        busy = false
                    }
                }
            },
            onOpenSettings = {
                settingsReturn = Screen.Login
                screen = Screen.ServerSettings
            },
        )

        Screen.ChangePassword -> ChangePasswordScreen(
            loading = busy,
            errorMessage = changePasswordError,
            onSubmit = { current, next ->
                val activeSession = session ?: return@ChangePasswordScreen
                busy = true
                changePasswordError = null
                scope.launch {
                    try {
                        ApiClient(localSettings.baseUrl)
                            .changePassword(activeSession.token, current, next)
                        store.updateMustChangePassword(false)
                        val updated = activeSession.copy(
                            user = activeSession.user.copy(mustChangePassword = false),
                        )
                        session = updated
                        enterMain(updated, localSettings)
                    } catch (e: ApiException) {
                        changePasswordError = e.message
                    } catch (e: Exception) {
                        changePasswordError =
                            "Password gagal diganti. Periksa internet lalu coba lagi."
                    } finally {
                        busy = false
                    }
                }
            },
            onLogout = { logout() },
        )

        Screen.ServerSettings -> {
            BackHandler {
                screen = settingsReturn
            }
            SettingsScreen(
                initial = localSettings,
                onSave = { updated ->
                    scope.launch {
                        store.saveLocalSettings(updated)
                        localSettings = updated
                        screen = settingsReturn
                        val activeSession = session
                        if (settingsReturn == Screen.Main && activeSession != null) {
                            refreshToday(activeSession, updated)
                        }
                    }
                },
                onBack = { screen = settingsReturn },
            )
        }

        Screen.Main -> {
            val activeSession = session
            if (activeSession == null) {
                LaunchedEffect(Unit) { screen = Screen.Login }
            } else {
                MainShell(
                    session = activeSession,
                    localSettings = localSettings,
                    today = today,
                    todayLoading = busy,
                    homeError = homeError,
                    attendanceType = attendanceType,
                    selectedTab = selectedTab,
                    subScreen = subScreen,
                    onSelectTab = { tab ->
                        selectedTab = tab
                        subScreen = SubScreen.None
                    },
                    onOpenSubScreen = { subScreen = it },
                    onCloseSubScreen = { subScreen = SubScreen.None },
                    onAttendanceTypeChange = { attendanceType = it },
                    onOpenAttendance = { type ->
                        attendanceType = type
                        selectedTab = "absen"
                        subScreen = SubScreen.None
                    },
                    onRefreshToday = { refreshToday(activeSession, localSettings) },
                    onOpenServerSettings = {
                        settingsReturn = Screen.Main
                        screen = Screen.ServerSettings
                    },
                    onLogout = { logout() },
                    onUnauthorized = { sessionExpired() },
                )
            }
        }
    }
}

/**
 * Splash persis referensi Flutter: latar brand950, logo STEMPERT
 * dalam kotak putih radius 26, teks SMKN 2 SUBANG / Absensi Taruna,
 * bilah muat leaf400 bergerak, dan "Memuat sesi...".
 */
@Composable
private fun SplashScreen() {
    // Status bar ikut gelap selama splash, lalu kembali ke tema terang.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
            ?: return@DisposableEffect onDispose { }
        val previousColor = window.statusBarColor
        window.statusBarColor = AppColors.brand950.toArgb()
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            window.decorView.systemUiVisibility and
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        onDispose {
            window.statusBarColor = previousColor
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
    }

    val transition = rememberInfiniteTransition(label = "splash")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splashProgress",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.brand950),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .shadow(12.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(Color.White)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.logo_emblem),
                contentDescription = "Logo STEMPERT",
                contentScale = ContentScale.Fit,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "SMKN 2 SUBANG",
            fontSize = 9.sp,
            fontWeight = FontWeight.W800,
            letterSpacing = 2.4.sp,
            color = AppColors.brand300,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Absensi Taruna",
            fontSize = 15.sp,
            fontWeight = FontWeight.W800,
            color = Color.White,
        )
        Spacer(Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp))
                .clipToBounds()
                .background(Color.White.copy(alpha = 0.1f)),
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(((progress * 2 - 1) * 48).dp.roundToPx(), 0) }
                    .width(48.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(AppColors.leaf400),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Memuat sesi...",
            fontSize = 10.sp,
            color = AppColors.brand200,
        )
    }
}

/**
 * Kerangka layar utama: isi tab terpilih + navigasi bawah sesuai peran.
 * Sub-layar (kelola taruna/akun, pengaturan lokasi, profil dari menu
 * Lainnya) tampil penuh menggantikan tab, tombol kembali Android
 * mengembalikan ke tab.
 */
@Composable
private fun MainShell(
    session: Session,
    localSettings: LocalSettings,
    today: TodayResult?,
    todayLoading: Boolean,
    homeError: String?,
    attendanceType: String,
    selectedTab: String,
    subScreen: SubScreen,
    onSelectTab: (String) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    onCloseSubScreen: () -> Unit,
    onAttendanceTypeChange: (String) -> Unit,
    onOpenAttendance: (String) -> Unit,
    onRefreshToday: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onLogout: () -> Unit,
    onUnauthorized: () -> Unit,
) {
    val isStaff = session.user.isStaff
    // Label + ikon mengikuti referensi Flutter (tanpa jadwal piket);
    // id rute dan layar tujuan tetap yang existing. Tab staff
    // "absensi" dan "lainnya" tidak ada di referensi, dipetakan ke
    // ikon terdekat (HowToReg / MoreHoriz) dengan label aslinya.
    val tabs = if (isStaff) {
        listOf(
            TabItem(
                "beranda", "Dashboard Wali Kelas", "Home",
                Icons.Outlined.Dashboard, Icons.Filled.Dashboard,
            ),
            TabItem(
                "absensi", "Absensi", "Absensi",
                Icons.Outlined.HowToReg, Icons.Filled.HowToReg,
            ),
            TabItem(
                "izin", "Approval Izin", "Approval",
                Icons.Outlined.FactCheck, Icons.Filled.FactCheck,
            ),
            TabItem(
                "rekap", "Rekap Kelas", "Rekap",
                Icons.Outlined.BarChart, Icons.Filled.BarChart,
            ),
            TabItem(
                "lainnya", "Lainnya", "Lainnya",
                Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz,
            ),
        )
    } else {
        listOf(
            TabItem(
                "beranda", "Dashboard", "Home",
                Icons.Outlined.SpaceDashboard, Icons.Filled.SpaceDashboard,
            ),
            TabItem(
                "absen", "Absen Masuk", "Absen",
                Icons.Outlined.FaceRetouchingNatural,
                Icons.Filled.FaceRetouchingNatural,
            ),
            TabItem(
                "riwayat", "Riwayat", "Riwayat",
                Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth,
            ),
            TabItem(
                "izin", "Pengajuan Izin", "Izin",
                Icons.Outlined.Description, Icons.Filled.Description,
            ),
            TabItem(
                "profil", "Profil", "Profil",
                Icons.Outlined.Person, Icons.Filled.Person,
            ),
        )
    }
    val activeTab = if (tabs.any { it.id == selectedTab }) selectedTab else "beranda"
    val baseUrl = localSettings.baseUrl

    BackHandler(enabled = subScreen != SubScreen.None) {
        onCloseSubScreen()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val shellScope = rememberCoroutineScope()

    Scaffold(
        containerColor = AppColors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ShellTopBar(
                userName = session.user.name,
                onProfile = {
                    if (isStaff) {
                        onOpenSubScreen(SubScreen.Profile)
                    } else {
                        onSelectTab("profil")
                    }
                },
                onNotification = {
                    // Referensi: guru dengan izin menunggu diarahkan ke
                    // Approval; selain itu pesan "tidak ada notifikasi".
                    // Shell kita tidak memuat hitungan izin, jadi guru/
                    // admin selalu diarahkan ke tab Approval Izin.
                    if (isStaff) {
                        onSelectTab("izin")
                    } else {
                        shellScope.launch {
                            snackbarHostState.showSnackbar(
                                "Tidak ada notifikasi baru saat ini.",
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (subScreen == SubScreen.None) {
                ShellBottomNav(
                    tabs = tabs,
                    activeTab = activeTab,
                    onSelectTab = onSelectTab,
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (subScreen) {
                SubScreen.Users -> UsersScreen(
                    mode = UsersMode.Taruna,
                    session = session,
                    baseUrl = baseUrl,
                    onUnauthorized = onUnauthorized,
                    onBack = onCloseSubScreen,
                )
                SubScreen.Accounts -> UsersScreen(
                    mode = UsersMode.Akun,
                    session = session,
                    baseUrl = baseUrl,
                    onUnauthorized = onUnauthorized,
                    onBack = onCloseSubScreen,
                )
                SubScreen.LocationSettings -> LocationSettingsScreen(
                    session = session,
                    baseUrl = baseUrl,
                    onUnauthorized = onUnauthorized,
                    onBack = onCloseSubScreen,
                )
                SubScreen.Profile -> ProfileScreen(
                    session = session,
                    baseUrl = baseUrl,
                    onUnauthorized = onUnauthorized,
                    onOpenServerSettings = onOpenServerSettings,
                    onLogout = onLogout,
                    onBack = onCloseSubScreen,
                )
                SubScreen.None -> {
                    if (isStaff) {
                        when (activeTab) {
                            "absensi" -> StaffAttendanceScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                            )
                            "izin" -> ApprovalScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                            )
                            "rekap" -> RecapScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                            )
                            "lainnya" -> MoreScreen(
                                session = session,
                                onOpenUsers = { onOpenSubScreen(SubScreen.Users) },
                                onOpenAccounts = {
                                    onOpenSubScreen(SubScreen.Accounts)
                                },
                                onOpenLocationSettings = {
                                    onOpenSubScreen(SubScreen.LocationSettings)
                                },
                                onOpenProfile = {
                                    onOpenSubScreen(SubScreen.Profile)
                                },
                            )
                            else -> StaffHomeScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                                onOpenAttendance = { onSelectTab("absensi") },
                                onOpenApproval = { onSelectTab("izin") },
                                onOpenRecap = { onSelectTab("rekap") },
                            )
                        }
                    } else {
                        when (activeTab) {
                            "absen" -> key(attendanceType) {
                                AttendanceScreen(
                                    type = attendanceType,
                                    session = session,
                                    schoolSettings = today?.settings,
                                    localSettings = localSettings,
                                    onSubmitted = onRefreshToday,
                                    onBack = { onSelectTab("beranda") },
                                    onSwitchType = onAttendanceTypeChange,
                                )
                            }
                            "riwayat" -> HistoryScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                            )
                            "izin" -> LeaveScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                            )
                            "profil" -> ProfileScreen(
                                session = session,
                                baseUrl = baseUrl,
                                onUnauthorized = onUnauthorized,
                                onOpenServerSettings = onOpenServerSettings,
                                onLogout = onLogout,
                            )
                            else -> HomeScreen(
                                session = session,
                                baseUrl = baseUrl,
                                today = today,
                                loading = todayLoading,
                                errorMessage = homeError,
                                onRefresh = onRefreshToday,
                                onAttendance = onOpenAttendance,
                                onOpenLeave = { onSelectTab("izin") },
                                onUnauthorized = onUnauthorized,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Top bar mobile persis `_TopBar` referensi (compact): logo + merek di
 * kiri, tombol notifikasi kotak putih radius 12, avatar inisial 34
 * yang membuka profil. Latar background 90% + garis bawah slate200.
 */
@Composable
private fun ShellTopBar(
    userName: String,
    onProfile: () -> Unit,
    onNotification: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.background.copy(alpha = 0.9f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandBar(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, AppColors.slate200, RoundedCornerShape(12.dp))
                    .clickable { onNotification() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Notifications,
                    contentDescription = "Notifikasi",
                    tint = AppColors.slate500,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onProfile() },
            ) {
                AvatarInitial(name = userName, size = 34.dp)
            }
        }
        HorizontalDivider(color = AppColors.slate200.copy(alpha = 0.6f))
    }
}

/**
 * Bottom nav persis `_BottomNav`/`_BottomItem` referensi: putih,
 * garis atas slate200 80%, tinggi 62, indikator brand50 42x29
 * radius 9, ikon 18 dan label pendek 9 w700 (nilai _BottomItem;
 * navigationBarTheme 21/10 tertimpa item ini di referensi),
 * aktif brand800, nonaktif slate400.
 */
@Composable
private fun ShellBottomNav(
    tabs: List<TabItem>,
    activeTab: String,
    onSelectTab: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White),
    ) {
        HorizontalDivider(color = AppColors.slate200.copy(alpha = 0.8f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp),
        ) {
            tabs.forEach { tab ->
                val aktif = tab.id == activeTab
                val indicatorColor by animateColorAsState(
                    targetValue = if (aktif) AppColors.brand50 else Color.Transparent,
                    animationSpec = tween(durationMillis = 180),
                    label = "navIndicator",
                )
                val contentColor = if (aktif) AppColors.brand800 else AppColors.slate400
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clickable { onSelectTab(tab.id) },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier.padding(top = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(29.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(indicatorColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (aktif) tab.activeIcon else tab.icon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            tab.short,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.W700,
                            color = contentColor,
                        )
                    }
                }
            }
        }
    }
}
