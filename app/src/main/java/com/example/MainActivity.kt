package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AdminSubScreen
import com.example.ui.MainTab
import com.example.ui.MosqueViewModel
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InfoAndGuideScreen
import com.example.ui.screens.PrayerScheduleScreen
import com.example.ui.screens.admin.*
import com.example.ui.theme.MosqueTheme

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
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTabMeta(MainTab.HOME, Icons.Rounded.Mosque, Icons.Outlined.Mosque),
    NavTabMeta(MainTab.PRAYER, Icons.Rounded.Schedule, Icons.Outlined.Schedule),
    NavTabMeta(MainTab.COMMUNITY, Icons.Rounded.Groups, Icons.Outlined.Groups),
    NavTabMeta(MainTab.GUIDE, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    NavTabMeta(MainTab.ADMIN, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MosqueAppRoot(vm: MosqueViewModel) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
                    modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.height(16.dp))
                    mainTabs.forEach { meta ->
                        val selected = state.currentTab == meta.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { vm.selectTab(meta.tab) },
                            icon = { Icon(if (selected) meta.selectedIcon else meta.unselectedIcon, contentDescription = meta.tab.labelBn) },
                            label = { Text(meta.tab.labelBn, maxLines = 1) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (isInsideAdminSub) {
                        TopAppBar(
                            title = {
                                Text(
                                    state.adminSubScreen.titleBn,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = { vm.popAdminToDashboard() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ড্যাশবোর্ডে ফিরুন")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && !isInsideAdminSub) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            mainTabs.forEach { meta ->
                                val selected = state.currentTab == meta.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(meta.tab) },
                                    icon = { Icon(if (selected) meta.selectedIcon else meta.unselectedIcon, contentDescription = meta.tab.labelBn) },
                                    label = { Text(meta.tab.labelBn, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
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
                            modifier = contentMod
                        )
                        MainTab.PRAYER -> PrayerScheduleScreen(
                            state = state,
                            onToggleNotification = { p, isAzan, en -> vm.togglePrayerNotification(p, isAzan, en) },
                            onAdminEditTime = { p, a, j -> vm.updatePrayerTime(p, a, j) },
                            modifier = contentMod
                        )
                        MainTab.COMMUNITY -> CommunityScreen(
                            state = state,
                            onExportNoticePdf = { notice, print -> vm.exportNoticePdf(context, notice, print) },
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
                                    onAuthSuccess = { vm.refreshAuthState() },
                                    onSignOutComplete = { vm.showMessage("সাইন আউট সম্পন্ন হয়েছে।") },
                                    modifier = contentMod
                                )
                            } else {
                                key(session.firebaseUser!!.uid) {
                                    when (state.adminSubScreen) {
                                        AdminSubScreen.DASHBOARD -> AdminDashboardScreen(
                                            state = state,
                                            onOpenScreen = { vm.openAdminScreen(it) },
                                            onSyncNow = { vm.syncNow() },
                                            onSignOut = { vm.showMessage("সাইন আউট সম্পন্ন হয়েছে।") },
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
