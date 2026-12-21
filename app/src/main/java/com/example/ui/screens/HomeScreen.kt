package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.MosqueConstants
import com.example.ui.MainTab
import com.example.ui.MosqueUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun HomeScreen(
    state: MosqueUiState,
    onNavigateTab: (MainTab) -> Unit,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cal = remember(state.nowMillis) { BanglaUtils.currentCalendarBD(state.nowMillis) }
    val liveTime = remember(cal.get(Calendar.SECOND), cal.get(Calendar.MINUTE), cal.get(Calendar.HOUR_OF_DAY)) {
        BanglaUtils.formatTime12hBn(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), cal.get(Calendar.SECOND))
    }
    val banglaDate = remember(cal.get(Calendar.DAY_OF_YEAR)) { BanglaUtils.formatBanglaDate(state.nowMillis) }
    val englishDate = remember(cal.get(Calendar.DAY_OF_YEAR)) { BanglaUtils.formatEnglishDateBn(state.nowMillis) }
    val hijriDate = remember(cal.get(Calendar.DAY_OF_YEAR)) { BanglaUtils.formatHijriDateBn(state.nowMillis) }
    val nextPrayer = remember(state.prayerTimes, state.nowMillis) { computeNextPrayer(state.prayerTimes, state.nowMillis) }

    val galleryPhotos = MosqueGalleryPhotos
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { galleryPhotos.size })
    var lightboxInitialIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, lightboxInitialIndex) {
        if (!pagerState.isScrollInProgress && lightboxInitialIndex == null) {
            delay(4000L)
            val next = (pagerState.currentPage + 1) % galleryPhotos.size
            pagerState.animateScrollToPage(next)
        }
    }

    MosqueWatermarkBackground(
        modifier = modifier.fillMaxSize(),
        alpha = 0.055f
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // AUTO-SLIDING MOSQUE PHOTO HERO CAROUSEL
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(292.dp)
                    .clickable { lightboxInitialIndex = pagerState.currentPage }
                    .testTag("home_photo_carousel")
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = galleryPhotos[page]
                    Image(
                        painter = painterResource(item.resId),
                        contentDescription = item.captionBn,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    EmeraldInk.copy(alpha = 0.28f),
                                    EmeraldInk.copy(alpha = 0.30f),
                                    EmeraldDeep.copy(alpha = 0.90f)
                                )
                            )
                        )
                )
                // Top action pill row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GoldPrimary.copy(alpha = 0.95f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                state.profile.rebuiltYear,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.38f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                        ) {
                            Text(
                                "${BanglaUtils.toBanglaDigits(pagerState.currentPage + 1)} / ${BanglaUtils.toBanglaDigits(galleryPhotos.size)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            modifier = Modifier.testTag("home_sync_button").clickable { onSyncClick() },
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.38f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(Modifier.size(13.dp), color = GoldBright, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        if (state.isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                        contentDescription = "সিঙ্ক অবস্থা",
                                        tint = if (state.pendingSyncCount == 0 && state.isOnline) Color(0xFF9DF0C4) else GoldBright,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (state.isOnline) "অনলাইন" else "অফলাইন",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Mosque emblem, caption & slider dots anchored bottom
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        MosqueLogoBadge(logoLocalPath = state.profile.logoLocalPath, size = 62.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.profile.name,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, lineHeight = 25.sp),
                                color = Color.White,
                                maxLines = 2
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = GoldBright, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    state.profile.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                galleryPhotos[pagerState.currentPage].captionBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright.copy(alpha = 0.95f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Slider dot indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(galleryPhotos.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(6.dp)
                                    .width(if (selected) 18.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) GoldBright else Color.White.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        }

        // LIVE CLOCK + TRIPLE DATES (Bangla, English, Hijri)
        item {
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(hijriDate, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldDeep)
                        Text(banglaDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text(englishDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("বাংলাদেশ সময়", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(liveTime, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // NEXT PRAYER COUNTDOWN CARD
        item {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .testTag("home_prayer_card")
                    .clickable { onNavigateTab(MainTab.PRAYER) },
                shape = RoundedCornerShape(22.dp),
                color = EmeraldDeep
            ) {
                Box(
                    modifier = Modifier.background(
                        Brush.linearGradient(listOf(EmeraldDeep, EmeraldRich))
                    ).padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("পরবর্তী নামাজ (জামাত)", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "${nextPrayer.prayerNameBn} • ${nextPrayer.jamaatTimeFormatted}",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GoldPrimary
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("বাকি সময়", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                                    Text(
                                        BanglaUtils.formatCountdownBn(nextPrayer.remainingSeconds),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            state.prayerTimes.filter { it.prayerKey != "JUMUAH" }.forEach { pt ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(pt.nameBn, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        BanglaUtils.formatTime24hToBn(pt.jamaatTime).replace(" AM", "").replace(" PM", ""),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (pt.nameBn == nextPrayer.prayerNameBn) GoldBright else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // PUBLIC FINANCIAL SUMMARY
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslamicSectionHeader(
                    title = "প্রকাশযোগ্য আর্থিক সারসংক্ষেপ",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    actionLabel = "অ্যাডমিন লগইন",
                    onAction = { onNavigateTab(MainTab.ADMIN) }
                )
                val pubIncome = if (state.summary.monthIncome > 0) state.summary.monthIncome else state.profile.publicMonthlyIncome
                val pubExpense = if (state.summary.monthExpense > 0) state.summary.monthExpense else state.profile.publicMonthlyExpense
                val pubBalance = if (state.summary.balance != 0.0) state.summary.balance else state.profile.publicBalance
                val pubConst = if (state.summary.constructionRemaining > 0) state.summary.constructionRemaining else state.profile.publicConstructionFund

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricStatCard(
                        title = "মাসিক মোট আয়",
                        value = BanglaUtils.formatTakaPlain(pubIncome),
                        icon = Icons.Rounded.TrendingUp,
                        accentColor = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatCard(
                        title = "মাসিক মোট ব্যয়",
                        value = BanglaUtils.formatTakaPlain(pubExpense),
                        icon = Icons.Rounded.TrendingDown,
                        accentColor = StatusError,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricStatCard(
                        title = "বর্তমান তহবিল",
                        value = BanglaUtils.formatTakaPlain(pubBalance),
                        icon = Icons.Rounded.Savings,
                        accentColor = EmeraldDeep,
                        containerColor = EmeraldMist,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatCard(
                        title = "নির্মাণ তহবিল",
                        value = BanglaUtils.formatTakaPlain(pubConst),
                        icon = Icons.Rounded.Foundation,
                        accentColor = GoldDeep,
                        containerColor = GoldSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // LATEST NOTICES
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslamicSectionHeader(
                    title = "গুরুত্বপূর্ণ নোটিশ বোর্ড",
                    icon = Icons.Rounded.Campaign,
                    actionLabel = "সব দেখুন",
                    onAction = { onNavigateTab(MainTab.COMMUNITY) }
                )
                if (state.notices.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "বর্তমানে কোনো নতুন নোটিশ নেই",
                        message = "কমিটি থেকে নোটিশ প্রকাশ করা হলে তা এখানে সাথে সাথে দেখা যাবে।"
                    )
                } else {
                    state.notices.take(3).forEach { n ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge(n.category, EmeraldSoft, EmeraldDeep)
                                    Text("${n.dateText} • ${n.timeText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(n.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Spacer(Modifier.height(3.dp))
                                Text(n.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // DONATION INFO & CONSTRUCTION PROGRESS
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslamicSectionHeader(
                    title = "নির্মাণ ও উন্নয়ন কার্যক্রম",
                    icon = Icons.Rounded.Construction,
                    actionLabel = "বিস্তারিত",
                    onAction = { onNavigateTab(MainTab.COMMUNITY) }
                )
                if (state.projects.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = GoldSoft.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f))
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Mosque, contentDescription = null, tint = GoldDeep, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("মসজিদ পুনর্নির্মাণ ও দান সহায়তা", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldInk)
                                Text(
                                    "সাধারণ অনুদান, নির্মাণ তহবিল, যাকাত বা ফিতরা দিতে মসজিদ কমিটির সঙ্গে যোগাযোগ করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    state.projects.take(2).forEach { pr ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(pr.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                                    StatusBadge("${BanglaUtils.toBanglaDigits(pr.progressPercent)}%", EmeraldSoft, EmeraldDeep)
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (pr.progressPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = EmeraldDeep,
                                    trackColor = EmeraldSoft
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "বাজেট: ${BanglaUtils.formatTakaPlain(pr.budget)}  •  সংগৃহীত: ${BanglaUtils.formatTakaPlain(pr.collected)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // CONTACT & GOOGLE MAPS
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslamicSectionHeader(title = "যোগাযোগ ও অবস্থান", icon = Icons.Rounded.Map)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(state.profile.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(state.profile.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val phone = state.profile.contactPhone
                                    if (phone.isNotBlank()) {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                    } else {
                                        onNavigateTab(MainTab.GUIDE)
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("home_call_button")
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.profile.contactPhone.isNotBlank()) "কল করুন" else "যোগাযোগ")
                            }
                            OutlinedButton(
                                onClick = {
                                    val url = state.profile.mapsUrl.ifBlank { MosqueConstants.DEFAULT_MAPS_QUERY }
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                },
                                modifier = Modifier.weight(1f).testTag("home_maps_button")
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ম্যাপ দেখুন")
                            }
                        }
                    }
                }
            }
        }

        // COMMITTEE QUICK PREVIEW
        item {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clickable { onNavigateTab(MainTab.COMMUNITY) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("কমিটি, উপদেষ্টা, খতিব ও মোয়াজ্জেম", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "কমিটি: ${BanglaUtils.toBanglaDigits(state.committee.size)} জন • উপদেষ্টা: ${BanglaUtils.toBanglaDigits(state.advisory.size)}/৫ জন",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    }

    // Full-screen swipeable photo lightbox viewer
    lightboxInitialIndex?.let { startIdx ->
        val fullPagerState = rememberPagerState(initialPage = startIdx, pageCount = { galleryPhotos.size })
        Dialog(
            onDismissRequest = { lightboxInitialIndex = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                HorizontalPager(state = fullPagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val item = galleryPhotos[page]
                    Image(
                        painter = painterResource(item.resId),
                        contentDescription = item.captionBn,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.55f)) {
                        Text(
                            "${BanglaUtils.toBanglaDigits(fullPagerState.currentPage + 1)} / ${BanglaUtils.toBanglaDigits(galleryPhotos.size)}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = { lightboxInitialIndex = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = Color.White)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Text(
                        galleryPhotos[fullPagerState.currentPage].captionBn,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
