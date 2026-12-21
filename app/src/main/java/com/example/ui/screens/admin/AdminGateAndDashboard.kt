package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.model.AdminRole
import com.example.data.model.MosqueConstants
import com.example.ui.AdminSubScreen
import com.example.ui.MosqueUiState
import com.example.ui.components.MetricStatCard
import com.example.ui.components.MosqueLogoBadge
import com.example.ui.components.MosqueWatermarkBackground
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.util.BanglaUtils

@Composable
fun AdminAuthGateScreen(
    state: MosqueUiState,
    onAuthSuccess: () -> Unit,
    onSignOutComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (state.adminSession.firebaseUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val session = state.adminSession
    MosqueWatermarkBackground(modifier = modifier.fillMaxSize(), alpha = 0.07f) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MosqueLogoBadge(logoLocalPath = state.profile.logoLocalPath, size = 76.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    "অ্যাডমিন প্যানেল লগইন",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    state.profile.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))

                when {
                    session.checkingRole -> {
                        CircularProgressIndicator(color = EmeraldDeep)
                        Spacer(Modifier.height(10.dp))
                        Text("অনুমতি যাচাই করা হচ্ছে...", style = MaterialTheme.typography.bodySmall)
                    }
                    session.firebaseUser != null && session.role == null -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StatusErrorBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = StatusError)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "অননুমোদিত অ্যাকাউন্ট",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = StatusError
                                )
                                Text(
                                    "${session.email} অ্যাডমিন তালিকায় নিবন্ধিত নয়। Main Admin (${MosqueConstants.MAIN_ADMIN_NAME})-এর সাথে যোগাযোগ করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusError,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { signOutGoogle(credentialManager, scope, onSignOutComplete) },
                            modifier = Modifier.fillMaxWidth().testTag("admin_unauthorized_signout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("অন্য অ্যাকাউন্ট দিয়ে চেষ্টা করুন")
                        }
                    }
                    else -> {
                        Text(
                            "নিরাপদ Role-Based অ্যাক্সেসের জন্য অনুমোদিত Google অ্যাকাউন্ট দিয়ে সাইন ইন করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldMist,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("অনুমোদিত ৪টি পদ:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldDeep)
                                Text("১. Main Admin — ${MosqueConstants.MAIN_ADMIN_NAME} (সাংগঠনিক সম্পাদক)", style = MaterialTheme.typography.bodySmall)
                                Text("২. সভাপতি • ৩. সাধারণ সম্পাদক • ৪. অর্থ সম্পাদক", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = {
                                errorMsg = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { isLoading = false; onAuthSuccess() },
                                    onAuthError = { msg -> isLoading = false; errorMsg = msg },
                                    scope = scope,
                                    onAuthCancelled = { isLoading = false }
                                )
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Google দিয়ে সাইন ইন করুন", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        errorMsg?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = StatusError, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
    }
}

private data class DashboardTile(
    val screen: AdminSubScreen,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val badgeCount: Int = 0
)

