package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.PrayerTimeEntity
import com.example.ui.MosqueUiState
import com.example.ui.components.IslamicSectionHeader
import com.example.ui.components.MosqueWatermarkBackground
import com.example.ui.components.StatusBadge
import com.example.ui.components.computeNextPrayer
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import java.util.Calendar

@Composable
fun PrayerScheduleScreen(
    state: MosqueUiState,
    onToggleNotification: (PrayerTimeEntity, Boolean, Boolean) -> Unit,
    onAdminEditTime: (PrayerTimeEntity, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMonthly by remember { mutableStateOf(false) }
    var editingPrayer by remember { mutableStateOf<PrayerTimeEntity?>(null) }
    var pendingToggle by remember { mutableStateOf<Triple<PrayerTimeEntity, Boolean, Boolean>?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            pendingToggle?.let { (p, isAzan, enabled) -> onToggleNotification(p, isAzan, enabled) }
        }
        pendingToggle = null
    }

    fun requestToggle(prayer: PrayerTimeEntity, isAzan: Boolean, enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingToggle = Triple(prayer, isAzan, enabled)
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleNotification(prayer, isAzan, enabled)
        }
    }

    val nextPrayer = remember(state.prayerTimes, state.nowMillis) { computeNextPrayer(state.prayerTimes, state.nowMillis) }
    val canEdit = state.adminSession.role?.canPublishNotice == true

    MosqueWatermarkBackground(modifier = modifier.fillMaxSize(), alpha = 0.055f) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.statusBarsPadding())
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = EmeraldDeep
            ) {
                Box(
                    modifier = Modifier.background(Brush.linearGradient(listOf(EmeraldDeep, EmeraldRich))).padding(18.dp)
                ) {
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("নামাজের সময়সূচি", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            StatusBadge(BanglaUtils.formatHijriDateBn(state.nowMillis), GoldPrimary, Color.White)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${BanglaUtils.formatBanglaDate(state.nowMillis)} • ${BanglaUtils.formatEnglishDateBn(state.nowMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Surface(shape = RoundedCornerShape(14.dp), color = Color.White.copy(alpha = 0.14f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("পরবর্তী জামাত", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                    Text("${nextPrayer.prayerNameBn} — ${nextPrayer.jamaatTimeFormatted}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = GoldBright)
                                }
                                Text(BanglaUtils.formatCountdownBn(nextPrayer.remainingSeconds), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showMonthly,
                    onClick = { showMonthly = false },
                    label = { Text("দৈনিক সময়সূচি") },
                    leadingIcon = { Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = showMonthly,
                    onClick = { showMonthly = true },
                    label = { Text("মাসিক সময়সূচি") },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!showMonthly) {
            items(state.prayerTimes, key = { it.prayerKey }) { prayer ->
                val isNext = prayer.nameBn == nextPrayer.prayerNameBn
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isNext) EmeraldMist else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (isNext) 1.5.dp else 1.dp, if (isNext) EmeraldDeep else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(if (isNext) EmeraldDeep else MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        when (prayer.prayerKey) {
                                            "FAJR" -> Icons.Rounded.WbTwilight
                                            "DHUHR", "JUMUAH" -> Icons.Rounded.WbSunny
                                            "ASR" -> Icons.Rounded.LightMode
                                            "MAGHRIB" -> Icons.Rounded.NightsStay
                                            else -> Icons.Rounded.Bedtime
                                        },
                                        contentDescription = null,
                                        tint = if (isNext) GoldBright else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(prayer.nameBn, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    if (isNext) Text("পরবর্তী ওয়াক্ত", style = MaterialTheme.typography.labelSmall, color = EmeraldDeep)
                                }
                            }
                            if (canEdit) {
                                IconButton(onClick = { editingPrayer = prayer }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "সময় পরিবর্তন করুন", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("আজান", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(BanglaUtils.formatTime24hToBn(prayer.azanTime), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                    IconButton(onClick = { requestToggle(prayer, true, !prayer.azanNotifEnabled) }) {
                                        Icon(
                                            if (prayer.azanNotifEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                            contentDescription = "আজান অ্যালার্ট",
                                            tint = if (prayer.azanNotifEnabled) EmeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = GoldSoft.copy(alpha = 0.55f)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("জামাত", style = MaterialTheme.typography.labelSmall, color = GoldDeep)
                                        Text(BanglaUtils.formatTime24hToBn(prayer.jamaatTime), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldInk)
                                    }
                                    IconButton(onClick = { requestToggle(prayer, false, !prayer.jamaatNotifEnabled) }) {
                                        Icon(
                                            if (prayer.jamaatNotifEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                            contentDescription = "জামাত অ্যালার্ট",
                                            tint = if (prayer.jamaatNotifEnabled) GoldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                IslamicSectionHeader(title = "চলতি মাসের নামাজের ক্যালেন্ডার", icon = Icons.Rounded.DateRange)
            }
            val cal = BanglaUtils.currentCalendarBD(state.nowMillis)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val today = cal.get(Calendar.DAY_OF_MONTH)
            val dailyMap = state.prayerTimes.associateBy { it.prayerKey }
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("তারিখ", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.9f))
                        Text("ফজর", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text("যোহর", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text("আসর", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text("মাগরিব", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text("এশা", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                    }
                }
            }
            items((1..daysInMonth).toList()) { day ->
                val isToday = day == today
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isToday) GoldSoft else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (isToday) 1.dp else 0.5.dp, if (isToday) GoldPrimary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(BanglaUtils.toBanglaDigits(day), style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal), modifier = Modifier.weight(0.9f))
                        Text(BanglaUtils.toBanglaDigits(dailyMap["FAJR"]?.jamaatTime ?: "05:40"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(BanglaUtils.toBanglaDigits(dailyMap["DHUHR"]?.jamaatTime ?: "13:15"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(BanglaUtils.toBanglaDigits(dailyMap["ASR"]?.jamaatTime ?: "16:15"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(BanglaUtils.toBanglaDigits(dailyMap["MAGHRIB"]?.jamaatTime ?: "17:25"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(BanglaUtils.toBanglaDigits(dailyMap["ISHA"]?.jamaatTime ?: "19:30"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    }

    editingPrayer?.let { prayer ->
        var azan by remember(prayer) { mutableStateOf(prayer.azanTime) }
        var jamaat by remember(prayer) { mutableStateOf(prayer.jamaatTime) }
        AlertDialog(
            onDismissRequest = { editingPrayer = null },
            title = { Text("${prayer.nameBn}-এর সময় পরিবর্তন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("২৪ ঘণ্টার ফরম্যাটে লিখুন (যেমন 05:15, 13:15, 17:25)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = azan, onValueChange = { azan = it }, label = { Text("আজানের সময় (HH:mm)") }, singleLine = true)
                    OutlinedTextField(value = jamaat, onValueChange = { jamaat = it }, label = { Text("জামাতের সময় (HH:mm)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAdminEditTime(prayer, azan, jamaat)
                    editingPrayer = null
                }) { Text("সংরক্ষণ করুন") }
            },
            dismissButton = {
                TextButton(onClick = { editingPrayer = null }) { Text("বাতিল") }
            }
        )
    }
}
