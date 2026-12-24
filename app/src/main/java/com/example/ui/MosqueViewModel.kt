package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.LocalAdminAuthHelper
import com.example.data.local.DevicePreferences
import com.example.data.local.MosqueDatabase
import com.example.data.model.*
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.SyncResult
import com.example.data.repository.FinancialSummary
import com.example.data.repository.MosqueRepository
import com.example.notifications.PrayerAlarmScheduler
import com.example.util.BanglaUtils
import com.example.util.CsvExcelHelper
import com.example.util.MediaStorageHelper
import com.example.util.PdfReceiptGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class MainTab(val labelBn: String) {
    HOME("হোম"),
    PRAYER("নামাজ"),
    RAMADAN("রোজা"),
    COMMUNITY("কমিটি"),
    GUIDE("তথ্য"),
    ADMIN("অ্যাডমিন")
}

enum class AdminSubScreen(val titleBn: String) {
    DASHBOARD("অ্যাডমিন ড্যাশবোর্ড"),
    DONATIONS("অনুদান ও রসিদ"),
    FINANCE("আয়-ব্যয় হিসাব"),
    REPORTS("রিপোর্ট ও চার্ট"),
    MUSALLIS("মুসল্লি তালিকা"),
    PEOPLE("কমিটি ও দায়িত্বপ্রাপ্ত"),
    NOTICES_EVENTS("নোটিশ, জানাজা ও মাহফিল"),
    CONSTRUCTION("নির্মাণ ও উন্নয়ন"),
    SIGNATURES("স্বাক্ষর ব্যবস্থাপনা"),
    ADMINS("অ্যাডমিন ও অডিট লগ"),
    RAMADAN("রোজা: সেহরি ও ইফতার"),
    SETTINGS_BACKUP("সেটিংস, সিঙ্ক ও ব্যাকআপ")
}

data class AdminSession(
    val firebaseUser: FirebaseUser? = null,
    val role: AdminRole? = null,
    val displayName: String = "",
    val email: String = "",
    val checkingRole: Boolean = false,
    val isLocalAuth: Boolean = false,
    val localUserId: String = ""
) {
    val isAuthorizedAdmin: Boolean get() = (firebaseUser != null || isLocalAuth) && role != null
    val sessionKey: String get() = firebaseUser?.uid ?: "local:$localUserId"
}

data class MosqueUiState(
    val currentTab: MainTab = MainTab.HOME,
    val adminSubScreen: AdminSubScreen = AdminSubScreen.DASHBOARD,
    val nowMillis: Long = System.currentTimeMillis(),
    val profile: MosqueProfileEntity = MosqueProfileEntity(),
    val prayerTimes: List<PrayerTimeEntity> = MosqueDatabase.defaultPrayerTimes(),
    val committee: List<CommitteeMemberEntity> = emptyList(),
    val advisory: List<AdvisoryMemberEntity> = emptyList(),
    val staff: List<ReligiousStaffEntity> = emptyList(),
    val notices: List<NoticeEntity> = emptyList(),
    val events: List<MosqueEventEntity> = emptyList(),
    val projects: List<ConstructionProjectEntity> = emptyList(),
    val admins: List<AdminAccountEntity> = emptyList(),
    val musallis: List<MusalliEntity> = emptyList(),
    val donations: List<DonationEntity> = emptyList(),
    val incomes: List<IncomeRecordEntity> = emptyList(),
    val expenses: List<ExpenseRecordEntity> = emptyList(),
    val signatures: List<SignatureAssetEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val summary: FinancialSummary = FinancialSummary(),
    val pendingSyncCount: Int = 0,
    val lastSyncMillis: Long = 0L,
    val lastBackupMillis: Long = 0L,
    val isSyncing: Boolean = false,
    val isOnline: Boolean = false,
    val darkModeOverride: Boolean? = null,
    val adminSession: AdminSession = AdminSession(),
    val localAdminConfigured: Boolean = false,
    val localAdminUserId: String = "",
    val toastMessage: String? = null,
    val lastCreatedDonation: DonationEntity? = null,
    val ramadanSchedule: RamadanScheduleConfig = defaultRamadanSchedule()
)

class MosqueViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = MosqueDatabase.getInstance(application)
    private val dao = db.mosqueDao()
    private val prefs = DevicePreferences(application)
    private val syncRepo = FirestoreSyncRepository(application, dao)
    val repository = MosqueRepository(application, dao, prefs, syncRepo)

    private val _uiState = MutableStateFlow(MosqueUiState())
    val uiState: StateFlow<MosqueUiState> = _uiState.asStateFlow()

    private val firebaseAuth: FirebaseAuth? = try {
        Firebase.auth
    } catch (_: Exception) {
        null
    }

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        if (user == null) {
            if (!_uiState.value.adminSession.isLocalAuth) {
                _uiState.update { it.copy(adminSession = AdminSession(), adminSubScreen = AdminSubScreen.DASHBOARD) }
            }
        } else {
            resolveRoleForUser(user)
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            if (prefs.localAdminUserIdFlow.first().isBlank()) {
                val salt = LocalAdminAuthHelper.generateSaltBase64()
                val hash = LocalAdminAuthHelper.hashPasswordBase64(
                    LocalAdminAuthHelper.DEFAULT_SHARED_PASSWORD,
                    salt
                )
                prefs.saveLocalAdminCredentials(
                    LocalAdminAuthHelper.DEFAULT_SHARED_USER_ID,
                    salt,
                    hash
                )
            }
            _uiState.update { it.copy(isOnline = repository.isOnline()) }
            if (repository.isOnline()) {
                repository.syncPublicOnly()
            }
        }
        firebaseAuth?.addAuthStateListener(authListener)
        observeDatabaseStreams()
        startClockTicker()
    }

    override fun onCleared() {
        super.onCleared()
        firebaseAuth?.removeAuthStateListener(authListener)
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                _uiState.update { it.copy(nowMillis = System.currentTimeMillis(), isOnline = repository.isOnline()) }
                delay(1000L)
            }
        }
    }

    private fun observeDatabaseStreams() {
        viewModelScope.launch {
            repository.profileFlow.collect { p ->
                if (p != null) _uiState.update { it.copy(profile = p) }
            }
        }
        viewModelScope.launch {
            repository.prayerTimesFlow.collect { list ->
                if (list.isNotEmpty()) _uiState.update { it.copy(prayerTimes = list) }
            }
        }
        viewModelScope.launch { repository.committeeFlow.collect { l -> _uiState.update { it.copy(committee = l) } } }
        viewModelScope.launch { repository.advisoryFlow.collect { l -> _uiState.update { it.copy(advisory = l) } } }
        viewModelScope.launch { repository.staffFlow.collect { l -> _uiState.update { it.copy(staff = l) } } }
        viewModelScope.launch { repository.noticesFlow.collect { l -> _uiState.update { it.copy(notices = l) } } }
        viewModelScope.launch { repository.eventsFlow.collect { l -> _uiState.update { it.copy(events = l) } } }
        viewModelScope.launch { repository.adminsFlow.collect { l -> _uiState.update { it.copy(admins = l) } } }
        viewModelScope.launch { repository.musallisFlow.collect { l -> _uiState.update { it.copy(musallis = l) } } }
        viewModelScope.launch { repository.signaturesFlow.collect { l -> _uiState.update { it.copy(signatures = l) } } }
        viewModelScope.launch { repository.auditLogsFlow.collect { l -> _uiState.update { it.copy(auditLogs = l) } } }
        viewModelScope.launch { repository.pendingSyncCountFlow.collect { c -> _uiState.update { it.copy(pendingSyncCount = c) } } }
        viewModelScope.launch { prefs.darkModeFlow.collect { d -> _uiState.update { it.copy(darkModeOverride = d) } } }
        viewModelScope.launch { prefs.lastSyncMillisFlow.collect { ms -> _uiState.update { it.copy(lastSyncMillis = ms) } } }
        viewModelScope.launch { prefs.lastBackupMillisFlow.collect { ms -> _uiState.update { it.copy(lastBackupMillis = ms) } } }
        viewModelScope.launch {
            prefs.ramadanScheduleJsonFlow.collect { raw ->
                _uiState.update { it.copy(ramadanSchedule = RamadanScheduleConfig.fromJsonOrDefault(raw)) }
            }
        }
        viewModelScope.launch {
            prefs.localAdminUserIdFlow.collect { id ->
                _uiState.update {
                    it.copy(
                        localAdminConfigured = id.isNotBlank(),
                        localAdminUserId = id
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                repository.donationsFlow,
                repository.incomeFlow,
                repository.expensesFlow,
                repository.projectsFlow
            ) { dons, incs, exps, projs ->
                val summary = repository.computeSummary(dons, incs, exps, projs)
                Quadruple(dons, incs, exps, Pair(projs, summary))
            }.collect { (dons, incs, exps, projSummary) ->
                _uiState.update {
                    it.copy(
                        donations = dons,
                        incomes = incs,
                        expenses = exps,
                        projects = projSummary.first,
                        summary = projSummary.second
                    )
                }
            }
        }
    }

    private fun resolveRoleForUser(user: FirebaseUser) {
        _uiState.update {
            it.copy(
                adminSession = AdminSession(
                    firebaseUser = user,
                    displayName = user.displayName ?: user.email.orEmpty(),
                    email = user.email.orEmpty(),
                    checkingRole = true
                )
            )
        }
        viewModelScope.launch {
            val role = repository.resolveLocalOrRemoteAdminRole(user.uid, user.email)
            val resolvedName = if (role == AdminRole.MAIN_ADMIN) MosqueConstants.MAIN_ADMIN_NAME else (user.displayName ?: user.email.orEmpty())
            _uiState.update {
                it.copy(
                    adminSession = AdminSession(
                        firebaseUser = user,
                        role = role,
                        displayName = resolvedName,
                        email = user.email.orEmpty(),
                        checkingRole = false
                    )
                )
            }
            if (role != null && repository.isOnline()) {
                syncNow()
            }
        }
    }

    fun refreshAuthState() {
        val user = firebaseAuth?.currentUser
        if (user != null) resolveRoleForUser(user)
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun openAdminScreen(screen: AdminSubScreen) {
        _uiState.update { it.copy(currentTab = MainTab.ADMIN, adminSubScreen = screen) }
    }

    fun popAdminToDashboard() {
        _uiState.update { it.copy(adminSubScreen = AdminSubScreen.DASHBOARD) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun clearLastCreatedDonation() {
        _uiState.update { it.copy(lastCreatedDonation = null) }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            val next = !(_uiState.value.darkModeOverride ?: false)
            prefs.setDarkMode(next)
        }
    }

    fun saveRamadanConfig(
        titleBn: String,
        subtitleBn: String,
        noticeBn: String,
        activeDay: Int
    ) {
        val current = _uiState.value.ramadanSchedule
        val updated = current.copy(
            titleBn = titleBn.trim().ifBlank { "পবিত্র মাহে রমজান" },
            subtitleBn = subtitleBn.trim(),
            noticeBn = noticeBn.trim(),
            activeDay = activeDay.coerceIn(1, 30),
            updatedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            prefs.saveRamadanScheduleJson(updated.toJson())
            _uiState.update { it.copy(ramadanSchedule = updated, toastMessage = "রোজার তথ্য সংরক্ষিত হয়েছে।") }
        }
    }

    fun setActiveRamadanDay(dayNumber: Int) {
        val current = _uiState.value.ramadanSchedule
        val updated = current.copy(
            activeDay = dayNumber.coerceIn(1, 30),
            updatedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            prefs.saveRamadanScheduleJson(updated.toJson())
            _uiState.update { it.copy(ramadanSchedule = updated, toastMessage = "দিন ${BanglaUtils.toBanglaDigits(dayNumber)} সক্রিয় করা হয়েছে।") }
        }
    }

    fun updateRamadanDay(updatedDay: RamadanDaySchedule) {
        val current = _uiState.value.ramadanSchedule
        val normalized = updatedDay.copy(
            sehriEnd24h = normalizeHhMm(updatedDay.sehriEnd24h, "05:00"),
            fajrAzan24h = normalizeHhMm(updatedDay.fajrAzan24h, "05:06"),
            iftar24h = normalizeHhMm(updatedDay.iftar24h, "18:05")
        )
        val newDays = current.days.map { if (it.dayNumber == normalized.dayNumber) normalized else it }
            .sortedBy { it.dayNumber }
        val updated = current.copy(days = newDays, updatedAtMillis = System.currentTimeMillis())
        viewModelScope.launch {
            prefs.saveRamadanScheduleJson(updated.toJson())
            _uiState.update { it.copy(ramadanSchedule = updated, toastMessage = "রোজা দিন ${BanglaUtils.toBanglaDigits(normalized.dayNumber)} আপডেট হয়েছে।") }
        }
    }

    fun shiftRamadanTimes(sehriDeltaMin: Int, iftarDeltaMin: Int) {
        val current = _uiState.value.ramadanSchedule
        val newDays = current.days.map { d ->
            val newSehri = if (sehriDeltaMin != 0) shiftHhMm(d.sehriEnd24h, sehriDeltaMin) else d.sehriEnd24h
            val newFajr = if (sehriDeltaMin != 0) shiftHhMm(d.fajrAzan24h, sehriDeltaMin) else d.fajrAzan24h
            val newIftar = if (iftarDeltaMin != 0) shiftHhMm(d.iftar24h, iftarDeltaMin) else d.iftar24h
            d.copy(sehriEnd24h = newSehri, fajrAzan24h = newFajr, iftar24h = newIftar)
        }
        val updated = current.copy(days = newDays, updatedAtMillis = System.currentTimeMillis())
        viewModelScope.launch {
            prefs.saveRamadanScheduleJson(updated.toJson())
            _uiState.update { it.copy(ramadanSchedule = updated, toastMessage = "সকল দিনের সময়সূচি সমন্বয় করা হয়েছে।") }
        }
    }

    fun resetRamadanSchedule() {
        val fresh = defaultRamadanSchedule().copy(updatedAtMillis = System.currentTimeMillis())
        viewModelScope.launch {
            prefs.saveRamadanScheduleJson(fresh.toJson())
            _uiState.update { it.copy(ramadanSchedule = fresh, toastMessage = "ডিফল্ট রোজার সময়সূচি ফিরিয়ে আনা হয়েছে।") }
        }
    }

    private fun actorUid(): String =
        _uiState.value.adminSession.firebaseUser?.uid
            ?: if (_uiState.value.adminSession.isLocalAuth) "local:${_uiState.value.adminSession.localUserId}" else ""
    private fun actorName(): String = _uiState.value.adminSession.displayName
    private fun actorRole(): AdminRole? = _uiState.value.adminSession.role

    fun setupLocalAdmin(
        userId: String,
        password: String,
        confirmPassword: String,
        actorLabel: String,
        onError: (String) -> Unit
    ) {
        val cleanId = userId.trim()
        when {
            cleanId.length < 3 -> {
                onError("ইউজার আইডি কমপক্ষে ৩ অক্ষরের হতে হবে।")
                return
            }
            password.length < 6 -> {
                onError("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।")
                return
            }
            password != confirmPassword -> {
                onError("দুটি পাসওয়ার্ড মেলেনি।")
                return
            }
        }
        viewModelScope.launch {
            val salt = LocalAdminAuthHelper.generateSaltBase64()
            val hash = LocalAdminAuthHelper.hashPasswordBase64(password, salt)
            prefs.saveLocalAdminCredentials(cleanId, salt, hash)
            _uiState.update {
                it.copy(
                    adminSession = AdminSession(
                        firebaseUser = null,
                        role = AdminRole.MAIN_ADMIN,
                        displayName = actorLabel.ifBlank { MosqueConstants.MAIN_ADMIN_NAME },
                        email = cleanId,
                        checkingRole = false,
                        isLocalAuth = true,
                        localUserId = cleanId
                    ),
                    adminSubScreen = AdminSubScreen.DASHBOARD,
                    localAdminConfigured = true,
                    localAdminUserId = cleanId,
                    toastMessage = "অ্যাডমিন আইডি ও পাসওয়ার্ড সংরক্ষিত হয়েছে এবং লগইন সম্পন্ন হয়েছে।"
                )
            }
        }
    }

    fun loginWithLocalCredentials(
        userId: String,
        password: String,
        actorLabel: String,
        onError: (String) -> Unit
    ) {
        val cleanId = userId.trim()
        if (cleanId.isBlank() || password.isBlank()) {
            onError("ইউজার আইডি এবং পাসওয়ার্ড উভয়ই লিখুন।")
            return
        }
        viewModelScope.launch {
            // Ensure default shared credential hash is ready even on immediate login tap
            if (prefs.localAdminUserIdFlow.first().isBlank()) {
                val salt = LocalAdminAuthHelper.generateSaltBase64()
                val hash = LocalAdminAuthHelper.hashPasswordBase64(
                    LocalAdminAuthHelper.DEFAULT_SHARED_PASSWORD,
                    salt
                )
                prefs.saveLocalAdminCredentials(
                    LocalAdminAuthHelper.DEFAULT_SHARED_USER_ID,
                    salt,
                    hash
                )
            }
            val ok = prefs.verifyLocalAdminCredentials(cleanId, password, LocalAdminAuthHelper::verifyPassword)
            if (!ok) {
                onError("ইউজার আইডি বা পাসওয়ার্ড সঠিক নয়।")
                return@launch
            }
            val displayLabel = if (actorLabel == "অ্যাডমিন") {
                "${MosqueConstants.MAIN_ADMIN_NAME} (অ্যাডমিন)"
            } else {
                actorLabel.ifBlank { MosqueConstants.MAIN_ADMIN_NAME }
            }
            _uiState.update {
                it.copy(
                    adminSession = AdminSession(
                        firebaseUser = null,
                        role = AdminRole.MAIN_ADMIN,
                        displayName = displayLabel,
                        email = cleanId,
                        checkingRole = false,
                        isLocalAuth = true,
                        localUserId = cleanId
                    ),
                    adminSubScreen = AdminSubScreen.DASHBOARD,
                    toastMessage = "স্বাগতম, $displayLabel"
                )
            }
        }
    }

    fun updateLocalAdminCredentials(
        currentPassword: String,
        newUserId: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (ok: Boolean, msg: String) -> Unit
    ) {
        val cleanId = newUserId.trim()
        when {
            cleanId.length < 3 -> {
                onResult(false, "নতুন ইউজার আইডি কমপক্ষে ৩ অক্ষরের হতে হবে।")
                return
            }
            newPassword.length < 6 -> {
                onResult(false, "নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।")
                return
            }
            newPassword != confirmPassword -> {
                onResult(false, "নতুন পাসওয়ার্ড দুটি মেলেনি।")
                return
            }
        }
        viewModelScope.launch {
            val configured = _uiState.value.localAdminConfigured
            if (configured) {
                val ok = prefs.verifyLocalAdminPasswordOnly(currentPassword, LocalAdminAuthHelper::verifyPassword)
                if (!ok) {
                    onResult(false, "বর্তমান পাসওয়ার্ড সঠিক নয়।")
                    return@launch
                }
            }
            val salt = LocalAdminAuthHelper.generateSaltBase64()
            val hash = LocalAdminAuthHelper.hashPasswordBase64(newPassword, salt)
            prefs.saveLocalAdminCredentials(cleanId, salt, hash)
            _uiState.update {
                it.copy(
                    localAdminConfigured = true,
                    localAdminUserId = cleanId,
                    adminSession = if (it.adminSession.isLocalAuth) {
                        it.adminSession.copy(localUserId = cleanId, email = cleanId)
                    } else it.adminSession
                )
            }
            onResult(true, "অ্যাডমিন আইডি ও পাসওয়ার্ড সফলভাবে আপডেট হয়েছে।")
        }
    }

    fun signOutAdmin() {
        _uiState.update {
            it.copy(
                adminSession = AdminSession(),
                adminSubScreen = AdminSubScreen.DASHBOARD,
                toastMessage = "লগআউট সম্পন্ন হয়েছে।"
            )
        }
    }

    // ---- Sync ----
    fun syncNow() {
        val role = actorRole()
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            if (role == null) {
                val res = repository.syncPublicOnly()
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        toastMessage = if (res.isSuccess) "তথ্য হালনাগাদ হয়েছে।" else "অফলাইন মোডে চলছে।"
                    )
                }
            } else {
                val result: SyncResult = repository.syncAll(role)
                val msg = when {
                    result.errorMessage != null && result.uploadedCount == 0 && result.downloadedCount == 0 ->
                        "সিঙ্ক ব্যর্থ: ${result.errorMessage}"
                    result.failedCount > 0 ->
                        "সিঙ্ক সম্পন্ন (আপলোড: ${result.uploadedCount}, ব্যর্থ: ${result.failedCount}) — পুনরায় চেষ্টা করুন।"
                    else ->
                        "সিঙ্ক সফল! আপলোড: ${result.uploadedCount}, ডাউনলোড: ${result.downloadedCount}"
                }
                _uiState.update { it.copy(isSyncing = false, toastMessage = msg) }
            }
        }
    }

    // ---- Prayer Times & Notification Toggles ----
    fun togglePrayerNotification(prayer: PrayerTimeEntity, isAzan: Boolean, enabled: Boolean) {
        viewModelScope.launch {
            val updated = if (isAzan) prayer.copy(azanNotifEnabled = enabled) else prayer.copy(jamaatNotifEnabled = enabled)
            repository.updatePrayerTime(updated, null, null, null, isLocalNotificationToggleOnly = true)
            PrayerAlarmScheduler.syncAlarms(getApplication(), dao.getPrayerTimesOnce())
            showMessage("${prayer.nameBn} ${if (isAzan) "আজান" else "জামাত"} নোটিফিকেশন ${if (enabled) "চালু" else "বন্ধ"} হয়েছে।")
        }
    }

    fun updatePrayerTime(prayer: PrayerTimeEntity, newAzan: String, newJamaat: String) {
        val role = actorRole() ?: return showMessage("লগইন করুন")
        if (!role.canPublishNotice) return showMessage("সময় পরিবর্তনের অনুমতি নেই")
        viewModelScope.launch {
            val updated = prayer.copy(azanTime = newAzan.trim(), jamaatTime = newJamaat.trim())
            repository.updatePrayerTime(updated, actorUid(), actorName(), role)
            PrayerAlarmScheduler.syncAlarms(getApplication(), dao.getPrayerTimesOnce())
            showMessage("${prayer.nameBn}-এর সময়সূচি আপডেট হয়েছে।")
        }
    }

    // ---- Mosque Profile ----
    fun saveProfile(name: String, address: String, rebuiltYear: String, phone: String, email: String, mapsUrl: String, logoPath: String?) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            val current = _uiState.value.profile
            val updated = current.copy(
                name = name.trim().ifBlank { MosqueConstants.MOSQUE_NAME_BN },
                address = address.trim().ifBlank { MosqueConstants.MOSQUE_ADDRESS_BN },
                rebuiltYear = rebuiltYear.trim().ifBlank { MosqueConstants.MOSQUE_REBUILT_YEAR },
                contactPhone = phone.trim(),
                contactEmail = email.trim(),
                mapsUrl = mapsUrl.trim().ifBlank { MosqueConstants.DEFAULT_MAPS_QUERY },
                logoLocalPath = logoPath ?: current.logoLocalPath
            )
            repository.updateMosqueProfile(updated, actorUid(), actorName(), role)
                .onSuccess { showMessage("মসজিদের তথ্য সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "সংরক্ষণ ব্যর্থ") }
        }
    }

    // ---- Committee / Advisory / Staff ----
    fun saveCommittee(item: CommitteeMemberEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveCommitteeMember(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("কমিটি সদস্য সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun deleteCommittee(item: CommitteeMemberEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.removeCommitteeMember(item.id, item.name, actorUid(), actorName(), role)
                .onSuccess { showMessage("সদস্য অপসারণ করা হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun saveAdvisory(item: AdvisoryMemberEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveAdvisoryMember(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("উপদেষ্টা সদস্য সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "সর্বোচ্চ ৫ জন যুক্ত করা যাবে") }
        }
    }

    fun deleteAdvisory(item: AdvisoryMemberEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.removeAdvisoryMember(item.id, item.name, actorUid(), actorName(), role)
                .onSuccess { showMessage("উপদেষ্টা অপসারণ করা হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun saveStaff(item: ReligiousStaffEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveReligiousStaff(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("তথ্য সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    // ---- Musallis ----
    fun saveMusalli(item: MusalliEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveMusalli(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("মুসল্লি তথ্য সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun deleteMusalli(item: MusalliEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.deleteMusalli(item.id, item.name, actorUid(), actorName(), role)
                .onSuccess { showMessage("মুসল্লি তালিকা থেকে বাদ দেওয়া হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun importMusallis(items: List<MusalliEntity>) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.bulkImportMusallis(items, actorUid(), actorName(), role)
                .onSuccess { count -> showMessage("$count জন নতুন মুসল্লি ইমপোর্ট হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ইমপোর্ট ব্যর্থ") }
        }
    }

    // ---- Donations & Receipts ----
    fun addDonation(
        donorName: String, fatherName: String, address: String, phone: String,
        amount: Double, category: String, note: String, projectId: String
    ) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.createDonationWithReceipt(
                donorName, fatherName, address, phone, amount, category, note, projectId,
                actorUid(), actorName(), role
            ).onSuccess { created ->
                _uiState.update {
                    it.copy(lastCreatedDonation = created, toastMessage = "রসিদ তৈরি হয়েছে: ${created.receiptNumber}")
                }
            }.onFailure { showMessage(it.message ?: "অনুদান সংরক্ষণ ব্যর্থ") }
        }
    }

    fun requestCancelReceipt(donationId: String, reason: String) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.requestReceiptCancel(donationId, reason, actorUid(), actorName(), role)
                .onSuccess { showMessage("রসিদ বাতিলের আবেদন Main Admin-এর কাছে পাঠানো হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun decideCancelReceipt(donationId: String, approve: Boolean, reason: String) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.approveReceiptCancel(donationId, approve, reason, actorUid(), actorName(), role)
                .onSuccess { showMessage(if (approve) "রসিদ বাতিল করা হয়েছে (ইতিহাস সংরক্ষিত)।" else "আবেদন প্রত্যাখ্যান করা হয়েছে।") }
                .onFailure { showMessage(it.message ?: "অনুমতি নেই") }
        }
    }

    // ---- Income & Expense ----
    fun addIncome(description: String, amount: Double, category: String) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.addDirectIncome(description, amount, category, actorUid(), actorName(), role)
                .onSuccess { showMessage("আয় এন্ট্রি সফল হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun addExpense(description: String, amount: Double, category: String, voucherPath: String?, projectId: String) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.addExpenseEntry(description, amount, category, voucherPath, projectId, actorUid(), actorName(), role)
                .onSuccess { showMessage("ব্যয় এন্ট্রি হয়েছে (সভাপতির অনুমোদনের অপেক্ষায়)।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun reviewExpense(expenseId: String, approve: Boolean, reason: String) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.reviewExpense(expenseId, approve, reason, actorUid(), actorName(), role)
                .onSuccess { showMessage(if (approve) "ব্যয় অনুমোদিত হয়েছে।" else "ব্যয় প্রত্যাখ্যাত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "অনুমোদনের অনুমতি নেই") }
        }
    }

    // ---- Notices, Events & Projects ----
    fun saveNotice(item: NoticeEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveNotice(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("নোটিশ প্রকাশিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun deleteNotice(item: NoticeEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.removeNotice(item.id, item.title, actorUid(), actorName(), role)
                .onSuccess { showMessage("নোটিশ মুছে ফেলা হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun saveEvent(item: MosqueEventEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveEvent(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("ঘোষণা প্রকাশিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun deleteEvent(item: MosqueEventEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.removeEvent(item.id, item.title, actorUid(), actorName(), role)
                .onSuccess { showMessage("ঘোষণা অপসারণ হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    fun saveProject(item: ConstructionProjectEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveProject(item, actorUid(), actorName(), role)
                .onSuccess { showMessage("প্রকল্পের তথ্য সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "ত্রুটি") }
        }
    }

    // ---- Admins & Signatures ----
    fun saveAdminAccount(account: AdminAccountEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveAdminAccount(account, actorUid(), actorName(), role)
                .onSuccess { showMessage("অ্যাডমিন অ্যাকাউন্ট সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "অনুমতি নেই") }
        }
    }

    fun saveSignature(asset: SignatureAssetEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.saveSignature(asset, actorUid(), actorName(), role)
                .onSuccess { showMessage("স্বাক্ষর সংরক্ষিত হয়েছে।") }
                .onFailure { showMessage(it.message ?: "অনুমতি নেই") }
        }
    }

    fun deleteSignature(asset: SignatureAssetEntity) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            repository.removeSignature(asset.id, asset.label, actorUid(), actorName(), role)
                .onSuccess { showMessage("স্বাক্ষর মুছে ফেলা হয়েছে।") }
                .onFailure { showMessage(it.message ?: "অনুমতি নেই") }
        }
    }

    // ---- Export / Backup / Restore Helpers ----
    fun generateAndActionReceiptPdf(context: Context, donation: DonationEntity, print: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = PdfReceiptGenerator.generateDonationReceiptPdf(context, _uiState.value.profile, donation, _uiState.value.signatures)
            withContext(Dispatchers.Main) {
                if (print) PdfReceiptGenerator.printPdfFile(context, file, "Receipt_${donation.receiptNumber}")
                else PdfReceiptGenerator.shareFile(context, file, "application/pdf", "রসিদ PDF শেয়ার করুন")
            }
        }
    }

    fun exportFinancialPdf(context: Context, print: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val s = _uiState.value
            val file = PdfReceiptGenerator.generateFinancialReportPdf(context, s.profile, s.summary, s.donations, s.expenses)
            withContext(Dispatchers.Main) {
                if (print) PdfReceiptGenerator.printPdfFile(context, file, "Mosque_Financial_Report")
                else PdfReceiptGenerator.shareFile(context, file, "application/pdf", "আর্থিক রিপোর্ট PDF শেয়ার করুন")
            }
        }
    }

    fun exportMusalliPdf(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val s = _uiState.value
            val file = PdfReceiptGenerator.generateMusalliDirectoryPdf(context, s.profile, s.musallis)
            withContext(Dispatchers.Main) {
                PdfReceiptGenerator.shareFile(context, file, "application/pdf", "মুসল্লি তালিকা PDF শেয়ার করুন")
            }
        }
    }

    fun exportNoticePdf(context: Context, notice: NoticeEntity, print: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = PdfReceiptGenerator.generateNoticePdf(context, notice)
            withContext(Dispatchers.Main) {
                if (print) PdfReceiptGenerator.printPdfFile(context, file, "Notice_${notice.id}")
                else PdfReceiptGenerator.shareFile(context, file, "application/pdf", "নোটিশ PDF শেয়ার করুন")
            }
        }
    }

    fun exportMusalliXlsx(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = MediaStorageHelper.getExportCacheFile(context, "musalli_export.xlsx")
            CsvExcelHelper.exportMusallisXlsxFile(file, _uiState.value.musallis)
            withContext(Dispatchers.Main) {
                PdfReceiptGenerator.shareFile(
                    context,
                    file,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Excel (.xlsx) শেয়ার করুন"
                )
            }
        }
    }

    fun exportMusalliCsv(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val csv = CsvExcelHelper.exportMusallisCsv(_uiState.value.musallis)
            val file = MediaStorageHelper.getExportCacheFile(context, "musalli_export.csv")
            file.writeText(csv, Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                PdfReceiptGenerator.shareFile(context, file, "text/csv", "Excel CSV শেয়ার করুন")
            }
        }
    }

    fun exportFinanceCsv(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val s = _uiState.value
            val csv = CsvExcelHelper.exportFinancialReportCsv(s.donations, s.incomes, s.expenses)
            val file = MediaStorageHelper.getExportCacheFile(context, "finance_report.csv")
            file.writeText(csv, Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                PdfReceiptGenerator.shareFile(context, file, "text/csv", "হিসাব Excel CSV শেয়ার করুন")
            }
        }
    }

    fun exportJsonBackup(context: Context) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            val file = withContext(Dispatchers.IO) {
                MediaStorageHelper.getExportCacheFile(context, "mosque_backup_${System.currentTimeMillis()}.json")
                    .also { it.writeText(json, Charsets.UTF_8) }
            }
            PdfReceiptGenerator.shareFile(context, file, "application/json", "JSON ব্যাকআপ সংরক্ষণ করুন")
            showMessage("JSON ব্যাকআপ প্রস্তুত হয়েছে।")
        }
    }

    fun restoreJsonBackup(context: Context, uri: Uri) {
        val role = actorRole() ?: return
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            } ?: return@launch showMessage("ফাইল পড়া যায়নি।")
            repository.restoreBackupJson(json, actorUid(), actorName(), role)
                .onSuccess { n -> showMessage("সফলভাবে $n টি রেকর্ড রিস্টোর হয়েছে।") }
                .onFailure { showMessage("রিস্টোর ব্যর্থ: ${it.message}") }
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
