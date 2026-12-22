package com.example.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.*
import com.example.ui.MosqueUiState
import com.example.ui.MosqueViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalImageOrFallback
import com.example.ui.components.OfficialReceiptPreviewCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import com.example.util.CsvExcelHelper
import com.example.util.ImportMusalliRow
import com.example.util.MediaStorageHelper
import com.example.util.SpreadsheetParseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MusalliAdminScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val role = state.adminSession.role ?: return
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MusalliEntity?>(null) }
    var selectedProfile by remember { mutableStateOf<MusalliEntity?>(null) }
    var profileReceiptDonation by remember { mutableStateOf<DonationEntity?>(null) }
    var profileAddDonationTarget by remember { mutableStateOf<MusalliEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var previewRows by remember { mutableStateOf<List<ImportMusalliRow>?>(null) }
    var previewSourceLabel by remember { mutableStateOf("") }
    var editingPreviewIndex by remember { mutableStateOf<Int?>(null) }
    var isImportingFile by remember { mutableStateOf(false) }
    var waitingForNewProfileReceipt by remember { mutableStateOf(false) }

    LaunchedEffect(state.lastCreatedDonation) {
        val created = state.lastCreatedDonation
        if (waitingForNewProfileReceipt && created != null) {
            profileReceiptDonation = created
            waitingForNewProfileReceipt = false
        }
    }

    val spreadsheetPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isImportingFile = true
                val existingPhones = state.musallis.map { BanglaUtils.normalizePhone(it.phone) }.toSet()
                val result = withContext(Dispatchers.IO) {
                    CsvExcelHelper.parseSpreadsheetMusallis(context, uri, existingPhones)
                }
                isImportingFile = false
                when (result) {
                    is SpreadsheetParseResult.Success -> {
                        previewRows = result.rows
                        previewSourceLabel = result.fileTypeLabel
                        if (result.rows.isEmpty()) {
                            vm.showMessage("ফাইলে কোনো মুসল্লি তথ্য পাওয়া যায়নি।")
                        }
                    }
                    is SpreadsheetParseResult.Error -> {
                        vm.showMessage(result.messageBn)
                    }
                }
            }
        }
    }

    val filtered = remember(state.musallis, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) state.musallis
        else state.musallis.filter { it.name.lowercase().contains(q) || it.phone.contains(q) || it.address.lowercase().contains(q) }
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (role.canManagePeople) {
                ExtendedFloatingActionButton(
                    onClick = { showAdd = true },
                    icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                    text = { Text("মুসল্লি যুক্ত") }
                )
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("নাম বা মোবাইল নম্বর দিয়ে খুঁজুন...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (role.canManagePeople) {
                    OutlinedButton(
                        enabled = !isImportingFile,
                        onClick = {
                            spreadsheetPicker.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-excel",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/tab-separated-values",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.weight(1.35f).testTag("musalli_import_excel_button")
                    ) {
                        if (isImportingFile) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Excel/CSV", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { vm.exportMusalliXlsx(context) },
                    modifier = Modifier.weight(1f).testTag("musalli_export_xlsx_button")
                ) {
                    Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("XLSX", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { vm.exportMusalliPdf(context) },
                    modifier = Modifier.weight(1f).testTag("musalli_export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "মোট মুসল্লি: ${BanglaUtils.toBanglaDigits(filtered.size)} জন • নামের উপর ট্যাপ করলে প্রোফাইল ও দানের রসিদ দেখা যাবে",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.ContactPage,
                    title = "কোনো মুসল্লি তথ্য নেই",
                    message = "সরাসরি যুক্ত করুন অথবা Excel (.xlsx) / CSV (UTF-8) ফাইল দিয়ে Bulk Import করুন।"
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                    items(filtered, key = { it.id }) { m ->
                        val matchingDonations = remember(state.donations, m.phone, m.name) {
                            matchMusalliDonations(state.donations, m)
                        }
                        val totalDonated = remember(matchingDonations) {
                            matchingDonations
                                .filter { it.receiptStatus != ReceiptStatus.CANCELLED.name }
                                .sumOf { it.amount }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedProfile = m }
                                .testTag("musalli_row_${m.id}")
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = EmeraldMist,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = EmeraldDeep,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        m.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (m.fatherName.isNotBlank()) {
                                        Text("পিতা: ${m.fatherName}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        "${m.address.ifBlank { "ঠিকানা উল্লেখ নেই" }} • ${BanglaUtils.toBanglaDigits(m.phone)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (matchingDonations.isNotEmpty()) {
                                        Text(
                                            "মোট দান: ${BanglaUtils.formatTakaPlain(totalDonated)} (${BanglaUtils.toBanglaDigits(matchingDonations.size)}টি রসিদ)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = EmeraldDeep
                                        )
                                    }
                                }
                                if (role.canManagePeople) {
                                    IconButton(onClick = { editing = m }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা", tint = EmeraldDeep)
                                    }
                                    IconButton(onClick = { vm.deleteMusalli(m) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছে ফেলুন", tint = StatusError)
                                    }
                                } else {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "প্রোফাইল দেখুন", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd || editing != null) {
        val target = editing
        var name by remember(target) { mutableStateOf(target?.name.orEmpty()) }
        var father by remember(target) { mutableStateOf(target?.fatherName.orEmpty()) }
        var address by remember(target) { mutableStateOf(target?.address.orEmpty()) }
        var phone by remember(target) { mutableStateOf(target?.phone.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showAdd = false; editing = null },
            title = { Text(if (target == null) "নতুন মুসল্লি যুক্ত করুন" else "মুসল্লি তথ্য সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") }, singleLine = true)
                    OutlinedTextField(value = father, onValueChange = { father = it }, label = { Text("পিতার নাম") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && phone.isNotBlank()) {
                        vm.saveMusalli((target ?: MusalliEntity(id = "", name = name, phone = phone)).copy(name = name, fatherName = father, address = address, phone = phone))
                        showAdd = false; editing = null
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; editing = null }) { Text("বাতিল") } }
        )
    }

    // Musalli Full Profile Dialog (Info + Date-wise Donations + 1:1 Official Digital Receipt)
    selectedProfile?.let { profileRaw ->
        val profile = state.musallis.firstOrNull { it.id == profileRaw.id } ?: profileRaw
        val profileDonations = remember(state.donations, profile.phone, profile.name) {
            matchMusalliDonations(state.donations, profile)
        }
        val validTotal = remember(profileDonations) {
            profileDonations
                .filter { it.receiptStatus != ReceiptStatus.CANCELLED.name }
                .sumOf { it.amount }
        }

        Dialog(
            onDismissRequest = { selectedProfile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 20.dp)
                    .heightIn(max = 680.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Surface(
                        color = EmeraldDeep,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    profile.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (profile.fatherName.isNotBlank()) {
                                    Text(
                                        "পিতা: ${profile.fatherName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            IconButton(onClick = { selectedProfile = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = Color.White)
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Contact info card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldMist,
                            border = BorderStroke(1.dp, EmeraldDeep.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = EmeraldDeep, modifier = Modifier.size(18.dp))
                                    Text(
                                        profile.address.ifBlank { "ঠিকানা উল্লেখ নেই" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, tint = EmeraldDeep, modifier = Modifier.size(18.dp))
                                    Text(
                                        BanglaUtils.toBanglaDigits(profile.phone).ifBlank { "নম্বর নেই" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (profile.phone.isNotBlank()) {
                                        FilledTonalButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${profile.phone}"))
                                                runCatching { context.startActivity(intent) }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("কল")
                                        }
                                    }
                                    if (role.canManagePeople) {
                                        IconButton(onClick = {
                                            editing = profile
                                        }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা", tint = EmeraldDeep)
                                        }
                                    }
                                }
                            }
                        }

                        // Summary metrics
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GoldSoft,
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("মোট অনুদান", style = MaterialTheme.typography.labelSmall, color = GoldDeep)
                                    Text(
                                        BanglaUtils.formatTakaPlain(validTotal),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = GoldDeep
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EmeraldMist,
                                border = BorderStroke(1.dp, EmeraldDeep.copy(alpha = 0.25f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("মোট রসিদ", style = MaterialTheme.typography.labelSmall, color = EmeraldDeep)
                                    Text(
                                        "${BanglaUtils.toBanglaDigits(profileDonations.size)} টি",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldDeep
                                    )
                                }
                            }
                        }

                        if (role.canManageFinance) {
                            Button(
                                onClick = { profileAddDonationTarget = profile },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("musalli_profile_add_donation_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("নতুন অনুদান ও ডিজিটাল রসিদ তৈরি")
                            }
                        }

                        Text(
                            "দানের ইতিহাস (তারিখসহ)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldInk
                        )

                        if (profileDonations.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Receipt,
                                title = "এখনো কোনো দান যুক্ত হয়নি",
                                message = "এই মুসল্লির নামে অনুদান এন্ট্রি করলে তারিখসহ সকল তথ্য ও ডিজিটাল আদায় রশিদ এখানে দেখা যাবে।"
                            )
                        } else {
                            profileDonations.forEach { d ->
                                val isCancelled = d.receiptStatus == ReceiptStatus.CANCELLED.name
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    "বহি নং: ${BanglaUtils.formatReceiptBookNo(d.receiptNumber)} • রসিদ: ${d.receiptNumber}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = EmeraldDeep
                                                )
                                                Text(
                                                    "তারিখ: ${d.dateText.ifBlank { BanglaUtils.formatShortDateBn(d.epochMillis) }}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                BanglaUtils.formatTakaPlain(d.amount),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (isCancelled) StatusError else EmeraldDeep
                                            )
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusBadge(
                                                text = if (isCancelled) "বাতিল • ${d.category}" else d.category,
                                                containerColor = if (isCancelled) StatusErrorBg else EmeraldMist,
                                                contentColor = if (isCancelled) StatusError else EmeraldDeep
                                            )
                                            FilledTonalButton(
                                                onClick = { profileReceiptDonation = d },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("musalli_view_receipt_${d.id}")
                                            ) {
                                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("ডিজিটাল রসিদ")
                                            }
                                        }
                                        if (d.note.isNotBlank()) {
                                            Text("মন্তব্য: ${d.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    // Quick Add Donation pre-filled from Musalli Profile
    profileAddDonationTarget?.let { donor ->
        var amountStr by remember(donor) { mutableStateOf("") }
        var category by remember(donor) { mutableStateOf(MosqueConstants.INCOME_CATEGORIES.first()) }
        var note by remember(donor) { mutableStateOf("") }
        var selectedProjectId by remember(donor) { mutableStateOf(state.projects.firstOrNull()?.id.orEmpty()) }
        AlertDialog(
            onDismissRequest = { profileAddDonationTarget = null },
            title = { Text("নতুন অনুদান — ${donor.name}") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "${donor.address.ifBlank { "ঠিকানা নেই" }} • ${BanglaUtils.toBanglaDigits(donor.phone)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("টাকার পরিমাণ (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("দানের খাত", style = MaterialTheme.typography.labelMedium, color = EmeraldDeep)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MosqueConstants.INCOME_CATEGORIES.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    if (state.projects.isNotEmpty() && category.contains("নির্মাণ")) {
                        Text("নির্মাণ প্রকল্প", style = MaterialTheme.typography.labelMedium, color = EmeraldDeep)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.projects.forEach { p ->
                                FilterChip(selected = selectedProjectId == p.id, onClick = { selectedProjectId = p.id }, label = { Text(p.title) })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("মন্তব্য (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        waitingForNewProfileReceipt = true
                        vm.addDonation(
                            donorName = donor.name,
                            fatherName = donor.fatherName,
                            address = donor.address,
                            phone = donor.phone,
                            amount = amt,
                            category = category,
                            note = note.trim(),
                            projectId = if (category.contains("নির্মাণ")) selectedProjectId else ""
                        )
                        profileAddDonationTarget = null
                    }
                }) { Text("রসিদ তৈরি করুন") }
            },
            dismissButton = { TextButton(onClick = { profileAddDonationTarget = null }) { Text("বাতিল") } }
        )
    }

    // Exact 1:1 Official Digital Receipt Preview Dialog
    profileReceiptDonation?.let { d ->
        Dialog(
            onDismissRequest = { profileReceiptDonation = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ডিজিটাল আদায় রশিদ", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldInk)
                            Text("বহি নং: ${BanglaUtils.formatReceiptBookNo(d.receiptNumber)} • রসিদ: ${d.receiptNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { profileReceiptDonation = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন")
                        }
                    }
                    OfficialReceiptPreviewCard(
                        donation = d,
                        signatures = state.signatures
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.generateAndActionReceiptPdf(context, d, print = true) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("প্রিন্ট")
                        }
                        OutlinedButton(
                            onClick = { vm.generateAndActionReceiptPdf(context, d, print = false) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF শেয়ার")
                        }
                    }
                }
            }
        }
    }

    // Bulk Import Preview & Inline Edit Dialog with Duplicate/Invalid flagging
    previewRows?.let { rows ->
        val existingPhones = remember(state.musallis) { state.musallis.map { BanglaUtils.normalizePhone(it.phone) }.toSet() }
        var editableRows by remember(rows) { mutableStateOf(rows) }
        val validCount = editableRows.count { !it.isDuplicate && !it.isInvalid }
        val dupCount = editableRows.count { it.isDuplicate }
        val invalidCount = editableRows.count { it.isInvalid }

        AlertDialog(
            onDismissRequest = { previewRows = null; editingPreviewIndex = null },
            title = { Text("${previewSourceLabel.ifBlank { "Excel/CSV" }} ইমপোর্ট প্রিভিউ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    Text(
                        "সঠিক: ${BanglaUtils.toBanglaDigits(validCount)} • Duplicate: ${BanglaUtils.toBanglaDigits(dupCount)} • ত্রুটিপূর্ণ: ${BanglaUtils.toBanglaDigits(invalidCount)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldDeep
                    )
                    Text(
                        "কোনো সারি সংশোধন করতে কলম (Edit) আইকনে ট্যাপ করুন।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(editableRows.size) { i ->
                            val r = editableRows[i]
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    r.isInvalid -> StatusErrorBg
                                    r.isDuplicate -> StatusWarningBg
                                    else -> StatusSuccessBg
                                }
                            ) {
                                Column(Modifier.padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${r.name.ifBlank { "(নাম নেই)" }} — ${BanglaUtils.toBanglaDigits(r.phone)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            if (r.fatherName.isNotBlank() || r.address.isNotBlank()) {
                                                Text(
                                                    listOfNotNull(
                                                        r.fatherName.takeIf { it.isNotBlank() }?.let { "পিতা: $it" },
                                                        r.address.takeIf { it.isNotBlank() }
                                                    ).joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (r.errorNote.isNotBlank()) {
                                                Text(r.errorNote, style = MaterialTheme.typography.labelSmall, color = StatusError)
                                            }
                                        }
                                        IconButton(onClick = { editingPreviewIndex = i }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "সারি সম্পাদনা", tint = EmeraldDeep, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            val updated = editableRows.filterIndexed { idx, _ -> idx != i }
                                            editableRows = CsvExcelHelper.revalidateRows(updated, existingPhones)
                                        }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "বাদ দিন", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = validCount > 0,
                    onClick = {
                        val validEntities = editableRows.filter { !it.isDuplicate && !it.isInvalid }.map {
                            MusalliEntity(id = "", name = it.name, fatherName = it.fatherName, address = it.address, phone = it.phone)
                        }
                        vm.importMusallis(validEntities)
                        previewRows = null
                        editingPreviewIndex = null
                    }
                ) { Text("ইমপোর্ট নিশ্চিত (${BanglaUtils.toBanglaDigits(validCount)})") }
            },
            dismissButton = { TextButton(onClick = { previewRows = null; editingPreviewIndex = null }) { Text("বাতিল") } }
        )

        editingPreviewIndex?.let { editIdx ->
            val rowToEdit = editableRows.getOrNull(editIdx)
            if (rowToEdit != null) {
                var eName by remember(editIdx, rowToEdit) { mutableStateOf(rowToEdit.name) }
                var eFather by remember(editIdx, rowToEdit) { mutableStateOf(rowToEdit.fatherName) }
                var eAddress by remember(editIdx, rowToEdit) { mutableStateOf(rowToEdit.address) }
                var ePhone by remember(editIdx, rowToEdit) { mutableStateOf(rowToEdit.phone) }

                AlertDialog(
                    onDismissRequest = { editingPreviewIndex = null },
                    title = { Text("সারি সংশোধন (#${BanglaUtils.toBanglaDigits(editIdx + 1)})") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = eName, onValueChange = { eName = it }, label = { Text("নাম *") }, singleLine = true)
                            OutlinedTextField(value = eFather, onValueChange = { eFather = it }, label = { Text("পিতার নাম") }, singleLine = true)
                            OutlinedTextField(value = eAddress, onValueChange = { eAddress = it }, label = { Text("ঠিকানা") }, singleLine = true)
                            OutlinedTextField(value = ePhone, onValueChange = { ePhone = it }, label = { Text("মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val updatedList = editableRows.toMutableList()
                            updatedList[editIdx] = rowToEdit.copy(
                                name = eName.trim(),
                                fatherName = eFather.trim(),
                                address = eAddress.trim(),
                                phone = ePhone.trim()
                            )
                            editableRows = CsvExcelHelper.revalidateRows(updatedList, existingPhones)
                            editingPreviewIndex = null
                        }) { Text("আপডেট") }
                    },
                    dismissButton = { TextButton(onClick = { editingPreviewIndex = null }) { Text("বাতিল") } }
                )
            }
        }
    }
}

@Composable
fun PeopleAdminScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val role = state.adminSession.role ?: return
    var tab by remember { mutableIntStateOf(0) } // 0: Committee, 1: Advisory, 2: Staff
    var showAdd by remember { mutableStateOf(false) }
    var editingCommittee by remember { mutableStateOf<CommitteeMemberEntity?>(null) }
    var editingAdvisory by remember { mutableStateOf<AdvisoryMemberEntity?>(null) }
    var editingStaff by remember { mutableStateOf<ReligiousStaffEntity?>(null) }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (role.canManagePeople && !(tab == 1 && state.advisory.size >= MosqueConstants.MAX_ADVISORY_MEMBERS)) {
                ExtendedFloatingActionButton(
                    onClick = { showAdd = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(when (tab) { 0 -> "সদস্য যুক্ত"; 1 -> "উপদেষ্টা যুক্ত"; else -> "খতিব/মোয়াজ্জেম" }) }
                )
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("কমিটি") }, modifier = Modifier.weight(1f))
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("উপদেষ্টা") }, modifier = Modifier.weight(1.1f))
                FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("খতিব/মোয়াজ্জেম") }, modifier = Modifier.weight(1.3f))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                when (tab) {
                    0 -> {
                        if (state.committee.isEmpty()) item { EmptyStateCard(Icons.Rounded.Groups, "কোনো সদস্য নেই", "কমিটির সব পদবির সদস্যদের ছবি ও তথ্য যুক্ত করুন।") }
                        items(state.committee, key = { it.id }) { m ->
                            AdminPersonRow(
                                name = m.name,
                                badge = m.roleTitle,
                                phone = m.phone,
                                photoPath = m.photoLocalPath,
                                canEdit = role.canManagePeople,
                                canDelete = role.canManagePeople,
                                onEdit = { editingCommittee = m },
                                onDelete = { vm.deleteCommittee(m) }
                            )
                        }
                    }
                    1 -> {
                        if (state.advisory.isEmpty()) item { EmptyStateCard(Icons.Rounded.VolunteerActivism, "উপদেষ্টা নেই", "উপদেষ্টা পরিষদের সদস্যদের তথ্য ও ছবি যুক্ত করুন।") }
                        items(state.advisory, key = { it.id }) { m ->
                            AdminPersonRow(
                                name = m.name,
                                badge = "উপদেষ্টা পরিষদ",
                                phone = m.phone,
                                photoPath = m.photoLocalPath,
                                canEdit = role.canManagePeople,
                                canDelete = role.canManagePeople,
                                onEdit = { editingAdvisory = m },
                                onDelete = { vm.deleteAdvisory(m) }
                            )
                        }
                    }
                    2 -> {
                        if (state.staff.isEmpty()) item { EmptyStateCard(Icons.Rounded.Person, "তথ্য নেই", "খতিব ও মোয়াজ্জেমের ছবি, মোবাইল ও পরিচিতি যুক্ত করুন।") }
                        items(state.staff, key = { it.id }) { s ->
                            AdminPersonRow(
                                name = s.name,
                                badge = if (s.staffType == "KHATIB") "খতিব" else "মোয়াজ্জেম",
                                phone = s.phone,
                                photoPath = s.photoLocalPath,
                                canEdit = role.canManagePeople,
                                canDelete = false,
                                onEdit = { editingStaff = s },
                                onDelete = {}
                            )
                        }
                    }
                }
            }
        }
    }

    val isDialogOpen = showAdd || editingCommittee != null || editingAdvisory != null || editingStaff != null
    if (isDialogOpen) {
        val initialTab = when {
            editingCommittee != null -> 0
            editingAdvisory != null -> 1
            editingStaff != null -> 2
            else -> tab
        }
        val initialName = editingCommittee?.name ?: editingAdvisory?.name ?: editingStaff?.name.orEmpty()
        val initialPhone = editingCommittee?.phone ?: editingAdvisory?.phone ?: editingStaff?.phone.orEmpty()
        val initialRoleOrType = editingCommittee?.roleTitle ?: editingStaff?.staffType
            ?: (if (initialTab == 0) MosqueConstants.COMMITTEE_DESIGNATIONS.first() else if (initialTab == 2) "KHATIB" else "")
        val initialExtra = editingAdvisory?.note ?: editingStaff?.bio.orEmpty()
        val initialPhoto = editingCommittee?.photoLocalPath ?: editingAdvisory?.photoLocalPath ?: editingStaff?.photoLocalPath

        var name by remember(editingCommittee, editingAdvisory, editingStaff, showAdd) { mutableStateOf(initialName) }
        var phone by remember(editingCommittee, editingAdvisory, editingStaff, showAdd) { mutableStateOf(initialPhone) }
        var roleOrBio by remember(editingCommittee, editingAdvisory, editingStaff, showAdd) { mutableStateOf(initialRoleOrType) }
        var extraNote by remember(editingCommittee, editingAdvisory, editingStaff, showAdd) { mutableStateOf(initialExtra) }
        var photoPath by remember(editingCommittee, editingAdvisory, editingStaff, showAdd) { mutableStateOf(initialPhoto) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { photoPath = MediaStorageHelper.copyUriToPrivateMedia(context, uri, "person") }
        }

        fun closeDialog() {
            showAdd = false; editingCommittee = null; editingAdvisory = null; editingStaff = null
        }

        AlertDialog(
            onDismissRequest = { closeDialog() },
            title = {
                val isEdit = !showAdd
                Text(
                    when (initialTab) {
                        0 -> if (isEdit) "কমিটি সদস্য সম্পাদনা" else "কমিটি সদস্য যুক্ত"
                        1 -> if (isEdit) "উপদেষ্টা সদস্য সম্পাদনা" else "উপদেষ্টা সদস্য যুক্ত"
                        else -> if (isEdit) "খতিব / মোয়াজ্জেম সম্পাদনা" else "খতিব / মোয়াজ্জেম যুক্ত"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    if (initialTab == 0) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MosqueConstants.COMMITTEE_DESIGNATIONS.forEach { d ->
                                FilterChip(selected = roleOrBio == d, onClick = { roleOrBio = d }, label = { Text(d) })
                            }
                        }
                    } else if (initialTab == 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = roleOrBio == "KHATIB", onClick = { roleOrBio = "KHATIB" }, label = { Text("খতিব") })
                            FilterChip(selected = roleOrBio == "MUAZZIN", onClick = { roleOrBio = "MUAZZIN" }, label = { Text("মোয়াজ্জেম") })
                        }
                        OutlinedTextField(value = extraNote, onValueChange = { extraNote = it }, label = { Text("সংক্ষিপ্ত পরিচিতি") }, minLines = 2)
                    } else {
                        OutlinedTextField(value = extraNote, onValueChange = { extraNote = it }, label = { Text("মন্তব্য / পরিচয়") })
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoPath == null) "ছবি নির্বাচন করুন" else "ছবি পরিবর্তন করুন")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        when (initialTab) {
                            0 -> vm.saveCommittee(
                                (editingCommittee ?: CommitteeMemberEntity(id = "", name = name, roleTitle = roleOrBio, phone = phone, sortOrder = state.committee.size + 1))
                                    .copy(name = name, roleTitle = roleOrBio, phone = phone, photoLocalPath = photoPath)
                            )
                            1 -> vm.saveAdvisory(
                                (editingAdvisory ?: AdvisoryMemberEntity(id = "", name = name, phone = phone, sortOrder = state.advisory.size + 1))
                                    .copy(name = name, phone = phone, note = extraNote, photoLocalPath = photoPath)
                            )
                            2 -> vm.saveStaff(
                                (editingStaff ?: ReligiousStaffEntity(id = "", staffType = roleOrBio, name = name, phone = phone))
                                    .copy(staffType = roleOrBio, name = name, phone = phone, bio = extraNote, photoLocalPath = photoPath)
                            )
                        }
                        closeDialog()
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { closeDialog() }) { Text("বাতিল") } }
        )
    }
}

@Composable
private fun AdminPersonRow(
    name: String,
    badge: String,
    phone: String,
    photoPath: String?,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LocalImageOrFallback(photoPath, name, modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    if (phone.isNotBlank()) "$badge • ${BanglaUtils.toBanglaDigits(phone)}" else badge,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canEdit) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা", tint = EmeraldDeep)
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "অপসারণ", tint = StatusError)
                }
            }
        }
    }
}

private fun matchMusalliDonations(donations: List<DonationEntity>, musalli: MusalliEntity): List<DonationEntity> {
    val normPhone = BanglaUtils.normalizePhone(musalli.phone)
    val normName = musalli.name.trim()
    return donations.filter { d ->
        val dPhone = BanglaUtils.normalizePhone(d.phone)
        val phoneMatch = normPhone.isNotBlank() && dPhone.isNotBlank() && dPhone == normPhone
        val nameMatch = normName.isNotBlank() && d.donorName.trim().equals(normName, ignoreCase = true)
        phoneMatch || nameMatch
    }.sortedByDescending { it.epochMillis }
}