@Composable
fun AdminDashboardScreen(
    state: MosqueUiState,
    onOpenScreen: (AdminSubScreen) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val role = state.adminSession.role ?: AdminRole.CASHIER
    val s = state.summary

    val tiles = remember(role, s, state.musallis.size, state.pendingSyncCount) {
        buildList {
            if (role.canManageFinance || role == AdminRole.PRESIDENT || role == AdminRole.SECRETARY) {
                add(DashboardTile(AdminSubScreen.DONATIONS, "অনুদান ও রসিদ", "A5 PDF ও বাতিল ইতিহাস", Icons.Rounded.ReceiptLong, EmeraldDeep, s.pendingCancelsCount))
            }
            add(DashboardTile(AdminSubScreen.FINANCE, "আয়-ব্যয় হিসাব", "অনুমোদন ও ভাউচার", Icons.Rounded.AccountBalanceWallet, StatusSuccess, s.pendingExpensesCount))
            add(DashboardTile(AdminSubScreen.REPORTS, "রিপোর্ট ও চার্ট", "PDF ও Excel CSV", Icons.Rounded.BarChart, GoldDeep))
            if (role.canManagePeople || role == AdminRole.PRESIDENT) {
                add(DashboardTile(AdminSubScreen.MUSALLIS, "মুসল্লি ডিরেক্টরি", "${BanglaUtils.toBanglaDigits(state.musallis.size)} জন • Excel/CSV ইমপোর্ট", Icons.Rounded.ContactPage, EmeraldRich))
                add(DashboardTile(AdminSubScreen.PEOPLE, "কমিটি ও দায়িত্বপ্রাপ্ত", "উপদেষ্টা সর্বোচ্চ ৫ জন", Icons.Rounded.Groups, EmeraldMid))
            }
            if (role.canPublishNotice || role == AdminRole.CASHIER) {
                add(DashboardTile(AdminSubScreen.NOTICES_EVENTS, "নোটিশ ও জানাজা", "মাহফিল ও ঘোষণা", Icons.Rounded.Campaign, GoldPrimary))
            }
            add(DashboardTile(AdminSubScreen.CONSTRUCTION, "নির্মাণ ও উন্নয়ন", "বাজেট ও অগ্রগতি", Icons.Rounded.Construction, EmeraldDeep))
            if (role.canManageSignatures) {
                add(DashboardTile(AdminSubScreen.SIGNATURES, "স্বাক্ষর ব্যবস্থাপনা", "ডকুমেন্ট অনুযায়ী স্বাক্ষর", Icons.Rounded.Draw, GoldDeep))
            }
            if (role.canManageAdmins || role.canViewAuditLogs) {
                add(DashboardTile(AdminSubScreen.ADMINS, "অ্যাডমিন ও অডিট লগ", "Role ও নিরাপত্তা লগ", Icons.Rounded.AdminPanelSettings, EmeraldInk))
            }
            add(DashboardTile(AdminSubScreen.SETTINGS_BACKUP, "সেটিংস ও ব্যাকআপ", "সিঙ্ক, JSON ও সময়সূচি", Icons.Rounded.SettingsBackupRestore, StatusWarning, state.pendingSyncCount))
        }
    }

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize(), alpha = 0.055f) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Identity Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = EmeraldDeep
            ) {
                Box(modifier = Modifier.background(Brush.linearGradient(listOf(EmeraldDeep, EmeraldRich))).padding(16.dp)) {
                    Column {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                MosqueLogoBadge(logoLocalPath = state.profile.logoLocalPath, size = 48.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(state.adminSession.displayName.ifBlank { role.labelBn }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    StatusBadge(role.labelBn, GoldPrimary, Color.White)
                                }
                            }
                            IconButton(
                                onClick = { signOutGoogle(credentialManager, scope, onSignOut) },
                                modifier = Modifier.testTag("admin_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "লগআউট", tint = Color.White)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onSyncNow() }.testTag("admin_sync_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (state.isSyncing) {
                                        CircularProgressIndicator(Modifier.size(16.dp), color = GoldBright, strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            if (state.pendingSyncCount == 0 && state.isOnline) Icons.Rounded.CloudDone else Icons.Rounded.Sync,
                                            contentDescription = null,
                                            tint = if (state.pendingSyncCount == 0) Color(0xFF9DF0C4) else GoldBright,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            if (state.pendingSyncCount == 0) "সব তথ্য সিঙ্ক অবস্থায় আছে" else "${BanglaUtils.toBanglaDigits(state.pendingSyncCount)} টি রেকর্ড সিঙ্কের অপেক্ষায়",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Text(if (state.isOnline) "অনলাইন — ট্যাপ করে সিঙ্ক করুন" else "অফলাইন — Room-এ সংরক্ষিত হচ্ছে", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    }
                                }
                                Icon(Icons.Rounded.Refresh, contentDescription = "পুনরায় সিঙ্ক", tint = GoldBright, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // KPI Financial Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricStatCard("মোট আয়", BanglaUtils.formatTakaPlain(s.totalIncome), Icons.Rounded.TrendingUp, StatusSuccess, subtitle = "আজ: ${BanglaUtils.formatTakaPlain(s.todayIncome)}", modifier = Modifier.weight(1f))
                    MetricStatCard("মোট ব্যয়", BanglaUtils.formatTakaPlain(s.totalExpense), Icons.Rounded.TrendingDown, StatusError, subtitle = "আজ: ${BanglaUtils.formatTakaPlain(s.todayExpense)}", modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricStatCard("বর্তমান ব্যালেন্স", BanglaUtils.formatTakaPlain(s.balance), Icons.Rounded.AccountBalance, EmeraldDeep, containerColor = EmeraldMist, modifier = Modifier.weight(1f))
                    MetricStatCard("নির্মাণ অবশিষ্ট", BanglaUtils.formatTakaPlain(s.constructionRemaining), Icons.Rounded.Foundation, GoldDeep, containerColor = GoldSoft, modifier = Modifier.weight(1f))
                }
            }
        }

        // Pending Approval Alerts
        if (s.pendingExpensesCount > 0 || s.pendingCancelsCount > 0) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.pendingExpensesCount > 0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenScreen(AdminSubScreen.FINANCE) },
                            shape = RoundedCornerShape(14.dp),
                            color = StatusWarningBg,
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f))
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PendingActions, contentDescription = null, tint = StatusWarning)
                                Spacer(Modifier.width(10.dp))
                                Text("${BanglaUtils.toBanglaDigits(s.pendingExpensesCount)} টি ব্যয় সভাপতির অনুমোদনের অপেক্ষায়", style = MaterialTheme.typography.labelLarge, color = StatusWarning, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (s.pendingCancelsCount > 0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenScreen(AdminSubScreen.DONATIONS) },
                            shape = RoundedCornerShape(14.dp),
                            color = StatusErrorBg,
                            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f))
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, tint = StatusError)
                                Spacer(Modifier.width(10.dp))
                                Text("${BanglaUtils.toBanglaDigits(s.pendingCancelsCount)} টি রসিদ বাতিলের আবেদন অপেক্ষমাণ", style = MaterialTheme.typography.labelLarge, color = StatusError, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Module Launcher Grid (rendered via chunked rows inside LazyColumn for smooth single scroll)
        item {
            Text("ব্যবস্থাপনা মডিউলসমূহ", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        val rows = tiles.chunked(2)
        items(rows.size) { rowIdx ->
            val pair = rows[rowIdx]
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { tile ->
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onOpenScreen(tile.screen) }.testTag("admin_tile_${tile.screen.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(Modifier.padding(14.dp)) {
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Box(
                                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tile.tint.copy(alpha = 0.13f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(tile.icon, contentDescription = null, tint = tile.tint, modifier = Modifier.size(22.dp))
                                    }
                                    if (tile.badgeCount > 0) {
                                        Box(
                                            modifier = Modifier.size(24.dp).clip(CircleShape).background(StatusError),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(BanglaUtils.toBanglaDigits(tile.badgeCount), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(tile.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tile.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    }
}
