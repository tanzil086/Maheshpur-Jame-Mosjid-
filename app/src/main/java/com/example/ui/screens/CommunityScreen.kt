package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MosqueEventType
import com.example.data.model.NoticeEntity
import com.example.ui.MosqueUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IslamicStatusHeader
import com.example.ui.components.LocalImageOrFallback
import com.example.ui.components.MosqueWatermarkBackground
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.util.BanglaUtils

private enum class CommunitySubTab(val labelBn: String) {
    COMMITTEE("কমিটি"),
    ADVISORY("উপদেষ্টা"),
    STAFF("খতিব ও মোয়াজ্জেম"),
    NOTICES("নোটিশ"),
    EVENTS("জানাজা ও মাহফিল"),
    CONSTRUCTION("নির্মাণকাজ")
}

@Composable
fun CommunityScreen(
    state: MosqueUiState,
    onExportNoticePdf: (NoticeEntity, Boolean) -> Unit = { _, _ -> },
    onToggleTheme: () -> Unit = {},
    onNavigatePrayer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = mosqueColors
    var subTab by remember { mutableStateOf(CommunitySubTab.COMMITTEE) }

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        IslamicStatusHeader(
            prayerTimes = state.prayerTimes,
            nowMillis = state.nowMillis,
            sectionTitle = "কমিটি ও কার্যক্রম",
            onToggleTheme = onToggleTheme,
            onPrayerClick = onNavigatePrayer,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommunitySubTab.entries.forEach { tab ->
                FilterChip(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    label = { Text(tab.labelBn) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (subTab) {
                CommunitySubTab.COMMITTEE -> {
                    if (state.committee.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Groups,
                                title = "কমিটির তথ্য এখনো যুক্ত হয়নি",
                                message = "অ্যাডমিন প্যানেল থেকে সভাপতি, সম্পাদক, ক্যাশিয়ারসহ সব সদস্যের ছবি ও তথ্য যুক্ত করা যাবে।"
                            )
                        }
                    } else {
                        items(state.committee, key = { it.id }) { m ->
                            PersonDirectoryCard(
                                name = m.name,
                                badge = m.roleTitle,
                                phone = m.phone,
                                note = null,
                                photoPath = m.photoLocalPath,
                                onCall = { if (m.phone.isNotBlank()) context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${m.phone}"))) }
                            )
                        }
                    }
                }
                CommunitySubTab.ADVISORY -> {
                    if (state.advisory.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.VolunteerActivism,
                                title = "উপদেষ্টা পরিষদের তথ্য নেই",
                                message = "অ্যাডমিন প্যানেল থেকে উপদেষ্টা পরিষদের তথ্য যুক্ত করা যাবে।"
                            )
                        }
                    } else {
                        items(state.advisory, key = { it.id }) { m ->
                            PersonDirectoryCard(
                                name = m.name,
                                badge = "উপদেষ্টা সদস্য",
                                phone = m.phone,
                                note = m.note.ifBlank { null },
                                photoPath = m.photoLocalPath,
                                onCall = { if (m.phone.isNotBlank()) context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${m.phone}"))) }
                            )
                        }
                    }
                }
                CommunitySubTab.STAFF -> {
                    if (state.staff.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Person,
                                title = "খতিব ও মোয়াজ্জেমের তথ্য নেই",
                                message = "অ্যাডমিন প্যানেল থেকে খতিব ও মোয়াজ্জেমের ছবি, মোবাইল নম্বর ও পরিচিতি যুক্ত করা যাবে।"
                            )
                        }
                    } else {
                        items(state.staff, key = { it.id }) { s ->
                            PersonDirectoryCard(
                                name = s.name,
                                badge = if (s.staffType == "KHATIB") "খতিব" else "মোয়াজ্জেম",
                                phone = s.phone,
                                note = s.bio.ifBlank { null },
                                photoPath = s.photoLocalPath,
                                onCall = { if (s.phone.isNotBlank()) context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${s.phone}"))) }
                            )
                        }
                    }
                }
                CommunitySubTab.NOTICES -> {
                    if (state.notices.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Campaign,
                                title = "কোনো নোটিশ প্রকাশিত হয়নি",
                                message = "জুমা, কমিটির সভা, মাহফিল, রমজান বা ঈদের ঘোষণা এখানে দেখা যাবে।"
                            )
                        }
                    } else {
                        items(state.notices, key = { it.id }) { n ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.cardGlass,
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        StatusBadge(n.category, colors.emeraldTintBg, colors.accentEmerald)
                                        Text("${n.dateText} ${n.timeText}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                    }
                                    Text(n.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                    Text(n.description, style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
                                    if (!n.posterLocalPath.isNullOrBlank()) {
                                        LocalImageOrFallback(
                                            localPath = n.posterLocalPath,
                                            contentDescription = "নোটিশ পোস্টার",
                                            fallbackIcon = Icons.Rounded.Image,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth().height(160.dp)
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { onExportNoticePdf(n, true) }) {
                                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("প্রিন্ট")
                                        }
                                        TextButton(onClick = { onExportNoticePdf(n, false) }) {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("PDF শেয়ার")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                CommunitySubTab.EVENTS -> {
                    if (state.events.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Event,
                                title = "কোনো জানাজা বা মাহফিলের তথ্য নেই",
                                message = "মসজিদ কমিটি থেকে ঘোষণা যুক্ত হলে তা এখানে প্রদর্শিত হবে।"
                            )
                        }
                    } else {
                        items(state.events, key = { it.id }) { ev ->
                            val isJanaza = ev.eventType == MosqueEventType.JANAZA.name
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.cardGlass,
                                border = BorderStroke(1.dp, if (isJanaza) colors.errorText.copy(alpha = 0.35f) else GoldPrimary.copy(alpha = 0.42f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        StatusBadge(
                                            if (isJanaza) "জানাজার নামাজ" else "মাহফিল",
                                            if (isJanaza) colors.errorBg else colors.goldTintBg,
                                            if (isJanaza) colors.errorText else colors.accentGold
                                        )
                                        Text("${ev.dateText} • ${ev.timeText}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                    }
                                    Text(ev.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                    if (ev.secondaryName.isNotBlank()) {
                                        Text(
                                            if (isJanaza) "পিতার নাম: ${ev.secondaryName}" else "বক্তাবৃন্দ: ${ev.secondaryName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.bodyText
                                        )
                                    }
                                    Text("স্থান / ঠিকানা: ${ev.addressOrVenue}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                    if (ev.details.isNotBlank()) Text(ev.details, style = MaterialTheme.typography.bodySmall, color = colors.bodyText)
                                }
                            }
                        }
                    }
                }
                CommunitySubTab.CONSTRUCTION -> {
                    if (state.projects.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Construction,
                                title = "কোনো নির্মাণ প্রকল্প যুক্ত হয়নি",
                                message = "অ্যাডমিন প্যানেল থেকে প্রকল্প, বাজেট, সংগ্রহ, ব্যয় ও অগ্রগতি যুক্ত করা যাবে।"
                            )
                        }
                    } else {
                        items(state.projects, key = { it.id }) { pr ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.cardGlass,
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!pr.photoLocalPath.isNullOrBlank()) {
                                        LocalImageOrFallback(
                                            localPath = pr.photoLocalPath,
                                            contentDescription = pr.title,
                                            fallbackIcon = Icons.Rounded.Foundation,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth().height(150.dp)
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(pr.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText, modifier = Modifier.weight(1f))
                                        StatusBadge("অগ্রগতি ${BanglaUtils.toBanglaDigits(pr.progressPercent)}%", colors.emeraldTintBg, colors.accentEmerald)
                                    }
                                    if (pr.description.isNotBlank()) {
                                        Text(pr.description, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                    }
                                    LinearProgressIndicator(
                                        progress = { (pr.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(9.dp),
                                        color = colors.accentEmerald,
                                        trackColor = colors.emeraldTintBg
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("বাজেট: ${BanglaUtils.formatTakaPlain(pr.budget)}", style = MaterialTheme.typography.labelSmall, color = colors.bodyText)
                                        Text("সংগ্রহ: ${BanglaUtils.formatTakaPlain(pr.collected)}", style = MaterialTheme.typography.labelSmall, color = colors.successText)
                                        Text("ব্যয়: ${BanglaUtils.formatTakaPlain(pr.spent)}", style = MaterialTheme.typography.labelSmall, color = colors.errorText)
                                    }
                                    Text(
                                        "অবশিষ্ট তহবিল: ${BanglaUtils.formatTaka(pr.collected - pr.spent)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentGold
                                    )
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
private fun PersonDirectoryCard(
    name: String,
    badge: String,
    phone: String,
    note: String?,
    photoPath: String?,
    onCall: () -> Unit
) {
    val colors = mosqueColors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.cardGlass,
        border = BorderStroke(1.dp, colors.cardGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LocalImageOrFallback(localPath = photoPath, contentDescription = name, modifier = Modifier.size(56.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                StatusBadge(badge, colors.emeraldTintBg, colors.accentEmerald)
                Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                if (phone.isNotBlank()) {
                    Text(BanglaUtils.toBanglaDigits(phone), style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
                if (!note.isNullOrBlank()) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }
            if (phone.isNotBlank()) {
                IconButton(onClick = onCall) {
                    Icon(Icons.Rounded.Call, contentDescription = "কল করুন", tint = colors.accentEmerald)
                }
            }
        }
    }
}
