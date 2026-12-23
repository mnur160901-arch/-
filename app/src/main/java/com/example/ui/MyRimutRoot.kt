package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppRoute
import com.example.data.model.RoleAccess
import com.example.data.model.UserRole
import com.example.ui.components.DigitalKuitansiDialog
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private data class NavMenuItem(
    val route: AppRoute,
    val icon: ImageVector,
    val section: String
)

private fun visibleMenuItems(role: UserRole): List<NavMenuItem> {
    val all = listOf(
        NavMenuItem(AppRoute.DASHBOARD, Icons.Outlined.Dashboard, "Utama"),
        NavMenuItem(AppRoute.SANTRI, Icons.Outlined.Groups, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.USTAZ, Icons.Outlined.School, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.ABSENSI, Icons.Outlined.FactCheck, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.PERIZINAN, Icons.Outlined.Badge, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.PEMBINAAN, Icons.Outlined.Gavel, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.KITAB_KUNING, Icons.Outlined.MenuBook, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.PENILAIAN, Icons.Outlined.Grading, "Pendidikan Pesantren"),
        NavMenuItem(AppRoute.KEUANGAN, Icons.Outlined.AccountBalanceWallet, "Keuangan & Dana Umat"),
        NavMenuItem(AppRoute.KIRIMAN_UANG, Icons.Outlined.Payments, "Keuangan & Dana Umat"),
        NavMenuItem(AppRoute.ZAKAT, Icons.Outlined.VolunteerActivism, "Keuangan & Dana Umat"),
        NavMenuItem(AppRoute.SHODAQOH, Icons.Outlined.CardGiftcard, "Keuangan & Dana Umat"),
        NavMenuItem(AppRoute.PEMBANGUNAN, Icons.Outlined.AccountBalance, "Keuangan & Dana Umat"),
        NavMenuItem(AppRoute.ALUMNI, Icons.Outlined.WorkspacePremium, "Jejaring & Komunitas"),
        NavMenuItem(AppRoute.JADWAL_SHOLAT, Icons.Outlined.Mosque, "Ibadah & Dakwah"),
        NavMenuItem(AppRoute.AL_QURAN, Icons.Outlined.ImportContacts, "Ibadah & Dakwah"),
        NavMenuItem(AppRoute.QUOTES, Icons.Outlined.FormatQuote, "Ibadah & Dakwah"),
        NavMenuItem(AppRoute.KAJIAN_ISLAMI, Icons.Outlined.AutoStories, "Ibadah & Dakwah"),
        NavMenuItem(AppRoute.KEGIATAN, Icons.Outlined.Event, "Sistem & Laporan"),
        NavMenuItem(AppRoute.PENGUMUMAN, Icons.Outlined.Campaign, "Sistem & Laporan"),
        NavMenuItem(AppRoute.LAPORAN, Icons.Outlined.PictureAsPdf, "Sistem & Laporan"),
        NavMenuItem(AppRoute.PENGGUNA, Icons.Outlined.ManageAccounts, "Sistem & Laporan"),
        NavMenuItem(AppRoute.PENGATURAN, Icons.Outlined.Settings, "Sistem & Laporan")
    )

    if (role == UserRole.ALUMNI) {
        val allowed = setOf(
            AppRoute.DASHBOARD, AppRoute.ALUMNI, AppRoute.KIRIMAN_UANG, AppRoute.PEMBANGUNAN,
            AppRoute.JADWAL_SHOLAT, AppRoute.AL_QURAN, AppRoute.QUOTES,
            AppRoute.KAJIAN_ISLAMI, AppRoute.KEGIATAN, AppRoute.PENGUMUMAN, AppRoute.PENGATURAN
        )
        return all.filter { it.route in allowed }
    }

    return all.filter { item ->
        when (item.route) {
            AppRoute.USTAZ -> role != UserRole.WALI_SANTRI
            AppRoute.PEMBINAAN -> RoleAccess.canViewPembinaan(role)
            AppRoute.PENILAIAN -> RoleAccess.canViewPenilaian(role)
            AppRoute.KEUANGAN -> RoleAccess.canViewKeuangan(role) || role == UserRole.WALI_SANTRI
            AppRoute.KIRIMAN_UANG -> RoleAccess.canViewKirimanUang(role)
            AppRoute.ZAKAT -> RoleAccess.canViewZakat(role)
            AppRoute.SHODAQOH -> RoleAccess.canViewZakat(role)
            AppRoute.ALUMNI -> RoleAccess.canViewAlumni(role)
            AppRoute.PENGGUNA -> RoleAccess.canManageUsers(role) || RoleAccess.canViewAuditLog(role)
            AppRoute.LAPORAN -> role != UserRole.WALI_SANTRI
            else -> true
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyRimutRoot(vm: MainViewModel, onSignOut: () -> Unit = {}) {
    val user by vm.currentUser.collectAsStateWithLifecycle()
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val config by vm.appConfig.collectAsStateWithLifecycle()
    val receiptDialog by vm.receiptDialog.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.messageEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    var currentRoute by remember(user?.id) { mutableStateOf(AppRoute.DASHBOARD) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val menuItems = remember(role) { visibleMenuItems(role) }

    BackHandler(enabled = currentRoute != AppRoute.DASHBOARD || drawerState.isOpen) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            currentRoute = AppRoute.DASHBOARD
        }
    }

    val bottomTabs = remember(role) {
        when (role) {
            UserRole.WALI_SANTRI -> listOf(
                AppRoute.DASHBOARD to Icons.Outlined.Dashboard,
                AppRoute.KIRIMAN_UANG to Icons.Outlined.Payments,
                AppRoute.KEUANGAN to Icons.Outlined.ReceiptLong,
                AppRoute.AL_QURAN to Icons.Outlined.ImportContacts,
                AppRoute.JADWAL_SHOLAT to Icons.Outlined.Mosque
            )
            UserRole.USTAZ -> listOf(
                AppRoute.DASHBOARD to Icons.Outlined.Dashboard,
                AppRoute.PENILAIAN to Icons.Outlined.Grading,
                AppRoute.ABSENSI to Icons.Outlined.FactCheck,
                AppRoute.KITAB_KUNING to Icons.Outlined.MenuBook,
                AppRoute.AL_QURAN to Icons.Outlined.ImportContacts
            )
            UserRole.ALUMNI -> listOf(
                AppRoute.DASHBOARD to Icons.Outlined.Dashboard,
                AppRoute.ALUMNI to Icons.Outlined.WorkspacePremium,
                AppRoute.KIRIMAN_UANG to Icons.Outlined.Payments,
                AppRoute.AL_QURAN to Icons.Outlined.ImportContacts,
                AppRoute.JADWAL_SHOLAT to Icons.Outlined.Mosque
            )
            else -> listOf(
                AppRoute.DASHBOARD to Icons.Outlined.Dashboard,
                AppRoute.KITAB_KUNING to Icons.Outlined.MenuBook,
                AppRoute.JADWAL_SHOLAT to Icons.Outlined.Mosque,
                AppRoute.KEUANGAN to Icons.Outlined.AccountBalanceWallet,
                AppRoute.AL_QURAN to Icons.Outlined.ImportContacts
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isExpanded,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                    // Drawer Brand Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Emerald950, Emerald800)))
                            .padding(20.dp)
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = CircleShape, color = PureWhite, modifier = Modifier.size(52.dp)) {
                                if (config.customLogoUri.isNotBlank()) {
                                    AsyncImage(config.customLogoUri, contentDescription = "Logo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                                } else {
                                    Image(
                                        painterResource(R.drawable.ic_myrimut_logo),
                                        contentDescription = "Logo MY RIMUT",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(2.dp).clip(CircleShape)
                                    )
                                }
                            }
                            Text("MY RIMUT", style = MaterialTheme.typography.titleLarge, color = PureWhite, fontWeight = FontWeight.Bold)
                            Text(user?.fullName ?: "", style = MaterialTheme.typography.bodySmall, color = Gold200)
                            Text(role.label, style = MaterialTheme.typography.labelSmall, color = Emerald100)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        val grouped = menuItems.groupBy { it.section }
                        grouped.forEach { (section, items) ->
                            Text(
                                section.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                            items.forEach { item ->
                                NavigationDrawerItem(
                                    selected = currentRoute == item.route,
                                    onClick = {
                                        currentRoute = item.route
                                        scope.launch { drawerState.close() }
                                    },
                                    icon = { Icon(item.icon, contentDescription = null) },
                                    label = { Text(item.route.label) },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState())
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Semua menu")
                        }
                        bottomTabs.forEach { (route, icon) ->
                            NavigationRailItem(
                                selected = currentRoute == route,
                                onClick = { currentRoute = route },
                                icon = { Icon(icon, contentDescription = route.label) },
                                label = { Text(route.label.split(" ").first()) }
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(currentRoute.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("MY RIMUT • Riyadlul Muttaqien", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Default.Menu, contentDescription = "Buka menu navigasi")
                                }
                            },
                            actions = {
                                IconButton(onClick = { currentRoute = AppRoute.PENGUMUMAN }) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = "Pengumuman")
                                }
                                IconButton(onClick = { currentRoute = AppRoute.PENGATURAN }) {
                                    Icon(Icons.Outlined.Settings, contentDescription = "Pengaturan")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                bottomTabs.forEach { (route, icon) ->
                                    val shortLabel = when (route) {
                                        AppRoute.DASHBOARD -> "Beranda"
                                        AppRoute.KITAB_KUNING -> "Kitab"
                                        AppRoute.PENILAIAN -> "Penilaian"
                                        AppRoute.ABSENSI -> "Absensi"
                                        AppRoute.JADWAL_SHOLAT -> "Sholat"
                                        AppRoute.KEUANGAN -> if (role == UserRole.WALI_SANTRI) "Tagihan" else "Keuangan"
                                        AppRoute.KIRIMAN_UANG -> "Kirim"
                                        AppRoute.ALUMNI -> "Alumni"
                                        AppRoute.AL_QURAN -> "Al-Qur'an"
                                        else -> "Kajian"
                                    }
                                    NavigationBarItem(
                                        selected = currentRoute == route,
                                        onClick = { currentRoute = route },
                                        icon = { Icon(icon, contentDescription = route.label) },
                                        label = { Text(shortLabel, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        when (currentRoute) {
                            AppRoute.DASHBOARD -> DashboardScreen(vm) { currentRoute = it }
                            AppRoute.SANTRI -> SantriScreen(vm)
                            AppRoute.USTAZ -> UstazScreen(vm)
                            AppRoute.ABSENSI -> AbsensiScreen(vm)
                            AppRoute.PERIZINAN -> PerizinanScreen(vm)
                            AppRoute.PEMBINAAN -> PembinaanScreen(vm)
                            AppRoute.KITAB_KUNING -> KitabKuningScreen(vm)
                            AppRoute.PENILAIAN -> PenilaianSantriScreen(vm)
                            AppRoute.KEUANGAN -> KeuanganScreen(vm)
                            AppRoute.KIRIMAN_UANG -> KirimanUangScreen(vm)
                            AppRoute.ZAKAT -> ZakatScreen(vm)
                            AppRoute.SHODAQOH -> ShodaqohScreen(vm)
                            AppRoute.PEMBANGUNAN -> PembangunanScreen(vm)
                            AppRoute.ALUMNI -> AlumniScreen(vm) { preset ->
                                vm.requestKirimanPreset(preset)
                                currentRoute = AppRoute.KIRIMAN_UANG
                            }
                            AppRoute.JADWAL_SHOLAT -> PrayerScheduleScreen(vm)
                            AppRoute.AL_QURAN -> QuranScreen(onNotify = { vm.showMessage(it) })
                            AppRoute.QUOTES -> QuotesScreen(vm)
                            AppRoute.KAJIAN_ISLAMI -> KajianIslamiScreen(vm)
                            AppRoute.KEGIATAN -> KegiatanScreen(vm)
                            AppRoute.PENGUMUMAN -> PengumumanScreen(vm)
                            AppRoute.PENGGUNA -> PenggunaScreen(vm)
                            AppRoute.LAPORAN -> LaporanScreen(vm)
                            AppRoute.PENGATURAN -> PengaturanScreen(vm, onSignOut = onSignOut)
                        }
                    }
                }
            }
        }
    }

    receiptDialog?.let { data ->
        DigitalKuitansiDialog(data = data, onDismiss = { vm.dismissReceipt() })
    }
}
