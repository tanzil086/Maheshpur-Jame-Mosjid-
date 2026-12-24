package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AdminSubScreen
import com.example.ui.MainTab
import com.example.ui.MosqueViewModel
import com.example.ui.components.IslamicStatusHeader
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InfoAndGuideScreen
import com.example.ui.screens.PrayerScheduleScreen
import com.example.ui.screens.RamadanScreen
import com.example.ui.screens.admin.*
import com.example.ui.theme.GoldBright
import com.example.ui.theme.MosqueTheme
import com.example.ui.theme.mosqueColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MosqueViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            MosqueTheme(darkTheme = state.darkModeOverride ?: androidx.compose.foundation.isSystemInDarkTheme()) {
                MosqueAppRoot(vm = vm)
            }
        }
    }
}

private data class NavTabMeta(
    val tab: MainTab,
    val iconResId: Int? = null,
    val vectorIcon: ImageVector? = null
)

private val mainTabs = listOf(
    NavTabMeta(MainTab.HOME, iconResId = R.drawable.ic_nav_home),
    NavTabMeta(MainTab.PRAYER, iconResId = R.drawable.ic_nav_prayer),
    NavTabMeta(MainTab.RAMADAN, iconResId = R.drawable.ic_nav_roja),
    NavTabMeta(MainTab.COMMUNITY, iconResId = R.drawable.ic_nav_committee),
    NavTabMeta(MainTab.ADMIN, iconResId = R.drawable.ic_nav_admin)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MosqueAppRoot(vm: MosqueViewModel) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = mosqueColors

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            vm.clearToast()
        }
    }

    val isInsideAdminSub = state.currentTab == MainTab.ADMIN &&
        state.adminSession.isAuthorizedAdmin &&
        state.adminSubScreen != AdminSubScreen.DASHBOARD

    BackHandler(enabled = isInsideAdminSub) {
        vm.popAdminToDashboard()
    }
    BackHandler(enabled = !isInsideAdminSub && state.currentTab != MainTab.HOME) {
        vm.selectTab(MainTab.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && !isInsideAdminSub) {
                NavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .border(width = 0.7.dp, color = colors.cardGlassBorder),
                    containerColor = colors.navBarGlass
                ) {
                    Spacer(Modifier.height(16.dp))
                    mainTabs.forEach { meta ->
                        val selected = state.currentTab == meta.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { vm.selectTab(meta.tab) },
                            icon = { CustomNavIcon(meta, selected) },
                            label = {
                                Text(
                                    meta.tab.labelBn,
                                    maxLines = 1,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.accentEmerald else colors.mutedText
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = colors.emeraldTintBg
                            )
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (isInsideAdminSub) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.navBarGlass)
                                .statusBarsPadding()
                        ) {
                            TopAppBar(
                                title = {
                                    Text(
                                        state.adminSubScreen.titleBn,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.titleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                navigationIcon = {
                                    IconButton(onClick = { vm.popAdminToDashboard() }) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "ড্যাশবোর্ডে ফিরুন",
                                            tint = colors.accentEmerald
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(onClick = { vm.toggleDarkMode() }) {
                                        Icon(
                                            if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                            contentDescription = if (colors.isDark) "লাইট মোড" else "ডার্ক মোড",
                                            tint = colors.accentGold
                                        )
                                    }
                                },
                                windowInsets = WindowInsets(0, 0, 0, 0),
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent
                                )
                            )
                            IslamicStatusHeader(
                                prayerTimes = state.prayerTimes,
                                nowMillis = state.nowMillis,
                                onPrayerClick = { vm.selectTab(MainTab.PRAYER) },
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && !isInsideAdminSub) {
                        Surface(
                            color = colors.navBarGlass,
                            modifier = Modifier.fillMaxWidth(),
                            shadowElevation = 6.dp
                        ) {
                            Column {
                                HorizontalDivider(thickness = 0.8.dp, color = colors.cardGlassBorder)
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    mainTabs.forEach { meta ->
                                        val selected = state.currentTab == meta.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { vm.selectTab(meta.tab) },
                                            icon = { CustomNavIcon(meta, selected) },
                                            label = {
                                                Text(
                                                    meta.tab.labelBn,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) colors.accentEmerald else colors.mutedText
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = colors.emeraldTintBg
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentMod = Modifier.fillMaxSize().widthIn(max = 780.dp)
                    when (state.currentTab) {
                        MainTab.HOME -> HomeScreen(
                            state = state,
                            onNavigateTab = { vm.selectTab(it) },
                            onSyncClick = { vm.syncNow() },
                            onToggleTheme = { vm.toggleDarkMode() },
                            modifier = contentMod
                        )
                        MainTab.PRAYER -> PrayerScheduleScreen(
                            state = state,
                            onToggleNotification = { p, isAzan, en -> vm.togglePrayerNotification(p, isAzan, en) },
                            onAdminEditTime = { p, a, j -> vm.updatePrayerTime(p, a, j) },
                            onToggleTheme = { vm.toggleDarkMode() },
                            onOpenRamadan = { vm.selectTab(MainTab.RAMADAN) },
                            modifier = contentMod
                        )
                        MainTab.RAMADAN -> RamadanScreen(
                            state = state,
                            onToggleTheme = { vm.toggleDarkMode() },
                            onNavigatePrayer = { vm.selectTab(MainTab.PRAYER) },
                            onOpenAdminEditor = if (state.adminSession.isAuthorizedAdmin) {
                                { vm.openAdminScreen(AdminSubScreen.RAMADAN) }
                            } else null,
                            modifier = contentMod
                        )
                        MainTab.COMMUNITY -> CommunityScreen(
                            state = state,
                            onExportNoticePdf = { notice, print -> vm.exportNoticePdf(context, notice, print) },
                            onToggleTheme = { vm.toggleDarkMode() },
                            onNavigatePrayer = { vm.selectTab(MainTab.PRAYER) },
                            modifier = contentMod
                        )
                        MainTab.GUIDE -> InfoAndGuideScreen(
                            state = state,
                            onToggleTheme = { vm.toggleDarkMode() },
                            modifier = contentMod
                        )
                        MainTab.ADMIN -> {
                            val session = state.adminSession
                            if (!session.isAuthorizedAdmin) {
                                AdminAuthGateScreen(
                                    state = state,
                                    onLocalLogin = { uid, pw, actor, onErr ->
                                        vm.loginWithLocalCredentials(uid, pw, actor, onErr)
                                    },
                                    onToggleTheme = { vm.toggleDarkMode() },
                                    onNavigatePrayer = { vm.selectTab(MainTab.PRAYER) },
                                    modifier = contentMod
                                )
                            } else {
                                key(session.sessionKey) {
                                    when (state.adminSubScreen) {
                                        AdminSubScreen.DASHBOARD -> AdminDashboardScreen(
                                            state = state,
                                            onOpenScreen = { vm.openAdminScreen(it) },
                                            onSyncNow = { vm.syncNow() },
                                            onSignOut = { vm.signOutAdmin() },
                                            onToggleTheme = { vm.toggleDarkMode() },
                                            onNavigatePrayer = { vm.selectTab(MainTab.PRAYER) },
                                            modifier = contentMod
                                        )
                                        AdminSubScreen.DONATIONS -> DonationsAndReceiptsScreen(state, vm, contentMod)
                                        AdminSubScreen.FINANCE -> FinanceScreen(state, vm, contentMod)
                                        AdminSubScreen.REPORTS -> ReportsAndChartsScreen(state, vm, contentMod)
                                        AdminSubScreen.MUSALLIS -> MusalliAdminScreen(state, vm, contentMod)
                                        AdminSubScreen.PEOPLE -> PeopleAdminScreen(state, vm, contentMod)
                                        AdminSubScreen.NOTICES_EVENTS -> NoticesAndEventsAdminScreen(state, vm, contentMod)
                                        AdminSubScreen.CONSTRUCTION -> ConstructionAdminScreen(state, vm, contentMod)
                                        AdminSubScreen.SIGNATURES -> SignaturesAdminScreen(state, vm, contentMod)
                                        AdminSubScreen.ADMINS -> AdminsAndAuditScreen(state, vm, contentMod)
                                        AdminSubScreen.RAMADAN -> RamadanAdminScreen(state, vm, contentMod)
                                        AdminSubScreen.SETTINGS_BACKUP -> SettingsAndBackupScreen(state, vm, contentMod)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomNavIcon(meta: NavTabMeta, selected: Boolean) {
    val colors = mosqueColors
    Box(
        modifier = Modifier
            .size(if (selected) 30.dp else 26.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (selected) Modifier.border(0.8.dp, GoldBright.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (meta.iconResId != null) {
            Image(
                painter = painterResource(meta.iconResId),
                contentDescription = meta.tab.labelBn,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (selected) 1f else 0.78f)
            )
        } else if (meta.vectorIcon != null) {
            Icon(
                imageVector = meta.vectorIcon,
                contentDescription = meta.tab.labelBn,
                tint = if (selected) colors.accentGold else colors.mutedText,
                modifier = Modifier.size(if (selected) 24.dp else 21.dp)
            )
        }
    }
}
