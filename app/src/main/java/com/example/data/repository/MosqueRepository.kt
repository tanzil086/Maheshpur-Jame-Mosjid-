package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.DevicePreferences
import com.example.data.local.MosqueDao
import com.example.data.local.MosqueDatabase
import com.example.data.model.*
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.SyncResult
import com.example.util.BanglaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class FinancialSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val balance: Double = 0.0,
    val todayIncome: Double = 0.0,
    val todayExpense: Double = 0.0,
    val weekIncome: Double = 0.0,
    val weekExpense: Double = 0.0,
    val monthIncome: Double = 0.0,
    val monthExpense: Double = 0.0,
    val yearIncome: Double = 0.0,
    val yearExpense: Double = 0.0,
    val totalDonations: Double = 0.0,
    val constructionCollected: Double = 0.0,
    val constructionSpent: Double = 0.0,
    val constructionRemaining: Double = 0.0,
    val pendingExpensesCount: Int = 0,
    val pendingCancelsCount: Int = 0,
    val incomeByCategory: Map<String, Double> = emptyMap(),
    val expenseByCategory: Map<String, Double> = emptyMap()
)

class MosqueRepository(
    private val context: Context,
    val dao: MosqueDao,
    val prefs: DevicePreferences,
    val syncRepo: FirestoreSyncRepository
) {
    val profileFlow: Flow<MosqueProfileEntity?> = dao.observeProfile()
    val prayerTimesFlow: Flow<List<PrayerTimeEntity>> = dao.observePrayerTimes()
    val committeeFlow: Flow<List<CommitteeMemberEntity>> = dao.observeCommittee()
    val advisoryFlow: Flow<List<AdvisoryMemberEntity>> = dao.observeAdvisory()
    val staffFlow: Flow<List<ReligiousStaffEntity>> = dao.observeReligiousStaff()
    val noticesFlow: Flow<List<NoticeEntity>> = dao.observeNotices()
    val eventsFlow: Flow<List<MosqueEventEntity>> = dao.observeEvents()
    val projectsFlow: Flow<List<ConstructionProjectEntity>> = dao.observeProjects()
    val adminsFlow: Flow<List<AdminAccountEntity>> = dao.observeAdmins()
    val musallisFlow: Flow<List<MusalliEntity>> = dao.observeMusallis()
    val donationsFlow: Flow<List<DonationEntity>> = dao.observeDonations()
    val incomeFlow: Flow<List<IncomeRecordEntity>> = dao.observeIncome()
    val expensesFlow: Flow<List<ExpenseRecordEntity>> = dao.observeExpenses()
    val signaturesFlow: Flow<List<SignatureAssetEntity>> = dao.observeSignatures()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val pendingSyncCountFlow: Flow<Int> = dao.observePendingSyncCount()

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun ensureSeeded() {
        MosqueDatabase.seedInitialIdentity(dao)
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    suspend fun resolveLocalOrRemoteAdminRole(uid: String, email: String?): AdminRole? {
        if (email != null && email.equals(MosqueConstants.MAIN_ADMIN_EMAIL, ignoreCase = true)) {
            val local = dao.findAdminByEmail(email)
            if (local != null && local.uid != uid) {
                dao.upsertAdmin(local.copy(uid = uid, active = true, syncStatus = SyncStatus.PENDING_UPLOAD.name))
            }
            return AdminRole.MAIN_ADMIN
        }
        val remote = if (isOnline()) syncRepo.resolveRemoteAdminRole(uid, email) else null
        if (remote != null) return remote
        if (!email.isNullOrBlank()) {
            val local = dao.findAdminByEmail(email)
            if (local != null && local.active) return AdminRole.fromRaw(local.role)
        }
        return null
    }

    private suspend fun logAudit(
        actorUid: String,
        actorName: String,
        actorRole: AdminRole,
        action: String,
        targetType: String,
        targetId: String = "",
        details: String
    ) {
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId("log"),
                actorUid = actorUid.ifBlank { "offline_admin" },
                actorName = actorName.ifBlank { actorRole.labelBn },
                actorRole = actorRole.name,
                action = action,
                targetType = targetType,
                targetId = targetId,
                details = details,
                epochMillis = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING_UPLOAD.name
            )
        )
    }

    private suspend fun refreshPublicSummary() {
        val summary = computeSummary(
            donations = dao.getDonationsOnce(),
            incomes = dao.getIncomeOnce(),
            expenses = dao.getExpensesOnce(),
            projects = dao.getProjectsOnce()
        )
        val profile = dao.getProfileOnce() ?: MosqueProfileEntity()
        dao.upsertProfile(
            profile.copy(
                publicMonthlyIncome = summary.monthIncome,
                publicMonthlyExpense = summary.monthExpense,
                publicBalance = summary.balance,
                publicConstructionFund = summary.constructionRemaining,
                syncStatus = SyncStatus.PENDING_UPLOAD.name,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun computeSummary(
        donations: List<DonationEntity>,
        incomes: List<IncomeRecordEntity>,
        expenses: List<ExpenseRecordEntity>,
        projects: List<ConstructionProjectEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialSummary {
        val activeIncomes = incomes.filter { it.recordStatus == "ACTIVE" }
        val approvedExpenses = expenses.filter { it.approvalStatus == ExpenseStatus.APPROVED.name }
        val activeDonations = donations.filter { it.receiptStatus != ReceiptStatus.CANCELLED.name }

        val totalIncome = activeIncomes.sumOf { it.amount }
        val totalExpense = approvedExpenses.sumOf { it.amount }
        val balance = totalIncome - totalExpense

        val todayIncome = activeIncomes.filter { BanglaUtils.isSameDay(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val todayExpense = approvedExpenses.filter { BanglaUtils.isSameDay(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val weekIncome = activeIncomes.filter { BanglaUtils.isSameWeek(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val weekExpense = approvedExpenses.filter { BanglaUtils.isSameWeek(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val monthIncome = activeIncomes.filter { BanglaUtils.isSameMonth(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val monthExpense = approvedExpenses.filter { BanglaUtils.isSameMonth(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val yearIncome = activeIncomes.filter { BanglaUtils.isSameYear(it.epochMillis, nowMillis) }.sumOf { it.amount }
        val yearExpense = approvedExpenses.filter { BanglaUtils.isSameYear(it.epochMillis, nowMillis) }.sumOf { it.amount }

        val constructionCollected = activeIncomes.filter {
            it.category.contains("নির্মাণ")
        }.sumOf { it.amount } + projects.sumOf { if (it.collected > 0 && activeIncomes.none { i -> i.category.contains("নির্মাণ") }) it.collected else 0.0 }
        val constructionSpent = approvedExpenses.filter {
            it.category.contains("নির্মাণ") || it.projectId.isNotBlank()
        }.sumOf { it.amount }

        val incomeByCat = activeIncomes.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }
        val expenseByCat = approvedExpenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }

        return FinancialSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = balance,
            todayIncome = todayIncome,
            todayExpense = todayExpense,
            weekIncome = weekIncome,
            weekExpense = weekExpense,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            yearIncome = yearIncome,
            yearExpense = yearExpense,
            totalDonations = activeDonations.sumOf { it.amount },
            constructionCollected = constructionCollected,
            constructionSpent = constructionSpent,
            constructionRemaining = (constructionCollected - constructionSpent).coerceAtLeast(0.0),
            pendingExpensesCount = expenses.count { it.approvalStatus == ExpenseStatus.PENDING.name },
            pendingCancelsCount = donations.count { it.receiptStatus == ReceiptStatus.CANCEL_REQUESTED.name },
            incomeByCategory = incomeByCat,
            expenseByCategory = expenseByCat
        )
    }

    // ---- Profile & Prayer Times ----
    suspend fun updateMosqueProfile(
        profile: MosqueProfileEntity,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<Unit> = runCatching {
        dao.upsertProfile(profile.copy(syncStatus = SyncStatus.PENDING_UPLOAD.name, updatedAtMillis = System.currentTimeMillis()))
        logAudit(actorUid, actorName, actorRole, "মসজিদ তথ্য হালনাগাদ", "MosqueProfile", "profile", profile.name)
    }

    suspend fun updatePrayerTime(
        item: PrayerTimeEntity,
        actorUid: String?,
        actorName: String?,
        actorRole: AdminRole?,
        isLocalNotificationToggleOnly: Boolean = false
    ) {
        val status = if (isLocalNotificationToggleOnly) item.syncStatus else SyncStatus.PENDING_UPLOAD.name
        dao.upsertPrayerTime(item.copy(syncStatus = status, updatedAtMillis = System.currentTimeMillis()))
        if (!isLocalNotificationToggleOnly && actorRole != null) {
            logAudit(
                actorUid.orEmpty(), actorName.orEmpty(), actorRole,
                "নামাজের সময় পরিবর্তন", "PrayerTime", item.prayerKey,
                "${item.nameBn}: আজান ${item.azanTime}, জামাত ${item.jamaatTime}"
            )
        }
    }

    // ---- Committee, Advisory (Max 5), Staff ----
    suspend fun saveCommitteeMember(
        member: CommitteeMemberEntity,
        actorUid: String, actorName: String, actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "কমিটি পরিচালনার অনুমতি নেই" }
        val finalItem = member.copy(
            id = member.id.ifBlank { newId("com") },
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertCommitteeMember(finalItem)
        logAudit(actorUid, actorName, actorRole, "কমিটি সদস্য সংরক্ষণ", "Committee", finalItem.id, "${finalItem.name} (${finalItem.roleTitle})")
    }

    suspend fun removeCommitteeMember(id: String, name: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "মুছে ফেলার অনুমতি নেই" }
        dao.deleteCommitteeMember(id)
        logAudit(actorUid, actorName, actorRole, "কমিটি সদস্য অপসারণ", "Committee", id, name)
    }

    suspend fun saveAdvisoryMember(
        member: AdvisoryMemberEntity,
        actorUid: String, actorName: String, actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "উপদেষ্টা পরিষদ পরিচালনার অনুমতি নেই" }
        val existingList = dao.getAdvisoryOnce()
        val isNew = member.id.isBlank() || existingList.none { it.id == member.id }
        require(!isNew || existingList.size < MosqueConstants.MAX_ADVISORY_MEMBERS) {
            "উপদেষ্টা পরিষদে সর্বোচ্চ ৫ জন সদস্য যুক্ত করা যাবে।"
        }
        val finalItem = member.copy(
            id = member.id.ifBlank { newId("adv") },
            sortOrder = member.sortOrder.coerceIn(1, 5),
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertAdvisoryMember(finalItem)
        logAudit(actorUid, actorName, actorRole, "উপদেষ্টা সদস্য সংরক্ষণ", "Advisory", finalItem.id, finalItem.name)
    }

    suspend fun removeAdvisoryMember(id: String, name: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "মুছে ফেলার অনুমতি নেই" }
        dao.deleteAdvisoryMember(id)
        logAudit(actorUid, actorName, actorRole, "উপদেষ্টা সদস্য অপসারণ", "Advisory", id, name)
    }

    suspend fun saveReligiousStaff(
        staff: ReligiousStaffEntity,
        actorUid: String, actorName: String, actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "ধর্মীয় দায়িত্বপ্রাপ্ত ব্যক্তির তথ্য পরিবর্তনের অনুমতি নেই" }
        val finalItem = staff.copy(
            id = staff.id.ifBlank { newId("stf") },
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertReligiousStaff(finalItem)
        logAudit(actorUid, actorName, actorRole, "খতিব/মোয়াজ্জেম তথ্য সংরক্ষণ", "ReligiousStaff", finalItem.id, finalItem.name)
    }

    // ---- Musallis ----
    suspend fun saveMusalli(
        musalli: MusalliEntity,
        actorUid: String, actorName: String, actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "মুসল্লি তথ্য পরিচালনার অনুমতি নেই" }
        val cleanPhone = BanglaUtils.normalizePhone(musalli.phone)
        require(musalli.name.isNotBlank() && cleanPhone.length >= 6) { "নাম এবং সঠিক মোবাইল নম্বর দিন" }
        val finalItem = musalli.copy(
            id = musalli.id.ifBlank { newId("mus") },
            phone = cleanPhone,
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertMusalli(finalItem)
        logAudit(actorUid, actorName, actorRole, "মুসল্লি তথ্য সংরক্ষণ", "Musalli", finalItem.id, "${finalItem.name} ($cleanPhone)")
    }

    suspend fun bulkImportMusallis(
        items: List<MusalliEntity>,
        actorUid: String, actorName: String, actorRole: AdminRole
    ): Result<Int> = runCatching {
        require(actorRole.canManagePeople) { "ইমপোর্ট করার অনুমতি নেই" }
        val existingPhones = dao.getMusallisOnce().map { BanglaUtils.normalizePhone(it.phone) }.toMutableSet()
        val toInsert = mutableListOf<MusalliEntity>()
        val now = System.currentTimeMillis()
        for (raw in items) {
            val phone = BanglaUtils.normalizePhone(raw.phone)
            if (raw.name.isBlank() || phone.length < 6) continue
            if (existingPhones.contains(phone)) continue
            existingPhones.add(phone)
            toInsert.add(
                raw.copy(
                    id = newId("mus"),
                    phone = phone,
                    syncStatus = SyncStatus.PENDING_UPLOAD.name,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        }
        dao.upsertMusallis(toInsert)
        logAudit(actorUid, actorName, actorRole, "মুসল্লি বাল্ক ইমপোর্ট", "Musalli", "", "${BanglaUtils.toBanglaDigits(toInsert.size)} জন যুক্ত")
        toInsert.size
    }

    suspend fun deleteMusalli(id: String, name: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canManagePeople) { "মুছে ফেলার অনুমতি নেই" }
        dao.deleteMusalli(id)
        logAudit(actorUid, actorName, actorRole, "মুসল্লি অপসারণ", "Musalli", id, name)
    }

    // ---- Donations & Automatic Receipt + Linked Income ----
    suspend fun createDonationWithReceipt(
        donorName: String,
        fatherName: String,
        address: String,
        phone: String,
        amount: Double,
        category: String,
        note: String,
        projectId: String,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<DonationEntity> = runCatching {
        require(actorRole.canManageFinance) { "অনুদান এন্ট্রি করার অনুমতি নেই" }
        require(donorName.isNotBlank()) { "দাতার নাম দিন" }
        require(amount > 0) { "সঠিক অনুদানের পরিমাণ দিন" }

        val now = System.currentTimeMillis()
        val deviceCode = prefs.getOrCreateDeviceCode()
        val seq = prefs.nextReceiptSequence()
        val dateCode = BanglaUtils.formatReceiptDateCode(now)
        val receiptNo = "MPJM-$dateCode-$deviceCode-${seq.toString().padStart(4, '0')}"
        val donationId = newId("don")

        val donation = DonationEntity(
            id = donationId,
            receiptNumber = receiptNo,
            donorName = donorName.trim(),
            fatherName = fatherName.trim(),
            address = address.trim(),
            phone = BanglaUtils.normalizePhone(phone),
            amount = amount,
            dateText = BanglaUtils.formatShortDateBn(now),
            epochMillis = now,
            category = category,
            note = note.trim(),
            receiverName = actorName.ifBlank { actorRole.labelBn },
            createdByUid = actorUid,
            receiptStatus = ReceiptStatus.ACTIVE.name,
            projectId = projectId,
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.upsertDonation(donation)

        // Automatically link ONE income entry (prevents double counting!)
        val incomeCategory = when {
            category.contains("জুমা") -> "জুমার অনুদান"
            category.contains("নির্মাণ") -> "নির্মাণ অনুদান"
            category.contains("যাকাত") || category.contains("ফিতরা") -> "যাকাত ও ফিতরা"
            category.contains("সাধারণ") -> "সাধারণ অনুদান"
            else -> "অন্যান্য আয়"
        }
        dao.upsertIncome(
            IncomeRecordEntity(
                id = newId("inc"),
                description = "$donorName — $category",
                amount = amount,
                dateText = donation.dateText,
                epochMillis = now,
                category = incomeCategory,
                receiptNumber = receiptNo,
                linkedDonationId = donationId,
                receiverName = donation.receiverName,
                createdByUid = actorUid,
                recordStatus = "ACTIVE",
                syncStatus = SyncStatus.PENDING_UPLOAD.name,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        // Update linked construction project collected total
        if (projectId.isNotBlank()) {
            val proj = dao.getProjectsOnce().firstOrNull { it.id == projectId }
            if (proj != null) {
                dao.upsertProject(proj.copy(collected = proj.collected + amount, syncStatus = SyncStatus.PENDING_UPLOAD.name, updatedAtMillis = now))
            }
        }

        refreshPublicSummary()
        logAudit(actorUid, actorName, actorRole, "অনুদান ও রসিদ তৈরি", "Donation", donationId, "$receiptNo — ${BanglaUtils.formatTaka(amount)}")
        donation
    }

    suspend fun requestReceiptCancel(
        donationId: String,
        reason: String,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canRequestReceiptCancel) { "রসিদ বাতিলের আবেদনের অনুমতি নেই" }
        require(reason.isNotBlank()) { "বাতিলের কারণ উল্লেখ করুন" }
        val existing = dao.getDonationById(donationId) ?: error("রসিদ পাওয়া যায়নি")
        val now = System.currentTimeMillis()
        dao.upsertDonation(
            existing.copy(
                receiptStatus = ReceiptStatus.CANCEL_REQUESTED.name,
                cancelReason = reason.trim(),
                cancelRequestedBy = actorName.ifBlank { actorRole.labelBn },
                syncStatus = SyncStatus.PENDING_UPLOAD.name,
                updatedAtMillis = now
            )
        )
        logAudit(actorUid, actorName, actorRole, "রসিদ বাতিলের আবেদন", "Donation", donationId, "${existing.receiptNumber}: $reason")
    }

    suspend fun approveReceiptCancel(
        donationId: String,
        approve: Boolean,
        reason: String,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canCancelReceiptDirectly) { "রসিদ বাতিল অনুমোদন শুধুমাত্র Main Admin করতে পারবেন।" }
        val existing = dao.getDonationById(donationId) ?: error("রসিদ পাওয়া যায়নি")
        val now = System.currentTimeMillis()
        if (approve) {
            dao.upsertDonation(
                existing.copy(
                    receiptStatus = ReceiptStatus.CANCELLED.name,
                    cancelReason = reason.ifBlank { existing.cancelReason },
                    cancelApprovedBy = actorName.ifBlank { MosqueConstants.MAIN_ADMIN_NAME },
                    syncStatus = SyncStatus.PENDING_UPLOAD.name,
                    updatedAtMillis = now
                )
            )
            dao.findIncomeByDonationId(donationId)?.let { inc ->
                dao.upsertIncome(inc.copy(recordStatus = "CANCELLED", syncStatus = SyncStatus.PENDING_UPLOAD.name, updatedAtMillis = now))
            }
            if (existing.projectId.isNotBlank()) {
                val proj = dao.getProjectsOnce().firstOrNull { it.id == existing.projectId }
                if (proj != null) {
                    dao.upsertProject(proj.copy(collected = (proj.collected - existing.amount).coerceAtLeast(0.0), syncStatus = SyncStatus.PENDING_UPLOAD.name, updatedAtMillis = now))
                }
            }
            refreshPublicSummary()
            logAudit(actorUid, actorName, actorRole, "রসিদ বাতিল অনুমোদন", "Donation", donationId, existing.receiptNumber)
        } else {
            dao.upsertDonation(
                existing.copy(
                    receiptStatus = ReceiptStatus.ACTIVE.name,
                    cancelReason = "",
                    cancelRequestedBy = "",
                    syncStatus = SyncStatus.PENDING_UPLOAD.name,
                    updatedAtMillis = now
                )
            )
            logAudit(actorUid, actorName, actorRole, "রসিদ বাতিল আবেদন প্রত্যাখ্যান", "Donation", donationId, existing.receiptNumber)
        }
    }

    // ---- Direct Income ----
    suspend fun addDirectIncome(
        description: String,
        amount: Double,
        category: String,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canManageFinance) { "আয় এন্ট্রি করার অনুমতি নেই" }
        require(description.isNotBlank() && amount > 0) { "বিবরণ ও সঠিক পরিমাণ দিন" }
        val now = System.currentTimeMillis()
        val inc = IncomeRecordEntity(
            id = newId("inc"),
            description = description.trim(),
            amount = amount,
            dateText = BanglaUtils.formatShortDateBn(now),
            epochMillis = now,
            category = category,
            receiverName = actorName.ifBlank { actorRole.labelBn },
            createdByUid = actorUid,
            recordStatus = "ACTIVE",
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.upsertIncome(inc)
        refreshPublicSummary()
        logAudit(actorUid, actorName, actorRole, "আয় এন্ট্রি", "Income", inc.id, "$description — ${BanglaUtils.formatTaka(amount)}")
    }

    // ---- Expenses & Separate Approval Workflow ----
    suspend fun addExpenseEntry(
        description: String,
        amount: Double,
        category: String,
        voucherLocalPath: String?,
        projectId: String,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canManageFinance) { "ব্যয় এন্ট্রি করার অনুমতি নেই" }
        require(description.isNotBlank() && amount > 0) { "বিবরণ ও সঠিক পরিমাণ দিন" }
        val now = System.currentTimeMillis()
        val exp = ExpenseRecordEntity(
            id = newId("exp"),
            description = description.trim(),
            amount = amount,
            dateText = BanglaUtils.formatShortDateBn(now),
            epochMillis = now,
            category = category,
            voucherLocalPath = voucherLocalPath,
            enteredByName = actorName.ifBlank { actorRole.labelBn },
            createdByUid = actorUid,
            approvalStatus = ExpenseStatus.PENDING.name, // Always starts PENDING!
            projectId = projectId,
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.upsertExpense(exp)
        logAudit(actorUid, actorName, actorRole, "ব্যয় এন্ট্রি (অপেক্ষমাণ)", "Expense", exp.id, "$description — ${BanglaUtils.formatTaka(amount)}")
    }

    suspend fun reviewExpense(
        expenseId: String,
        approve: Boolean,
        rejectionReason: String,
        actorUid: String,
        actorName: String,
        actorRole: AdminRole
    ): Result<Unit> = runCatching {
        require(actorRole.canApproveExpense) { "ব্যয় অনুমোদন শুধুমাত্র সভাপতি বা Main Admin করতে পারবেন।" }
        val existing = dao.getExpenseById(expenseId) ?: error("ব্যয় রেকর্ড পাওয়া যায়নি")
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            approvalStatus = if (approve) ExpenseStatus.APPROVED.name else ExpenseStatus.REJECTED.name,
            approvedByName = actorName.ifBlank { actorRole.labelBn },
            approvedByUid = actorUid,
            rejectionReason = if (approve) "" else rejectionReason.trim(),
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = now
        )
        dao.upsertExpense(updated)
        if (approve && existing.projectId.isNotBlank()) {
            val proj = dao.getProjectsOnce().firstOrNull { it.id == existing.projectId }
            if (proj != null) {
                dao.upsertProject(proj.copy(spent = proj.spent + existing.amount, syncStatus = SyncStatus.PENDING_UPLOAD.name, updatedAtMillis = now))
            }
        }
        refreshPublicSummary()
        logAudit(
            actorUid, actorName, actorRole,
            if (approve) "ব্যয় অনুমোদন" else "ব্যয় প্রত্যাখ্যান",
            "Expense", expenseId, "${existing.description} — ${BanglaUtils.formatTaka(existing.amount)}"
        )
    }

    // ---- Notices & Events ----
    suspend fun saveNotice(notice: NoticeEntity, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canPublishNotice) { "নোটিশ প্রকাশের অনুমতি নেই" }
        val finalItem = notice.copy(
            id = notice.id.ifBlank { newId("ntc") },
            createdBy = actorName.ifBlank { actorRole.labelBn },
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertNotice(finalItem)
        logAudit(actorUid, actorName, actorRole, "নোটিশ প্রকাশ", "Notice", finalItem.id, finalItem.title)
    }

    suspend fun removeNotice(id: String, title: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canPublishNotice) { "নোটিশ মুছে ফেলার অনুমতি নেই" }
        dao.deleteNotice(id)
        logAudit(actorUid, actorName, actorRole, "নোটিশ অপসারণ", "Notice", id, title)
    }

    suspend fun saveEvent(ev: MosqueEventEntity, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canPublishNotice) { "জানাজা/মাহফিল প্রকাশের অনুমতি নেই" }
        val finalItem = ev.copy(
            id = ev.id.ifBlank { newId("evt") },
            createdBy = actorName.ifBlank { actorRole.labelBn },
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertEvent(finalItem)
        logAudit(actorUid, actorName, actorRole, "${MosqueEventType.fromRaw(ev.eventType).labelBn} ঘোষণা", "Event", finalItem.id, finalItem.title)
    }

    suspend fun removeEvent(id: String, title: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canPublishNotice) { "মুছে ফেলার অনুমতি নেই" }
        dao.deleteEvent(id)
        logAudit(actorUid, actorName, actorRole, "ঘোষণা অপসারণ", "Event", id, title)
    }

    // ---- Construction Projects ----
    suspend fun saveProject(project: ConstructionProjectEntity, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        val finalItem = project.copy(
            id = project.id.ifBlank { newId("prj") },
            progressPercent = project.progressPercent.coerceIn(0, 100),
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertProject(finalItem)
        refreshPublicSummary()
        logAudit(actorUid, actorName, actorRole, "নির্মাণ প্রকল্প সংরক্ষণ", "Project", finalItem.id, finalItem.title)
    }

    // ---- Admin Accounts ----
    suspend fun saveAdminAccount(account: AdminAccountEntity, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canManageAdmins) { "অ্যাডমিন পরিচালনার অনুমতি শুধুমাত্র Main Admin-এর আছে।" }
        val finalItem = account.copy(
            id = account.id.ifBlank { newId("adm") },
            email = account.email.trim().lowercase(),
            syncStatus = SyncStatus.PENDING_UPLOAD.name,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertAdmin(finalItem)
        logAudit(actorUid, actorName, actorRole, "অ্যাডমিন অ্যাকাউন্ট সংরক্ষণ", "Admin", finalItem.id, "${finalItem.displayName} (${finalItem.role})")
    }

    // ---- Signatures ----
    suspend fun saveSignature(asset: SignatureAssetEntity, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canManageSignatures) { "স্বাক্ষর পরিচালনার অনুমতি শুধুমাত্র Main Admin-এর আছে।" }
        dao.upsertSignature(asset.copy(id = asset.id.ifBlank { newId("sig") }, updatedAtMillis = System.currentTimeMillis()))
        logAudit(actorUid, actorName, actorRole, "স্বাক্ষর সংযুক্তি", "Signature", asset.id, asset.label)
    }

    suspend fun removeSignature(id: String, label: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Unit> = runCatching {
        require(actorRole.canManageSignatures) { "স্বাক্ষর মুছে ফেলার অনুমতি নেই" }
        dao.deleteSignature(id)
        logAudit(actorUid, actorName, actorRole, "স্বাক্ষর অপসারণ", "Signature", id, label)
    }

    // ---- Sync ----
    suspend fun syncPublicOnly(): Result<Int> = syncRepo.pullPublicData()

    suspend fun syncAll(role: AdminRole): SyncResult {
        val result = syncRepo.syncAllForAdmin(role)
        prefs.setLastSyncMillis(System.currentTimeMillis())
        return result
    }

    // ---- Full JSON Backup & Safe Restore ----
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("mosqueName", MosqueConstants.MOSQUE_NAME_BN)

        dao.getProfileOnce()?.let { p ->
            root.put("profile", JSONObject().apply {
                put("name", p.name); put("address", p.address); put("rebuiltYear", p.rebuiltYear)
                put("contactPhone", p.contactPhone); put("contactEmail", p.contactEmail); put("mapsUrl", p.mapsUrl)
            })
        }

        root.put("prayerTimes", JSONArray().apply {
            dao.getPrayerTimesOnce().forEach { pt ->
                put(JSONObject().apply {
                    put("prayerKey", pt.prayerKey); put("nameBn", pt.nameBn)
                    put("azanTime", pt.azanTime); put("jamaatTime", pt.jamaatTime); put("sortOrder", pt.sortOrder)
                })
            }
        })
        root.put("committee", JSONArray().apply {
            dao.getCommitteeOnce().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("name", m.name); put("roleTitle", m.roleTitle)
                    put("phone", m.phone); put("sortOrder", m.sortOrder)
                })
            }
        })
        root.put("advisory", JSONArray().apply {
            dao.getAdvisoryOnce().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("name", m.name); put("phone", m.phone)
                    put("note", m.note); put("sortOrder", m.sortOrder)
                })
            }
        })
        root.put("staff", JSONArray().apply {
            dao.getReligiousStaffOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("staffType", s.staffType); put("name", s.name)
                    put("phone", s.phone); put("bio", s.bio)
                })
            }
        })
        root.put("musallis", JSONArray().apply {
            dao.getMusallisOnce().forEach { mu ->
                put(JSONObject().apply {
                    put("id", mu.id); put("name", mu.name); put("fatherName", mu.fatherName)
                    put("address", mu.address); put("phone", mu.phone)
                })
            }
        })
        root.put("donations", JSONArray().apply {
            dao.getDonationsOnce().forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id); put("receiptNumber", d.receiptNumber); put("donorName", d.donorName)
                    put("fatherName", d.fatherName); put("address", d.address); put("phone", d.phone)
                    put("amount", d.amount); put("dateText", d.dateText); put("epochMillis", d.epochMillis)
                    put("category", d.category); put("note", d.note); put("receiverName", d.receiverName)
                    put("createdByUid", d.createdByUid); put("receiptStatus", d.receiptStatus)
                    put("cancelReason", d.cancelReason); put("cancelRequestedBy", d.cancelRequestedBy)
                    put("cancelApprovedBy", d.cancelApprovedBy); put("projectId", d.projectId)
                })
            }
        })
        root.put("income", JSONArray().apply {
            dao.getIncomeOnce().forEach { inc ->
                put(JSONObject().apply {
                    put("id", inc.id); put("description", inc.description); put("amount", inc.amount)
                    put("dateText", inc.dateText); put("epochMillis", inc.epochMillis); put("category", inc.category)
                    put("receiptNumber", inc.receiptNumber); put("linkedDonationId", inc.linkedDonationId)
                    put("receiverName", inc.receiverName); put("createdByUid", inc.createdByUid); put("recordStatus", inc.recordStatus)
                })
            }
        })
        root.put("expenses", JSONArray().apply {
            dao.getExpensesOnce().forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id); put("description", ex.description); put("amount", ex.amount)
                    put("dateText", ex.dateText); put("epochMillis", ex.epochMillis); put("category", ex.category)
                    put("enteredByName", ex.enteredByName); put("createdByUid", ex.createdByUid)
                    put("approvalStatus", ex.approvalStatus); put("approvedByName", ex.approvedByName)
                    put("approvedByUid", ex.approvedByUid); put("rejectionReason", ex.rejectionReason); put("projectId", ex.projectId)
                })
            }
        })
        root.put("notices", JSONArray().apply {
            dao.getNoticesOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("title", n.title); put("description", n.description)
                    put("category", n.category); put("dateText", n.dateText); put("timeText", n.timeText); put("createdBy", n.createdBy)
                })
            }
        })
        root.put("events", JSONArray().apply {
            dao.getEventsOnce().forEach { ev ->
                put(JSONObject().apply {
                    put("id", ev.id); put("eventType", ev.eventType); put("title", ev.title)
                    put("secondaryName", ev.secondaryName); put("addressOrVenue", ev.addressOrVenue)
                    put("dateText", ev.dateText); put("timeText", ev.timeText); put("details", ev.details); put("createdBy", ev.createdBy)
                })
            }
        })
        root.put("projects", JSONArray().apply {
            dao.getProjectsOnce().forEach { pr ->
                put(JSONObject().apply {
                    put("id", pr.id); put("title", pr.title); put("description", pr.description)
                    put("budget", pr.budget); put("collected", pr.collected); put("spent", pr.spent); put("progressPercent", pr.progressPercent)
                })
            }
        })
        prefs.setLastBackupMillis(System.currentTimeMillis())
        root.toString(2)
    }

    suspend fun restoreBackupJson(json: String, actorUid: String, actorName: String, actorRole: AdminRole): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(actorRole.canManageBackup) { "Restore করার অনুমতি শুধুমাত্র Main Admin-এর আছে।" }
                val root = JSONObject(json)
                var restored = 0
                root.optJSONArray("prayerTimes")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertPrayerTime(PrayerTimeEntity(o.getString("prayerKey"), o.getString("nameBn"), o.getString("azanTime"), o.getString("jamaatTime"), o.optInt("sortOrder", i + 1)))
                        restored++
                    }
                }
                root.optJSONArray("committee")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertCommitteeMember(CommitteeMemberEntity(o.getString("id"), o.getString("name"), o.getString("roleTitle"), o.optString("phone"), null, o.optInt("sortOrder", 10)))
                        restored++
                    }
                }
                root.optJSONArray("advisory")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 5)) {
                        val o = arr.getJSONObject(i)
                        dao.upsertAdvisoryMember(AdvisoryMemberEntity(o.getString("id"), o.getString("name"), o.optString("phone"), o.optString("note"), null, o.optInt("sortOrder", i + 1)))
                        restored++
                    }
                }
                root.optJSONArray("musallis")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertMusalli(MusalliEntity(o.getString("id"), o.getString("name"), o.optString("fatherName"), o.optString("address"), o.getString("phone")))
                        restored++
                    }
                }
                root.optJSONArray("donations")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertDonation(
                            DonationEntity(
                                o.getString("id"), o.getString("receiptNumber"), o.getString("donorName"),
                                o.optString("fatherName"), o.optString("address"), o.optString("phone"),
                                o.getDouble("amount"), o.optString("dateText"), o.optLong("epochMillis"),
                                o.optString("category"), o.optString("note"), o.optString("receiverName"),
                                o.optString("createdByUid"), o.optString("receiptStatus", ReceiptStatus.ACTIVE.name),
                                o.optString("cancelReason"), o.optString("cancelRequestedBy"), o.optString("cancelApprovedBy"), o.optString("projectId")
                            )
                        )
                        restored++
                    }
                }
                root.optJSONArray("income")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertIncome(
                            IncomeRecordEntity(
                                o.getString("id"), o.getString("description"), o.getDouble("amount"),
                                o.optString("dateText"), o.optLong("epochMillis"), o.optString("category"),
                                o.optString("receiptNumber"), o.optString("linkedDonationId"), o.optString("receiverName"),
                                o.optString("createdByUid"), o.optString("recordStatus", "ACTIVE")
                            )
                        )
                        restored++
                    }
                }
                root.optJSONArray("expenses")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertExpense(
                            ExpenseRecordEntity(
                                o.getString("id"), o.getString("description"), o.getDouble("amount"),
                                o.optString("dateText"), o.optLong("epochMillis"), o.optString("category"),
                                null, o.optString("enteredByName"), o.optString("createdByUid"),
                                o.optString("approvalStatus", ExpenseStatus.PENDING.name), o.optString("approvedByName"),
                                o.optString("approvedByUid"), o.optString("rejectionReason"), o.optString("projectId")
                            )
                        )
                        restored++
                    }
                }
                root.optJSONArray("notices")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertNotice(NoticeEntity(o.getString("id"), o.getString("title"), o.getString("description"), o.optString("category"), o.optString("dateText"), o.optString("timeText"), null, o.optString("createdBy")))
                        restored++
                    }
                }
                root.optJSONArray("events")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertEvent(MosqueEventEntity(o.getString("id"), o.optString("eventType", "JANAZA"), o.getString("title"), o.optString("secondaryName"), o.optString("addressOrVenue"), o.optString("dateText"), o.optString("timeText"), o.optString("details"), null, o.optString("createdBy")))
                        restored++
                    }
                }
                root.optJSONArray("projects")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertProject(ConstructionProjectEntity(o.getString("id"), o.getString("title"), o.optString("description"), o.optDouble("budget"), o.optDouble("collected"), o.optDouble("spent"), o.optInt("progressPercent")))
                        restored++
                    }
                }
                refreshPublicSummary()
                logAudit(actorUid, actorName, actorRole, "ব্যাকআপ রিস্টোর", "Backup", "", "${BanglaUtils.toBanglaDigits(restored)} টি রেকর্ড রিস্টোর হয়েছে")
                restored
            }
        }
}
