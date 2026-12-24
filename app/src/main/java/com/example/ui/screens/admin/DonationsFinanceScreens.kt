package com.example.ui.screens.admin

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
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.MosqueUiState
import com.example.ui.MosqueViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.BanglaUtils
import com.example.util.MediaStorageHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DonationsAndReceiptsScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = mosqueColors
    val role = state.adminSession.role ?: return
    var search by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var cancelTarget by remember { mutableStateOf<DonationEntity?>(null) }
    var previewTarget by remember { mutableStateOf<DonationEntity?>(null) }

    val filtered = remember(state.donations, search, filterStatus) {
        state.donations.filter { d ->
            val matchStatus = filterStatus == "ALL" || d.receiptStatus == filterStatus
            val q = search.trim().lowercase()
            val matchQ = q.isEmpty() || d.donorName.lowercase().contains(q) ||
                d.receiptNumber.lowercase().contains(q) || d.phone.contains(q)
            matchStatus && matchQ
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.cardGlassStrong,
        unfocusedContainerColor = colors.cardGlass,
        focusedBorderColor = colors.accentEmerald,
        unfocusedBorderColor = colors.cardGlassBorder,
        focusedTextColor = colors.titleText,
        unfocusedTextColor = colors.titleText,
        focusedPlaceholderColor = colors.mutedText,
        unfocusedPlaceholderColor = colors.mutedText,
        focusedLeadingIconColor = colors.accentEmerald,
        unfocusedLeadingIconColor = colors.mutedText,
        cursorColor = colors.accentEmerald
    )

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (role.canManageFinance) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = colors.accentEmerald,
                    contentColor = if (colors.isDark) Color(0xFF042619) else Color.White,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("নতুন অনুদান ও রসিদ", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("add_donation_fab")
                )
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 14.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("রসিদ নম্বর, দাতার নাম বা মোবাইল...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "সব", "ACTIVE" to "সক্রিয়", "CANCEL_REQUESTED" to "বাতিলের আবেদন", "CANCELLED" to "বাতিলকৃত").forEach { (k, label) ->
                    val sel = filterStatus == k
                    FilterChip(
                        selected = sel,
                        onClick = { filterStatus = k },
                        label = { Text(label, color = if (sel) colors.accentEmerald else colors.bodyText) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.cardGlass,
                            selectedContainerColor = colors.emeraldTintBg
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = sel,
                            borderColor = colors.cardGlassBorder,
                            selectedBorderColor = colors.accentEmerald.copy(alpha = 0.55f)
                        )
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "কোনো অনুদান রসিদ পাওয়া যায়নি",
                    message = "নতুন অনুদান এন্ট্রি করলে স্বয়ংক্রিয়ভাবে ইউনিক A5 ডুয়াল-কপি রসিদ তৈরি হবে।"
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(filtered, key = { it.id }) { d ->
                        val statusEnum = ReceiptStatus.fromRaw(d.receiptStatus)
                        GlassCard(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = colors.cardGlass,
                            borderColor = if (statusEnum == ReceiptStatus.CANCELLED) colors.errorText.copy(alpha = 0.45f) else colors.cardGlassBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(
                                            "বহি নং: ${BanglaUtils.formatReceiptBookNo(d.receiptNumber)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.accentEmerald
                                        )
                                        Text(d.receiptNumber, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                    }
                                    StatusBadge(
                                        statusEnum.labelBn,
                                        when (statusEnum) {
                                            ReceiptStatus.ACTIVE -> colors.successBg
                                            ReceiptStatus.CANCEL_REQUESTED -> colors.warningBg
                                            ReceiptStatus.CANCELLED -> colors.errorBg
                                        },
                                        when (statusEnum) {
                                            ReceiptStatus.ACTIVE -> colors.successText
                                            ReceiptStatus.CANCEL_REQUESTED -> colors.warningText
                                            ReceiptStatus.CANCELLED -> colors.errorText
                                        }
                                    )
                                }
                                Text(d.donorName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                Text("${d.category} • ${d.dateText} • গ্রহণকারী: ${d.receiverName}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                Text(
                                    "${BanglaUtils.formatTaka(d.amount)}  (${BanglaUtils.amountToBanglaWords(d.amount)})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (statusEnum == ReceiptStatus.CANCELLED) colors.errorText else colors.accentGold
                                )
                                if (d.cancelReason.isNotBlank()) {
                                    Text("বাতিলের কারণ: ${d.cancelReason}", style = MaterialTheme.typography.bodySmall, color = colors.errorText)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { previewTarget = d },
                                        border = BorderStroke(1.dp, colors.cardGlassBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("preview_receipt_button")
                                    ) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accentEmerald)
                                        Spacer(Modifier.width(4.dp))
                                        Text("দেখুন", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { vm.generateAndActionReceiptPdf(context, d, print = false) },
                                        border = BorderStroke(1.dp, colors.cardGlassBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accentGold)
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { vm.generateAndActionReceiptPdf(context, d, print = true) },
                                        border = BorderStroke(1.dp, colors.cardGlassBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accentEmerald)
                                        Spacer(Modifier.width(4.dp))
                                        Text("প্রিন্ট", maxLines = 1)
                                    }
                                    if (statusEnum == ReceiptStatus.ACTIVE && (role.canRequestReceiptCancel || role.canCancelReceiptDirectly)) {
                                        IconButton(onClick = { cancelTarget = d }) {
                                            Icon(Icons.Rounded.Cancel, contentDescription = "বাতিল", tint = colors.errorText)
                                        }
                                    }
                                }
                                if (statusEnum == ReceiptStatus.CANCEL_REQUESTED && role.canCancelReceiptDirectly) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { vm.decideCancelReceipt(d.id, approve = true, reason = d.cancelReason) },
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.errorText, contentColor = if (colors.isDark) Color(0xFF410002) else Color.White),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("বাতিল অনুমোদন") }
                                        OutlinedButton(
                                            onClick = { vm.decideCancelReceipt(d.id, approve = false, reason = "") },
                                            border = BorderStroke(1.dp, colors.cardGlassBorder),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.titleText),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("প্রত্যাখ্যান") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddDonationDialog(
            musallis = state.musallis,
            projects = state.projects,
            onDismiss = { showAddDialog = false },
            onSave = { name, father, addr, phone, amt, cat, note, projId ->
                vm.addDonation(name, father, addr, phone, amt, cat, note, projId)
                showAddDialog = false
            }
        )
    }

    // Exact 1:1 official receipt preview dialog (paper receipt stays crisp white even in dark mode)
    val activePreview = previewTarget ?: state.lastCreatedDonation
    activePreview?.let { shown ->
        val isJustCreated = previewTarget == null
        AlertDialog(
            onDismissRequest = {
                previewTarget = null
                if (isJustCreated) vm.clearLastCreatedDonation()
            },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = {
                Text(
                    if (isJustCreated) "রসিদ তৈরি সম্পন্ন (বহি নং: ${BanglaUtils.formatReceiptBookNo(shown.receiptNumber)})" else "অফিসিয়াল আদায় রশিদ",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, colors.cardGlassBorder)
                    ) {
                        OfficialReceiptPreviewCard(
                            donation = shown,
                            signatures = state.signatures
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "পূর্ণ রসিদ নং: ${shown.receiptNumber}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentEmerald
                        )
                        Text("দাতা: ${shown.donorName} • ${BanglaUtils.formatTaka(shown.amount)}", style = MaterialTheme.typography.bodySmall, color = colors.titleText)
                        Text("কথায়: ${BanglaUtils.amountToBanglaWords(shown.amount)}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.generateAndActionReceiptPdf(context, shown, print = true)
                        previewTarget = null
                        if (isJustCreated) vm.clearLastCreatedDonation()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentEmerald,
                        contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                    )
                ) { Text("A5 প্রিন্ট / Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.generateAndActionReceiptPdf(context, shown, print = false)
                    previewTarget = null
                    if (isJustCreated) vm.clearLastCreatedDonation()
                }) { Text("PDF শেয়ার", color = colors.accentGold) }
            }
        )
    }

    cancelTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text(if (role.canCancelReceiptDirectly) "রসিদ বাতিল করুন" else "রসিদ বাতিলের আবেদন", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "রসিদ নং: ${target.receiptNumber} (${BanglaUtils.formatTaka(target.amount)})\nরসিদ কখনোই ডিলিট হবে না; বাতিলের ইতিহাস সংরক্ষিত থাকবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("বাতিলের কারণ *") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reason.isNotBlank()) {
                            if (role.canCancelReceiptDirectly) vm.decideCancelReceipt(target.id, true, reason)
                            else vm.requestCancelReceipt(target.id, reason)
                            cancelTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.errorText, contentColor = if (colors.isDark) Color(0xFF410002) else Color.White)
                ) { Text("নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text("ফিরে যান", color = colors.mutedText) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDonationDialog(
    musallis: List<MusalliEntity>,
    projects: List<ConstructionProjectEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Double, String, String, String) -> Unit
) {
    val colors = mosqueColors
    var memberQuery by remember { mutableStateOf("") }
    var selectedMemberName by remember { mutableStateOf<String?>(null) }
    var donorName by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MosqueConstants.DONATION_CATEGORIES.first()) }
    var selectedProjId by remember { mutableStateOf("") }
    var catExpanded by remember { mutableStateOf(false) }

    val matchingMembers = remember(musallis, memberQuery) {
        val q = memberQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else musallis.filter {
            it.name.lowercase().contains(q) ||
                it.address.lowercase().contains(q) ||
                it.fatherName.lowercase().contains(q) ||
                it.phone.contains(q)
        }.take(5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardGlassStrong,
        titleContentColor = colors.titleText,
        textContentColor = colors.bodyText,
        title = { Text("নতুন অনুদান ও রসিদ এন্ট্রি", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                GlassCard(
                    shape = RoundedCornerShape(12.dp),
                    containerColor = colors.emeraldMistBg,
                    borderColor = colors.accentEmerald.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "সদস্য/মুসল্লি সার্চ করুন (অটো পূরণ)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentEmerald
                        )
                        OutlinedTextField(
                            value = memberQuery,
                            onValueChange = {
                                memberQuery = it
                                if (it.isBlank()) selectedMemberName = null
                            },
                            placeholder = { Text("নাম, ঠিকানা বা মোবাইল লিখুন...") },
                            leadingIcon = { Icon(Icons.Rounded.PersonSearch, contentDescription = null) },
                            trailingIcon = if (memberQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { memberQuery = ""; selectedMemberName = null }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "মুছুন", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("donation_member_search_input")
                        )
                        if (selectedMemberName != null) {
                            StatusBadge("নির্বাচিত: $selectedMemberName", colors.successBg, colors.successText)
                        }
                        if (matchingMembers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                matchingMembers.forEach { m ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.cardGlass,
                                        border = BorderStroke(1.dp, colors.cardGlassBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                donorName = m.name
                                                fatherName = m.fatherName
                                                address = m.address
                                                phone = m.phone
                                                selectedMemberName = m.name
                                                memberQuery = ""
                                            }
                                    ) {
                                        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                            Text(m.name, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                            Text(
                                                listOfNotNull(
                                                    m.fatherName.takeIf { it.isNotBlank() }?.let { "পিতা: $it" },
                                                    m.address.takeIf { it.isNotBlank() },
                                                    m.phone.takeIf { it.isNotBlank() }?.let { BanglaUtils.toBanglaDigits(it) }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.mutedText
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (memberQuery.isNotBlank()) {
                            Text(
                                "কোনো সদস্য মেলেনি — নিচে সরাসরি নাম ও ঠিকানা লিখে দিন।",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText
                            )
                        }
                    }
                }
                Text(
                    "বহি নং স্বয়ংক্রিয়ভাবে যুক্ত হবে।",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentGold
                )
                OutlinedTextField(value = donorName, onValueChange = { donorName = it }, label = { Text("দাতার নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fatherName, onValueChange = { fatherName = it }, label = { Text("পিতার নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("টাকার পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = category, onValueChange = {}, readOnly = true, label = { Text("অনুদানের খাত") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        MosqueConstants.DONATION_CATEGORIES.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; catExpanded = false })
                        }
                    }
                }
                if (category.contains("নির্মাণ") && projects.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        projects.forEach { p ->
                            FilterChip(selected = selectedProjId == p.id, onClick = { selectedProjId = if (selectedProjId == p.id) "" else p.id }, label = { Text(p.title.take(18)) })
                        }
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("মন্তব্য (ঐচ্ছিক)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (donorName.isNotBlank() && amt > 0) {
                        onSave(donorName, fatherName, address, phone, amt, category, note, selectedProjId)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentEmerald,
                    contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                )
            ) { Text("রসিদ তৈরি করুন", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল", color = colors.mutedText) } }
    )
}

@Composable
fun FinanceScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = mosqueColors
    val role = state.adminSession.role ?: return
    var tab by remember { mutableIntStateOf(0) } // 0: Summary, 1: Income, 2: Expense
    var showAddIncome by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var rejectTarget by remember { mutableStateOf<ExpenseRecordEntity?>(null) }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (role.canManageFinance && tab != 0) {
                ExtendedFloatingActionButton(
                    onClick = { if (tab == 1) showAddIncome = true else showAddExpense = true },
                    containerColor = colors.accentEmerald,
                    contentColor = if (colors.isDark) Color(0xFF042619) else Color.White,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(if (tab == 1) "আয় যোগ করুন" else "ব্যয় এন্ট্রি", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("স্বয়ংক্রিয় হিসাব", color = if (tab == 0) colors.accentEmerald else colors.bodyText, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(1.1f)
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("আয়", color = if (tab == 1) colors.accentEmerald else colors.bodyText, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(0.65f)
                )
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text("ব্যয় (${BanglaUtils.toBanglaDigits(state.summary.pendingExpensesCount)})", color = if (tab == 2) colors.accentEmerald else colors.bodyText, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = colors.cardGlass, selectedContainerColor = colors.emeraldTintBg),
                    modifier = Modifier.weight(0.95f)
                )
            }

            when (tab) {
                0 -> {
                    val s = state.summary
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
                        item {
                            SummaryLineCard("দৈনিক হিসাব (আজ)", s.todayIncome, s.todayExpense)
                            Spacer(Modifier.height(8.dp))
                            SummaryLineCard("সাপ্তাহিক হিসাব (৭ দিন)", s.weekIncome, s.weekExpense)
                            Spacer(Modifier.height(8.dp))
                            SummaryLineCard("মাসিক হিসাব", s.monthIncome, s.monthExpense)
                            Spacer(Modifier.height(8.dp))
                            SummaryLineCard("বার্ষিক হিসাব", s.yearIncome, s.yearExpense)
                            Spacer(Modifier.height(8.dp))
                            SummaryLineCard("মোট হিসাব (সর্বমোট)", s.totalIncome, s.totalExpense)
                            Spacer(Modifier.height(10.dp))
                            GlassCard(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = colors.goldTintBg,
                                borderColor = colors.accentGold.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "নির্মাণ তহবিলের স্বয়ংক্রিয় হিসাব",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentGold
                                    )
                                    Text("নির্মাণ অনুদান সংগ্রহ: ${BanglaUtils.formatTaka(s.constructionCollected)}", style = MaterialTheme.typography.bodyMedium, color = colors.titleText)
                                    Text("অনুমোদিত নির্মাণ ব্যয়: ${BanglaUtils.formatTaka(s.constructionSpent)}", style = MaterialTheme.typography.bodyMedium, color = colors.titleText)
                                    Text(
                                        "অবশিষ্ট নির্মাণ তহবিল: ${BanglaUtils.formatTaka(s.constructionRemaining)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentEmerald
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (state.incomes.isEmpty()) {
                        EmptyStateCard(Icons.Rounded.TrendingUp, "কোনো আয়ের রেকর্ড নেই", "অনুদান রসিদ তৈরি হলে তা স্বয়ংক্রিয়ভাবে এখানে যুক্ত হবে।")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                            items(state.incomes, key = { it.id }) { inc ->
                                GlassCard(
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = colors.cardGlass,
                                    borderColor = colors.cardGlassBorder,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text(inc.description, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                            Text("${inc.category} • ${inc.dateText} • গ্রহণকারী: ${inc.receiverName}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                            if (inc.receiptNumber.isNotBlank()) {
                                                Text("রসিদ: ${inc.receiptNumber}", style = MaterialTheme.typography.labelSmall, color = colors.accentEmerald)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                BanglaUtils.formatTaka(inc.amount),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (inc.recordStatus == "CANCELLED") colors.errorText else colors.successText
                                            )
                                            if (inc.recordStatus == "CANCELLED") {
                                                StatusBadge("বাতিল", colors.errorBg, colors.errorText)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (state.expenses.isEmpty()) {
                        EmptyStateCard(Icons.Rounded.TrendingDown, "কোনো ব্যয়ের রেকর্ড নেই", "ক্যাশিয়ার ব্যয় এন্ট্রি করলে সভাপতির অনুমোদনের পর হিসাব থেকে বাদ যাবে।")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                            items(state.expenses, key = { it.id }) { exp ->
                                val st = ExpenseStatus.fromRaw(exp.approvalStatus)
                                GlassCard(
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = colors.cardGlass,
                                    borderColor = colors.cardGlassBorder,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            StatusBadge(
                                                st.labelBn,
                                                when (st) {
                                                    ExpenseStatus.PENDING -> colors.warningBg
                                                    ExpenseStatus.APPROVED -> colors.successBg
                                                    ExpenseStatus.REJECTED -> colors.errorBg
                                                },
                                                when (st) {
                                                    ExpenseStatus.PENDING -> colors.warningText
                                                    ExpenseStatus.APPROVED -> colors.successText
                                                    ExpenseStatus.REJECTED -> colors.errorText
                                                }
                                            )
                                            Text(BanglaUtils.formatTaka(exp.amount), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.errorText)
                                        }
                                        Text(exp.description, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                                        Text("${exp.category} • ${exp.dateText} • এন্ট্রি: ${exp.enteredByName}", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                                        if (exp.approvedByName.isNotBlank()) {
                                            Text("অনুমোদন/সিদ্ধান্ত: ${exp.approvedByName}", style = MaterialTheme.typography.labelSmall, color = colors.accentEmerald)
                                        }
                                        if (!exp.voucherLocalPath.isNullOrBlank()) {
                                            LocalImageOrFallback(exp.voucherLocalPath, "ভাউচার", fallbackIcon = Icons.Rounded.Receipt, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().height(110.dp))
                                        }
                                        if (st == ExpenseStatus.PENDING && role.canApproveExpense) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { vm.reviewExpense(exp.id, true, "") },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.accentEmerald,
                                                        contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("অনুমোদন করুন") }
                                                OutlinedButton(
                                                    onClick = { rejectTarget = exp },
                                                    border = BorderStroke(1.dp, colors.errorText.copy(alpha = 0.45f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.errorText),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("প্রত্যাখ্যান") }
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
    }

    if (showAddIncome) {
        var desc by remember { mutableStateOf("") }
        var amtStr by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(MosqueConstants.INCOME_CATEGORIES.first()) }
        AlertDialog(
            onDismissRequest = { showAddIncome = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("নতুন আয় এন্ট্রি", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("আয়ের বিবরণ *") })
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("টাকার পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MosqueConstants.INCOME_CATEGORIES.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (desc.isNotBlank() && amt > 0) { vm.addIncome(desc, amt, category); showAddIncome = false }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAddIncome = false }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }

    if (showAddExpense) {
        var desc by remember { mutableStateOf("") }
        var amtStr by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(MosqueConstants.EXPENSE_CATEGORIES.first()) }
        var voucherPath by remember { mutableStateOf<String?>(null) }
        var projId by remember { mutableStateOf("") }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) scope.launch { voucherPath = MediaStorageHelper.copyUriToPrivateMedia(context, uri, "voucher") }
        }
        AlertDialog(
            onDismissRequest = { showAddExpense = false },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("নতুন ব্যয় এন্ট্রি (অনুমোদন সাপেক্ষ)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("ব্যয়ের বিবরণ *") })
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("টাকার পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MosqueConstants.EXPENSE_CATEGORIES.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                    }
                    if (category.contains("নির্মাণ") && state.projects.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.projects.forEach { p -> FilterChip(selected = projId == p.id, onClick = { projId = if (projId == p.id) "" else p.id }, label = { Text(p.title.take(16)) }) }
                        }
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (voucherPath == null) "বিল / ভাউচার ছবি যুক্ত করুন" else "ভাউচার সংযুক্ত হয়েছে")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (desc.isNotBlank() && amt > 0) { vm.addExpense(desc, amt, category, voucherPath, projId); showAddExpense = false }
                }) { Text("অনুমোদনের জন্য পাঠান") }
            },
            dismissButton = { TextButton(onClick = { showAddExpense = false }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }

    rejectTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = colors.cardGlassStrong,
            titleContentColor = colors.titleText,
            textContentColor = colors.bodyText,
            title = { Text("ব্যয় প্রত্যাখ্যান করুন", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("কারণ লিখুন") }) },
            confirmButton = {
                Button(
                    onClick = { vm.reviewExpense(target.id, false, reason); rejectTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.errorText, contentColor = if (colors.isDark) Color(0xFF410002) else Color.White)
                ) { Text("প্রত্যাখ্যান") }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("বাতিল", color = colors.mutedText) } }
        )
    }
}

@Composable
private fun SummaryLineCard(title: String, income: Double, expense: Double) {
    val colors = mosqueColors
    GlassCard(
        shape = RoundedCornerShape(16.dp),
        containerColor = colors.cardGlass,
        borderColor = colors.cardGlassBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("আয়: ${BanglaUtils.formatTaka(income)}", style = MaterialTheme.typography.bodySmall, color = colors.successText)
                Text("ব্যয়: ${BanglaUtils.formatTaka(expense)}", style = MaterialTheme.typography.bodySmall, color = colors.errorText)
            }
            Text("ব্যালেন্স: ${BanglaUtils.formatTaka(income - expense)}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.accentEmerald)
        }
    }
}

@Composable
fun ReportsAndChartsScreen(
    state: MosqueUiState,
    vm: MosqueViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = mosqueColors
    val s = state.summary
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.exportFinancialPdf(context, print = false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentEmerald,
                        contentColor = if (colors.isDark) Color(0xFF042619) else Color.White
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF রিপোর্ট", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { vm.exportFinanceCsv(context) },
                    border = BorderStroke(1.dp, colors.cardGlassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.cardGlass,
                        contentColor = colors.titleText
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.accentGold)
                    Spacer(Modifier.width(6.dp))
                    Text("Excel CSV")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.exportFinancialPdf(context, print = true) },
                border = BorderStroke(1.dp, colors.cardGlassBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.cardGlass,
                    contentColor = colors.titleText
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.accentEmerald)
                Spacer(Modifier.width(6.dp))
                Text("সম্পূর্ণ আর্থিক রিপোর্ট প্রিন্ট করুন")
            }
        }
        item {
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.cardGlass,
                borderColor = colors.cardGlassBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("মোট আয় বনাম ব্যয় তুলনা", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                    IncomeExpenseCompareDonut(s.totalIncome, s.totalExpense)
                }
            }
        }
        item {
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.cardGlass,
                borderColor = colors.cardGlassBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("খাতভিত্তিক আয়", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                    CategoryBarChart(s.incomeByCategory, colors.successText)
                }
            }
        }
        item {
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.cardGlass,
                borderColor = colors.cardGlassBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("খাতভিত্তিক ব্যয়", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.titleText)
                    CategoryBarChart(s.expenseByCategory, colors.errorText)
                }
            }
        }
    }
}
