package com.example.ui.screens.admin

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.credentials.CredentialManager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import com.example.auth.LocalAdminAuthHelper
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.model.AdminRole
import com.example.data.model.MosqueConstants
import com.example.ui.AdminSubScreen
import com.example.ui.MosqueUiState
import com.example.ui.components.IslamicStatusHeader
import com.example.ui.components.MetricStatCard
import com.example.ui.components.MosqueLogoBadge
import com.example.ui.components.MosqueWatermarkBackground
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.util.BanglaUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAuthGateScreen(
    state: MosqueUiState,
    onLocalLogin: (userId: String, password: String, actorLabel: String, onError: (String) -> Unit) -> Unit,
    onToggleTheme: () -> Unit = {},
    onNavigatePrayer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = mosqueColors
    var selectedRole by remember { mutableStateOf(LocalAdminAuthHelper.LOGIN_ROLES.first()) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var userId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IslamicStatusHeader(
                prayerTimes = state.prayerTimes,
                nowMillis = state.nowMillis,
                sectionTitle = "অ্যাডমিন প্যানেল",
                onToggleTheme = onToggleTheme,
                onPrayerClick = onNavigatePrayer
            )
            Spacer(Modifier.height(28.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                shape = RoundedCornerShape(26.dp),
                color = colors.cardGlassStrong,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, colors.cardGlassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MosqueLogoBadge(logoLocalPath = state.profile.logoLocalPath, size = 76.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "অ্যাডমিন লগইন",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.titleText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))

                    // পদঃ ড্রপ-ডাউন বাটন
                    ExposedDropdownMenuBox(
                        expanded = roleMenuExpanded,
                        onExpandedChange = { roleMenuExpanded = !roleMenuExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedRole,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("পদ") },
                            leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuExpanded) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("admin_role_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = roleMenuExpanded,
                            onDismissRequest = { roleMenuExpanded = false }
                        ) {
                            LocalAdminAuthHelper.LOGIN_ROLES.forEach { roleName ->
                                DropdownMenuItem(
                                    text = { Text(roleName) },
                                    onClick = {
                                        selectedRole = roleName
                                        roleMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // ইউজার আইডি
                    OutlinedTextField(
                        value = userId,
                        onValueChange = { userId = it; errorMsg = null },
                        label = { Text("ইউজার আইডি") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("local_admin_user_id_input")
                    )

                    Spacer(Modifier.height(12.dp))

                    // পাসওয়ার্ড
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text("পাসওয়ার্ড") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "পাসওয়ার্ড লুকান" else "পাসওয়ার্ড দেখুন"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("local_admin_password_input")
                    )

                    errorMsg?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = StatusError, textAlign = TextAlign.Center)
                    }

                    Spacer(Modifier.height(18.dp))

                    Button(
                        onClick = {
                            errorMsg = null
                            onLocalLogin(userId, password, selectedRole) { msg ->
                                errorMsg = msg
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("local_admin_submit_button")
                    ) {
                        Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("লগইন করুন", style = MaterialTheme.typography.labelLarge)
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
    @param:DrawableRes val iconResId: Int,
    val badgeCount: Int = 0
)

@Composable
fun AdminDashboardScreen(
    state: MosqueUiState,
    onOpenScreen: (AdminSubScreen) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onToggleTheme: () -> Unit = {},
    onNavigatePrayer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = mosqueColors
    val credentialManager = remember { CredentialManager.create(context) }
    val role = state.adminSession.role ?: AdminRole.CASHIER
    val s = state.summary

    val tiles = remember(role, s, state.musallis.size, state.pendingSyncCount) {
        buildList {
            if (role.canManagePeople || role == AdminRole.PRESIDENT) {
                add(DashboardTile(AdminSubScreen.PEOPLE, "কমিটি ও তথ্য আপডেট", "পদ, নাম, ছবি ও মোবাইল নং", R.drawable.ic_admin_people))
                add(DashboardTile(AdminSubScreen.MUSALLIS, "মুসল্লি তালিকা ও প্রোফাইল", "গ্রামের মুসল্লি, Excel ও PDF", R.drawable.ic_admin_musallis))
            }
            if (role.canManageFinance || role == AdminRole.PRESIDENT || role == AdminRole.SECRETARY) {
                add(DashboardTile(AdminSubScreen.DONATIONS, "অনুদান ও ডিজিটাল রসিদ", "হুবহু আদায় রশিদ ও PDF", R.drawable.ic_admin_donations, s.pendingCancelsCount))
            }
            add(DashboardTile(AdminSubScreen.FINANCE, "আয়-ব্যয় হিসাব", "অনুমোদন ও ভাউচার", R.drawable.ic_admin_finance, s.pendingExpensesCount))
            add(DashboardTile(AdminSubScreen.REPORTS, "রিপোর্ট ও চার্ট", "PDF ও Excel CSV", R.drawable.ic_admin_reports))
            if (role.canPublishNotice || role == AdminRole.CASHIER) {
                add(DashboardTile(AdminSubScreen.NOTICES_EVENTS, "নোটিশ ও জানাজা", "মাহফিল ও ঘোষণা", R.drawable.ic_admin_notices))
            }
            add(DashboardTile(AdminSubScreen.CONSTRUCTION, "নির্মাণ ও উন্নয়ন", "বাজেট ও অগ্রগতি", R.drawable.ic_admin_construction))
            if (role.canManageSignatures) {
                add(DashboardTile(AdminSubScreen.SIGNATURES, "স্বাক্ষর ব্যবস্থাপনা", "ডকুমেন্ট অনুযায়ী স্বাক্ষর", R.drawable.ic_admin_signatures))
            }
            if (role.canManageAdmins || role.canViewAuditLogs) {
                add(DashboardTile(AdminSubScreen.ADMINS, "অ্যাডমিন ও অডিট লগ", "নিরাপত্তা ও কার্যক্রমের লগ", R.drawable.ic_admin_admins))
            }
            add(DashboardTile(AdminSubScreen.RAMADAN, "রোজা ও ইফতার", "সেহরি, ইফতার ও ৩০ দিনের তালিকা", R.drawable.ic_nav_roja))
            add(DashboardTile(AdminSubScreen.SETTINGS_BACKUP, "সেটিংস ও ব্যাকআপ", "মসজিদ তথ্য, পাসওয়ার্ড ও JSON", R.drawable.ic_admin_settings, state.pendingSyncCount))
        }
    }

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            IslamicStatusHeader(
                prayerTimes = state.prayerTimes,
                nowMillis = state.nowMillis,
                sectionTitle = "অ্যাডমিন ড্যাশবোর্ড",
                onToggleTheme = onToggleTheme,
                onPrayerClick = onNavigatePrayer
            )
        }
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
                                onClick = {
                                    if (state.adminSession.isLocalAuth) {
                                        onSignOut()
                                    } else {
                                        signOutGoogle(credentialManager, scope, onSignOut)
                                    }
                                },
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
                                        Text(
                                            when {
                                                state.adminSession.isLocalAuth -> "লোকাল মোড — Room-এ সংরক্ষিত (ক্লাউড সিঙ্কের জন্য Google ঐচ্ছিক)"
                                                state.isOnline -> "অনলাইন — ট্যাপ করে সিঙ্ক করুন"
                                                else -> "অফলাইন — Room-এ সংরক্ষিত হচ্ছে"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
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
                    MetricStatCard("মোট আয়", BanglaUtils.formatTakaPlain(s.totalIncome), Icons.Rounded.TrendingUp, colors.successText, subtitle = "আজ: ${BanglaUtils.formatTakaPlain(s.todayIncome)}", modifier = Modifier.weight(1f))
                    MetricStatCard("মোট ব্যয়", BanglaUtils.formatTakaPlain(s.totalExpense), Icons.Rounded.TrendingDown, colors.errorText, subtitle = "আজ: ${BanglaUtils.formatTakaPlain(s.todayExpense)}", modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricStatCard("বর্তমান ব্যালেন্স", BanglaUtils.formatTakaPlain(s.balance), Icons.Rounded.AccountBalance, colors.accentEmerald, containerColor = colors.emeraldMistBg, modifier = Modifier.weight(1f))
                    MetricStatCard("নির্মাণ অবশিষ্ট", BanglaUtils.formatTakaPlain(s.constructionRemaining), Icons.Rounded.Foundation, colors.accentGold, containerColor = colors.goldTintBg, modifier = Modifier.weight(1f))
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
                            color = colors.warningBg,
                            border = BorderStroke(1.dp, colors.warningText.copy(alpha = 0.35f))
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PendingActions, contentDescription = null, tint = colors.warningText)
                                Spacer(Modifier.width(10.dp))
                                Text("${BanglaUtils.toBanglaDigits(s.pendingExpensesCount)} টি ব্যয় সভাপতির অনুমোদনের অপেক্ষায়", style = MaterialTheme.typography.labelLarge, color = colors.warningText, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (s.pendingCancelsCount > 0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenScreen(AdminSubScreen.DONATIONS) },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.errorBg,
                            border = BorderStroke(1.dp, colors.errorText.copy(alpha = 0.35f))
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, tint = colors.errorText)
                                Spacer(Modifier.width(10.dp))
                                Text("${BanglaUtils.toBanglaDigits(s.pendingCancelsCount)} টি রসিদ বাতিলের আবেদন অপেক্ষমাণ", style = MaterialTheme.typography.labelLarge, color = colors.errorText, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Module Launcher Grid
        item {
            Text("ব্যবস্থাপনা মডিউলসমূহ", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
        }
        val rows = tiles.chunked(2)
        items(rows.size) { rowIdx ->
            val pair = rows[rowIdx]
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { tile ->
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onOpenScreen(tile.screen) }.testTag("admin_tile_${tile.screen.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardGlass,
                        border = BorderStroke(1.dp, colors.cardGlassBorder)
                    ) {
                        Box(Modifier.padding(14.dp)) {
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.emeraldMistBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(tile.iconResId),
                                            contentDescription = tile.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(46.dp)
                                        )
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
                                Text(tile.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tile.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
