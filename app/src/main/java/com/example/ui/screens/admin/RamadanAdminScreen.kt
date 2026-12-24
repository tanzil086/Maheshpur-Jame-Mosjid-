package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RamadanDaySchedule
import com.example.data.model.normalizeHhMm
import com.example.ui.MosqueUiState
import com.example.ui.MosqueViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.mosqueColors
import com.example.util.BanglaUtils

@Composable
fun RamadanAdminScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val colors = mosqueColors
    val config = state.ramadanSchedule

    var title by remember(config.titleBn, config.updatedAtMillis) { mutableStateOf(config.titleBn) }
    var subtitle by remember(config.subtitleBn, config.updatedAtMillis) { mutableStateOf(config.subtitleBn) }
    var notice by remember(config.noticeBn, config.updatedAtMillis) { mutableStateOf(config.noticeBn) }
    var activeDay by remember(config.activeDay, config.updatedAtMillis) { mutableIntStateOf(config.activeDay) }

    var editingDay by remember { mutableStateOf<RamadanDaySchedule?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & General Settings Card
            item {
                GlassCard(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = colors.cardGlass,
                    borderColor = colors.cardGlassBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = colors.accentGold)
                            Text(
                                "রোজার সাধারণ তথ্য আপডেট",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.titleText
                            )
                        }
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("শিরোনাম (যেমন: পবিত্র রোজা ও ইফতার ১৪৪৭)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = subtitle,
                            onValueChange = { subtitle = it },
                            label = { Text("অঞ্চল / উপ-শিরোনাম") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notice,
                            onValueChange = { notice = it },
                            label = { Text("বিশেষ ঘোষণা / মন্তব্য") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Active Ramadan day stepper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "সক্রিয় রোজার দিন: ${BanglaUtils.toBanglaDigits(activeDay)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.titleText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalIconButton(
                                    onClick = { if (activeDay > 1) activeDay-- },
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = colors.emeraldTintBg,
                                        contentColor = colors.accentEmerald
                                    )
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "আগের দিন")
                                }
                                Text(
                                    BanglaUtils.toBanglaDigits(activeDay.toString().padStart(2, '0')),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accentGold
                                )
                                FilledTonalIconButton(
                                    onClick = { if (activeDay < 30) activeDay++ },
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = colors.emeraldTintBg,
                                        contentColor = colors.accentEmerald
                                    )
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "পরের দিন")
                                }
                            }
                        }
                        Button(
                            onClick = { vm.saveRamadanConfig(title, subtitle, notice, activeDay) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentEmerald,
                                contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ramadan_save_header_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("তথ্য সংরক্ষণ করুন", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Bulk minute-shift controls
            item {
                GlassCard(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = colors.emeraldMistBg,
                    borderColor = colors.accentEmerald.copy(alpha = 0.28f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "সব দিনের সময় একসাথে সমন্বয় করুন",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentEmerald
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.shiftRamadanTimes(sehriDeltaMin = -1, iftarDeltaMin = 0) },
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("সেহরি -১ মি.", maxLines = 1) }
                            OutlinedButton(
                                onClick = { vm.shiftRamadanTimes(sehriDeltaMin = 1, iftarDeltaMin = 0) },
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("সেহরি +১ মি.", maxLines = 1) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.shiftRamadanTimes(sehriDeltaMin = 0, iftarDeltaMin = -1) },
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentGold),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("ইফতার -১ মি.", maxLines = 1) }
                            OutlinedButton(
                                onClick = { vm.shiftRamadanTimes(sehriDeltaMin = 0, iftarDeltaMin = 1) },
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accentGold),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("ইফতার +১ মি.", maxLines = 1) }
                        }
                        TextButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = colors.errorText, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ডিফল্ট সময়সূচি রিসেট", color = colors.errorText)
                        }
                    }
                }
            }

            item {
                Text(
                    "দিনভিত্তিক সময়সূচি (যেকোনো দিনে ট্যাপ করে এডিট করুন)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.titleText
                )
            }

            items(config.days, key = { it.dayNumber }) { day ->
                val isActive = day.dayNumber == config.activeDay
                GlassCard(
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (isActive) colors.emeraldMistBg else colors.cardGlass,
                    borderColor = if (isActive) colors.accentEmerald else colors.cardGlassBorder,
                    onClick = { editingDay = day },
                    modifier = Modifier.fillMaxWidth().testTag("ramadan_admin_day_${day.dayNumber}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isActive) colors.accentEmerald else colors.emeraldTintBg,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    BanglaUtils.toBanglaDigits(day.dayNumber.toString().padStart(2, '0')),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isActive) (if (colors.isDark) Color(0xFF042619) else Color.White) else colors.accentEmerald
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${day.dateLabelBn} (${day.dayNameBn})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.titleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isActive) StatusBadge("সক্রিয়", colors.goldTintBg, colors.accentGold)
                            }
                            Text(
                                "সেহরি: ${BanglaUtils.formatTime24hToBn(day.sehriEnd24h)} • ফজর: ${BanglaUtils.formatTime24hToBn(day.fajrAzan24h)} • ইফতার: ${BanglaUtils.formatTime24hToBn(day.iftar24h)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা", tint = colors.accentEmerald, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    editingDay?.let { target ->
        var dateLabel by remember(target) { mutableStateOf(target.dateLabelBn) }
        var dayName by remember(target) { mutableStateOf(target.dayNameBn) }
        var sehri by remember(target) { mutableStateOf(target.sehriEnd24h) }
        var fajr by remember(target) { mutableStateOf(target.fajrAzan24h) }
        var iftar by remember(target) { mutableStateOf(target.iftar24h) }

        AlertDialog(
            onDismissRequest = { editingDay = null },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = {
                Text(
                    "রোজা দিন ${BanglaUtils.toBanglaDigits(target.dayNumber)} সম্পাদনা",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dateLabel,
                            onValueChange = { dateLabel = it },
                            label = { Text("তারিখ") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = dayName,
                            onValueChange = { dayName = it },
                            label = { Text("বার") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Text(
                        "সময় ২৪-ঘণ্টা ফরম্যাটে লিখুন (যেমন: 05:08 বা 18:04)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                    OutlinedTextField(
                        value = sehri,
                        onValueChange = { sehri = it },
                        label = { Text("সেহরির শেষ সময় (HH:mm)") },
                        supportingText = {
                            Text("প্রদর্শন: ${BanglaUtils.formatTime24hToBn(normalizeHhMm(sehri, target.sehriEnd24h))}", color = colors.accentEmerald)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fajr,
                        onValueChange = { fajr = it },
                        label = { Text("ফজর আজান (HH:mm)") },
                        supportingText = {
                            Text("প্রদর্শন: ${BanglaUtils.formatTime24hToBn(normalizeHhMm(fajr, target.fajrAzan24h))}", color = colors.accentEmerald)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = iftar,
                        onValueChange = { iftar = it },
                        label = { Text("ইফতারের সময় (HH:mm)") },
                        supportingText = {
                            Text("প্রদর্শন: ${BanglaUtils.formatTime24hToBn(normalizeHhMm(iftar, target.iftar24h))}", color = colors.accentGold)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = {
                            vm.setActiveRamadanDay(target.dayNumber)
                            activeDay = target.dayNumber
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, tint = colors.accentGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("এই দিনটিকে আজকের সক্রিয় দিন করুন", color = colors.accentGold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.updateRamadanDay(
                            target.copy(
                                dateLabelBn = dateLabel.trim().ifBlank { target.dateLabelBn },
                                dayNameBn = dayName.trim(),
                                sehriEnd24h = sehri,
                                fajrAzan24h = fajr,
                                iftar24h = iftar
                            )
                        )
                        editingDay = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentEmerald,
                        contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                    )
                ) { Text("আপডেট", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingDay = null }) {
                    Text("বাতিল", color = colors.mutedText)
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("সময়সূচি রিসেট নিশ্চিতকরণ", fontWeight = FontWeight.Bold) },
            text = { Text("সকল ৩০ দিনের সেহরি ও ইফতারের সময় ডিফল্ট আনুমানিক সময়সূচিতে ফিরে যাবে। আপনি কি নিশ্চিত?") },
            confirmButton = {
                Button(
                    onClick = { vm.resetRamadanSchedule(); showResetConfirm = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.errorText,
                        contentColor = if (colors.isDark) Color(0xFF410002) else Color.White
                    )
                ) { Text("রিসেট করুন") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("বাতিল", color = colors.mutedText) }
            }
        )
    }
}
