package com.example.ui.screens.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.MosqueUiState
import com.example.ui.MosqueViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalImageOrFallback
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import com.example.util.MediaStorageHelper
import kotlinx.coroutines.launch

@Composable
fun NoticesAndEventsAdminScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = mosqueColors
    val role = state.adminSession.role ?: return
    var tab by remember { mutableIntStateOf(0) } // 0: Notice, 1: Janaza, 2: Mahfil
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (role.canPublishNotice) {
                ExtendedFloatingActionButton(
                    onClick = { showAdd = true },
                    containerColor = colors.accentEmerald,
                    contentColor = if (colors.isDark) Color(0xFF042619) else Color.White,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(when (tab) { 0 -> "নতুন নোটিশ"; 1 -> "জানাজা ঘোষণা"; else -> "মাহফিল ঘোষণা" }, fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("নোটিশ", color = if (tab == 0) colors.accentEmerald else colors.bodyText) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("জানাজা", color = if (tab == 1) colors.accentEmerald else colors.bodyText) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text("মাহফিল", color = if (tab == 2) colors.accentEmerald else colors.bodyText) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(1f)
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                if (tab == 0) {
                    if (state.notices.isEmpty()) item { EmptyStateCard(Icons.Rounded.Campaign, "কোনো নোটিশ নেই", "নতুন নোটিশ প্রকাশ করলে Public Section-এ সাথে সাথে দেখাবে।") }
                    items(state.notices, key = { it.id }) { n ->
                        GlassCard(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.cardGlass,
                            borderColor = colors.cardGlassBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    StatusBadge(n.category, colors.emeraldTintBg, colors.accentEmerald)
                                    Text(n.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                    Text("${n.dateText} • ${n.timeText}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                }
                                IconButton(onClick = { vm.exportNoticePdf(context, n, print = true) }) {
                                    Icon(Icons.Rounded.Print, contentDescription = "নোটিশ প্রিন্ট", tint = colors.accentEmerald)
                                }
                                IconButton(onClick = { vm.exportNoticePdf(context, n, print = false) }) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "নোটিশ PDF শেয়ার", tint = colors.accentGold)
                                }
                                if (role.canPublishNotice) {
                                    IconButton(onClick = { vm.deleteNotice(n) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", tint = colors.errorText)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val eventType = if (tab == 1) MosqueEventType.JANAZA.name else MosqueEventType.MAHFIL.name
                    val list = state.events.filter { it.eventType == eventType }
                    if (list.isEmpty()) item { EmptyStateCard(Icons.Rounded.Event, "কোনো ঘোষণা নেই", "নতুন ${if (tab == 1) "জানাজা" else "মাহফিল"} ঘোষণা যুক্ত করুন।") }
                    items(list, key = { it.id }) { ev ->
                        GlassCard(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.cardGlass,
                            borderColor = colors.cardGlassBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                    Text("${ev.addressOrVenue} • ${ev.dateText} ${ev.timeText}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                }
                                if (role.canPublishNotice) {
                                    IconButton(onClick = { vm.deleteEvent(ev) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", tint = colors.errorText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var secondary by remember { mutableStateOf("") }
        var descOrVenue by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(BanglaUtils.formatShortDateBn()) }
        var timeText by remember { mutableStateOf(BanglaUtils.formatTime24hToBn("14:00")) }
        var cat by remember { mutableStateOf(MosqueConstants.NOTICE_CATEGORIES.first()) }
        var posterPath by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { posterPath = MediaStorageHelper.copyUriToPrivateMedia(context, uri, "poster") }
        }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text(when (tab) { 0 -> "নতুন নোটিশ প্রকাশ"; 1 -> "জানাজার তথ্য যুক্ত"; else -> "মাহফিলের তথ্য যুক্ত" }, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(when (tab) { 0 -> "শিরোনাম *"; 1 -> "মৃত ব্যক্তির নাম *"; else -> "মাহফিলের নাম *" }) })
                    if (tab == 0) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MosqueConstants.NOTICE_CATEGORIES.forEach { c -> FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) }) }
                        }
                        OutlinedTextField(value = descOrVenue, onValueChange = { descOrVenue = it }, label = { Text("বিস্তারিত বিবরণ *") }, minLines = 2)
                    } else {
                        OutlinedTextField(value = secondary, onValueChange = { secondary = it }, label = { Text(if (tab == 1) "পিতার নাম" else "বক্তাদের নাম") })
                        OutlinedTextField(value = descOrVenue, onValueChange = { descOrVenue = it }, label = { Text("স্থান / ঠিকানা *") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("তারিখ") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = timeText, onValueChange = { timeText = it }, label = { Text("সময়") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (posterPath == null) "পোস্টার / ছবি যুক্ত" else "পোস্টার সংযুক্ত")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && descOrVenue.isNotBlank()) {
                        if (tab == 0) vm.saveNotice(NoticeEntity("", title, descOrVenue, cat, dateText, timeText, posterPath, ""))
                        else vm.saveEvent(MosqueEventEntity("", if (tab == 1) "JANAZA" else "MAHFIL", title, secondary, descOrVenue, dateText, timeText, "", posterPath, ""))
                        showAdd = false
                    }
                }) { Text("প্রকাশ করুন") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }
}

@Composable
fun ConstructionAdminScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = mosqueColors
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = colors.accentEmerald,
                contentColor = if (colors.isDark) Color(0xFF042619) else Color.White,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("নতুন প্রকল্প", fontWeight = FontWeight.Bold) }
            )
        }
    ) { inner ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(inner).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.projects.isEmpty()) item { EmptyStateCard(Icons.Rounded.Construction, "কোনো নির্মাণ প্রকল্প নেই", "বাজেট, সংগ্রহ, ব্যয় ও অগ্রগতি ট্র্যাক করতে প্রকল্প যুক্ত করুন।") }
            items(state.projects, key = { it.id }) { pr ->
                var progress by remember(pr.id, pr.progressPercent) { mutableFloatStateOf(pr.progressPercent.toFloat()) }
                GlassCard(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = colors.cardGlass,
                    borderColor = colors.cardGlassBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(pr.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                        Text(pr.description, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        Text(
                            "বাজেট: ${BanglaUtils.formatTakaPlain(pr.budget)} • সংগ্রহ: ${BanglaUtils.formatTakaPlain(pr.collected)} • ব্যয়: ${BanglaUtils.formatTakaPlain(pr.spent)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.bodyText
                        )
                        Text(
                            "অগ্রগতি: ${BanglaUtils.toBanglaDigits(progress.toInt())}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentEmerald
                        )
                        Slider(
                            value = progress,
                            onValueChange = { progress = it },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accentEmerald,
                                activeTrackColor = colors.accentEmerald
                            )
                        )
                        Button(
                            onClick = { vm.saveProject(pr.copy(progressPercent = progress.toInt())) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentEmerald,
                                contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                            ),
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("অগ্রগতি সেভ", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var budgetStr by remember { mutableStateOf("") }
        var photoPath by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { photoPath = MediaStorageHelper.copyUriToPrivateMedia(context, uri, "project") }
        }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("নতুন নির্মাণ প্রকল্প", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("প্রকল্পের নাম *") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("বিবরণ") }, minLines = 2)
                    OutlinedTextField(value = budgetStr, onValueChange = { budgetStr = it }, label = { Text("মোট বাজেট (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoPath == null) "নির্মাণকাজের ছবি যুক্ত" else "ছবি সংযুক্ত")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        vm.saveProject(ConstructionProjectEntity("", title, desc, budgetStr.toDoubleOrNull() ?: 0.0, 0.0, 0.0, 0, photoPath))
                        showAdd = false
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }
}

@Composable
fun SignaturesAdminScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = mosqueColors
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = colors.accentEmerald,
                contentColor = if (colors.isDark) Color(0xFF042619) else Color.White,
                icon = { Icon(Icons.Rounded.Draw, contentDescription = null) },
                text = { Text("স্বাক্ষর যুক্ত করুন", fontWeight = FontWeight.Bold) }
            )
        }
    ) { inner ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(inner).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.signatures.isEmpty()) item { EmptyStateCard(Icons.Rounded.Draw, "কোনো স্বাক্ষর সংযুক্ত হয়নি", "সাধারণ রসিদ, নির্মাণ রসিদ ও ব্যয়ের ভাউচারে স্বয়ংক্রিয়ভাবে বসাতে স্বাক্ষরের ছবি আপলোড করুন।") }
            items(state.signatures, key = { it.id }) { sig ->
                val docLabel = MosqueConstants.SIGNATURE_DOCUMENT_TYPES.firstOrNull { it.first == sig.assignedDocType }?.second ?: sig.assignedDocType
                GlassCard(
                    shape = RoundedCornerShape(16.dp),
                    containerColor = colors.cardGlass,
                    borderColor = colors.cardGlassBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(sig.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                Text("${sig.ownerName} (${sig.designation})", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                StatusBadge("$docLabel • ${if (sig.roleSlot == "RECEIVER") "গ্রহণকারী" else "অনুমোদিত"}", colors.goldTintBg, colors.accentGold)
                            }
                            IconButton(onClick = { vm.deleteSignature(sig) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", tint = colors.errorText)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, colors.cardGlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LocalImageOrFallback(sig.localPath, sig.label, fallbackIcon = Icons.Rounded.Draw, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().height(80.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var label by remember { mutableStateOf("") }
        var owner by remember { mutableStateOf("") }
        var desig by remember { mutableStateOf("") }
        var docType by remember { mutableStateOf(MosqueConstants.SIGNATURE_DOCUMENT_TYPES.first().first) }
        var slot by remember { mutableStateOf("AUTHORIZED") }
        var path by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { path = MediaStorageHelper.copyUriToPrivateMedia(context, uri, "signature") }
        }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("নতুন স্বাক্ষর যুক্ত করুন", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("স্বাক্ষরের শিরোনাম *") })
                    OutlinedTextField(value = owner, onValueChange = { owner = it }, label = { Text("ব্যক্তির নাম *") })
                    OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("পদবি") })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MosqueConstants.SIGNATURE_DOCUMENT_TYPES.forEach { (k, v) -> FilterChip(selected = docType == k, onClick = { docType = k }, label = { Text(v) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = slot == "RECEIVER", onClick = { slot = "RECEIVER" }, label = { Text("গ্রহণকারী") })
                        FilterChip(selected = slot == "AUTHORIZED", onClick = { slot = "AUTHORIZED" }, label = { Text("অনুমোদিত") })
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (path == null) "স্বাক্ষরের ছবি নির্বাচন করুন *" else "স্বাক্ষরের ছবি নির্বাচিত")
                    }
                }
            },
            confirmButton = {
                Button(enabled = label.isNotBlank() && owner.isNotBlank() && path != null, onClick = {
                    vm.saveSignature(SignatureAssetEntity("", label, owner, desig, path!!, docType, slot))
                    showAdd = false
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }
}

@Composable
fun AdminsAndAuditScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val colors = mosqueColors
    val role = state.adminSession.role ?: return
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (tab == 0 && role.canManageAdmins) {
                ExtendedFloatingActionButton(
                    onClick = { showAdd = true },
                    containerColor = colors.accentEmerald,
                    contentColor = if (colors.isDark) Color(0xFF042619) else Color.White,
                    icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                    text = { Text("নতুন অ্যাডমিন", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("অ্যাডমিন অ্যাকাউন্ট", color = if (tab == 0) colors.accentEmerald else colors.bodyText, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("অডিট লগ (${BanglaUtils.toBanglaDigits(state.auditLogs.size)})", color = if (tab == 1) colors.accentEmerald else colors.bodyText, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(1f)
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                if (tab == 0) {
                    items(state.admins, key = { it.id }) { adm ->
                        val r = AdminRole.fromRaw(adm.role)
                        GlassCard(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.cardGlass,
                            borderColor = colors.cardGlassBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(adm.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                    Text("${r?.labelBn ?: adm.role} • ${adm.designation}", style = MaterialTheme.typography.bodySmall, color = colors.accentEmerald)
                                    Text(adm.email, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                }
                                if (role.canManageAdmins && adm.email != MosqueConstants.MAIN_ADMIN_EMAIL) {
                                    Switch(checked = adm.active, onCheckedChange = { vm.saveAdminAccount(adm.copy(active = it)) })
                                } else {
                                    StatusBadge(
                                        if (adm.active) "সক্রিয়" else "নিষ্ক্রিয়",
                                        if (adm.active) colors.successBg else colors.errorBg,
                                        if (adm.active) colors.successText else colors.errorText
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (state.auditLogs.isEmpty()) item { EmptyStateCard(Icons.Rounded.History, "কোনো লগ নেই", "প্রতিটি অ্যাডমিন কার্যক্রম এখানে স্বয়ংক্রিয়ভাবে সংরক্ষিত হবে।") }
                    items(state.auditLogs, key = { it.id }) { log ->
                        GlassCard(
                            shape = RoundedCornerShape(14.dp),
                            containerColor = colors.cardGlass,
                            borderColor = colors.cardGlassBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.action, style = MaterialTheme.typography.labelLarge, color = colors.accentEmerald)
                                    Text(BanglaUtils.formatShortDateBn(log.epochMillis), style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = colors.bodyText)
                                Text("সম্পাদনকারী: ${log.actorName} (${log.actorRole})", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var uid by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(AdminRole.CASHIER) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("নতুন অ্যাডমিন অ্যাকাউন্ট", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") })
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google ইমেইল *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Firebase UID (ঐচ্ছিক, Sync-এর জন্য)") })
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AdminRole.PRESIDENT, AdminRole.SECRETARY, AdminRole.CASHIER).forEach { r ->
                            FilterChip(selected = selectedRole == r, onClick = { selectedRole = r }, label = { Text(r.labelBn) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && email.contains("@")) {
                        vm.saveAdminAccount(AdminAccountEntity("", uid.trim(), email, name, selectedRole.designationBn, selectedRole.name, true))
                        showAdd = false
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }
}

@Composable
fun SettingsAndBackupScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = mosqueColors
    val role = state.adminSession.role ?: return
    var showRestoreConfirm by remember { mutableStateOf<Uri?>(null) }

    var name by remember(state.profile) { mutableStateOf(state.profile.name) }
    var address by remember(state.profile) { mutableStateOf(state.profile.address) }
    var rebuilt by remember(state.profile) { mutableStateOf(state.profile.rebuiltYear) }
    var phone by remember(state.profile) { mutableStateOf(state.profile.contactPhone) }
    var email by remember(state.profile) { mutableStateOf(state.profile.contactEmail) }
    var mapsUrl by remember(state.profile) { mutableStateOf(state.profile.mapsUrl) }
    var logoPath by remember(state.profile) { mutableStateOf(state.profile.logoLocalPath) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { logoPath = MediaStorageHelper.copyUriToPrivateMedia(context, uri, "mosque_logo") }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) showRestoreConfirm = uri
    }

    LazyColumn(modifier = modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.cardGlass,
                borderColor = colors.cardGlassBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("মসজিদের তথ্য ও লোগো", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("মসজিদের নাম") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rebuilt, onValueChange = { rebuilt = it }, label = { Text("পুনর্নির্মাণের সাল") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("যোগাযোগের মোবাইল নম্বর") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("ইমেইল (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mapsUrl, onValueChange = { mapsUrl = it }, label = { Text("Google Maps URL") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            border = BorderStroke(1.dp, colors.cardGlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("লোগো আপলোড") }
                        Button(
                            onClick = { vm.saveProfile(name, address, rebuilt, phone, email, mapsUrl, logoPath) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentEmerald,
                                contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("তথ্য সংরক্ষণ", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        item {
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.emeraldMistBg,
                borderColor = colors.accentEmerald.copy(alpha = 0.28f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Online Sync ও ব্যাকআপ / রিস্টোর", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald)
                    Text(
                        "অপেক্ষমাণ রেকর্ড: ${BanglaUtils.toBanglaDigits(state.pendingSyncCount)} টি • সর্বশেষ সিঙ্ক: ${if (state.lastSyncMillis > 0) BanglaUtils.formatShortDateBn(state.lastSyncMillis) else "এখনো হয়নি"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.bodyText
                    )
                    Button(
                        onClick = { vm.syncNow() },
                        enabled = !state.isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentEmerald,
                            contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isSyncing) "সিঙ্ক চলছে..." else "এখনই Firebase Sync / Retry", fontWeight = FontWeight.Bold)
                    }
                    if (role.canManageBackup) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.exportJsonBackup(context) },
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("JSON ব্যাকআপ") }
                            OutlinedButton(
                                onClick = { restorePicker.launch(arrayOf("application/json", "*/*")) },
                                border = BorderStroke(1.dp, colors.cardGlassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("JSON রিস্টোর") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.exportFinanceCsv(context) },
                            border = BorderStroke(1.dp, colors.cardGlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Excel CSV") }
                        OutlinedButton(
                            onClick = { vm.exportFinancialPdf(context, print = false) },
                            border = BorderStroke(1.dp, colors.cardGlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("PDF রিপোর্ট") }
                    }
                }
            }
        }
        item {
            var currentPw by remember { mutableStateOf("") }
            var newUid by remember(state.localAdminUserId) { mutableStateOf(state.localAdminUserId) }
            var newPw by remember { mutableStateOf("") }
            var confirmPw by remember { mutableStateOf("") }
            var credFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.cardGlass,
                borderColor = colors.cardGlassBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("শেয়ার্ড অ্যাডমিন আইডি ও পাসওয়ার্ড", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                    Text(
                        "সভাপতি, সেক্রেটারি, ক্যাশিয়ার ও আপনি একই আইডি ও পাসওয়ার্ড ব্যবহার করে লগইন করতে পারবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    if (state.localAdminConfigured) {
                        OutlinedTextField(
                            value = currentPw,
                            onValueChange = { currentPw = it; credFeedback = null },
                            label = { Text("বর্তমান পাসওয়ার্ড") },
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = newUid,
                        onValueChange = { newUid = it; credFeedback = null },
                        label = { Text("ইউজার আইডি") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it; credFeedback = null },
                        label = { Text("নতুন পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it; credFeedback = null },
                        label = { Text("নতুন পাসওয়ার্ড পুনরায়") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    credFeedback?.let { (ok, msg) ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = if (ok) colors.successText else colors.errorText)
                    }
                    Button(
                        onClick = {
                            vm.updateLocalAdminCredentials(currentPw, newUid, newPw, confirmPw) { ok, msg ->
                                credFeedback = ok to msg
                                if (ok) {
                                    currentPw = ""
                                    newPw = ""
                                    confirmPw = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentEmerald,
                            contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.localAdminConfigured) "আইডি ও পাসওয়ার্ড আপডেট করুন" else "আইডি ও পাসওয়ার্ড সেট করুন", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    showRestoreConfirm?.let { uri ->
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = null },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("ব্যাকআপ রিস্টোর নিশ্চিতকরণ", fontWeight = FontWeight.Bold) },
            text = { Text("রিস্টোর করার সময় প্রতিটি রেকর্ড তার ইউনিক ID অনুযায়ী নিরাপদে যুক্ত বা হালনাগাদ হবে যাতে কোনো Duplicate তৈরি না হয়। আপনি কি এগিয়ে যেতে চান?", color = colors.bodyText) },
            confirmButton = {
                Button(onClick = { vm.restoreJsonBackup(context, uri); showRestoreConfirm = null }) { Text("রিস্টোর শুরু করুন") }
            },
            dismissButton = { TextButton(onClick = { showRestoreConfirm = null }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }
}
