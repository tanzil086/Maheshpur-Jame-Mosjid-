package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.MosqueDao
import com.example.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
data class SyncResult(
    val uploadedCount: Int = 0,
    val downloadedCount: Int = 0,
    val failedCount: Int = 0,
    val errorMessage: String? = null
)

class FirestoreSyncRepository(
    private val dbOrNull: FirebaseFirestore?,
    private val dao: MosqueDao
) {
    constructor(context: Context, dao: MosqueDao) : this(
        dbOrNull = try {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        } catch (_: Exception) {
            null
        },
        dao = dao
    )

    private val auth get() = try { Firebase.auth } catch (_: Exception) { null }

    private fun requireUserId(): String = auth?.currentUser?.uid
        ?: throw IllegalStateException("Firestore sync requires Google Sign-In.")

    suspend fun resolveRemoteAdminRole(uid: String, email: String?): AdminRole? {
        if (email != null && email.equals(MosqueConstants.MAIN_ADMIN_EMAIL, ignoreCase = true)) {
            return AdminRole.MAIN_ADMIN
        }
        val db = dbOrNull ?: return null
        return try {
            val doc = db.collection("admins").document(uid).get().await()
            if (doc.exists() && (doc.getBoolean("active") == true)) {
                AdminRole.fromRaw(doc.getString("role"))
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            null
        }
    }

    suspend fun pullPublicData(): Result<Int> {
        val db = dbOrNull ?: return Result.failure(
            IllegalStateException("Firebase কনফিগার করা নেই (অফলাইন মোড চালু আছে)।")
        )
        var count = 0
        return try {
            // Mosque profile
            val profileSnap = db.collection("mosque_config").document("profile").get().await()
            if (profileSnap.exists()) {
                val local = dao.getProfileOnce() ?: MosqueProfileEntity()
                val updated = local.copy(
                    name = profileSnap.getString("name") ?: local.name,
                    address = profileSnap.getString("address") ?: local.address,
                    rebuiltYear = profileSnap.getString("rebuiltYear") ?: local.rebuiltYear,
                    contactPhone = profileSnap.getString("contactPhone") ?: local.contactPhone,
                    contactEmail = profileSnap.getString("contactEmail") ?: local.contactEmail,
                    mapsUrl = profileSnap.getString("mapsUrl") ?: local.mapsUrl,
                    publicMonthlyIncome = (profileSnap.get("publicMonthlyIncome") as? Number)?.toDouble() ?: local.publicMonthlyIncome,
                    publicMonthlyExpense = (profileSnap.get("publicMonthlyExpense") as? Number)?.toDouble() ?: local.publicMonthlyExpense,
                    publicBalance = (profileSnap.get("publicBalance") as? Number)?.toDouble() ?: local.publicBalance,
                    publicConstructionFund = (profileSnap.get("publicConstructionFund") as? Number)?.toDouble() ?: local.publicConstructionFund,
                    syncStatus = SyncStatus.SYNCED.name
                )
                dao.upsertProfile(updated)
                count++
            }

            // Prayer times
            val prayers = db.collection("prayer_times").get().await()
            val localPrayerMap = dao.getPrayerTimesOnce().associateBy { it.prayerKey }
            for (doc in prayers.documents) {
                val key = doc.getString("prayerKey") ?: doc.id
                val existing = localPrayerMap[key]
                dao.upsertPrayerTime(
                    PrayerTimeEntity(
                        prayerKey = key,
                        nameBn = doc.getString("nameBn") ?: PrayerKey.fromRaw(key).nameBn,
                        azanTime = doc.getString("azanTime") ?: existing?.azanTime ?: "05:15",
                        jamaatTime = doc.getString("jamaatTime") ?: existing?.jamaatTime ?: "05:40",
                        sortOrder = (doc.get("sortOrder") as? Number)?.toInt() ?: existing?.sortOrder ?: 1,
                        azanNotifEnabled = existing?.azanNotifEnabled ?: false,
                        jamaatNotifEnabled = existing?.jamaatNotifEnabled ?: false,
                        syncStatus = SyncStatus.SYNCED.name
                    )
                )
                count++
            }

            // Committee
            val localCommittee = dao.getCommitteeOnce().associateBy { it.id }
            for (doc in db.collection("committee_members").get().await().documents) {
                if (localCommittee[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertCommitteeMember(
                    CommitteeMemberEntity(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        roleTitle = doc.getString("roleTitle").orEmpty(),
                        phone = doc.getString("phone").orEmpty(),
                        photoLocalPath = localCommittee[doc.id]?.photoLocalPath,
                        sortOrder = (doc.get("sortOrder") as? Number)?.toInt() ?: 10,
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                count++
            }

            // Advisory
            val localAdvisory = dao.getAdvisoryOnce().associateBy { it.id }
            for (doc in db.collection("advisory_members").get().await().documents) {
                if (localAdvisory[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertAdvisoryMember(
                    AdvisoryMemberEntity(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        phone = doc.getString("phone").orEmpty(),
                        note = doc.getString("note").orEmpty(),
                        photoLocalPath = localAdvisory[doc.id]?.photoLocalPath,
                        sortOrder = (doc.get("sortOrder") as? Number)?.toInt() ?: 1,
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                count++
            }

            // Religious Staff
            val localStaff = dao.getReligiousStaffOnce().associateBy { it.id }
            for (doc in db.collection("religious_staff").get().await().documents) {
                if (localStaff[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertReligiousStaff(
                    ReligiousStaffEntity(
                        id = doc.id,
                        staffType = doc.getString("staffType") ?: "KHATIB",
                        name = doc.getString("name").orEmpty(),
                        phone = doc.getString("phone").orEmpty(),
                        bio = doc.getString("bio").orEmpty(),
                        photoLocalPath = localStaff[doc.id]?.photoLocalPath,
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                count++
            }

            // Notices
            val localNotices = dao.getNoticesOnce().associateBy { it.id }
            for (doc in db.collection("notices").get().await().documents) {
                if (localNotices[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertNotice(
                    NoticeEntity(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        category = doc.getString("category").orEmpty(),
                        dateText = doc.getString("dateText").orEmpty(),
                        timeText = doc.getString("timeText").orEmpty(),
                        posterLocalPath = localNotices[doc.id]?.posterLocalPath,
                        createdBy = doc.getString("createdBy").orEmpty(),
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                count++
            }

            // Events
            val localEvents = dao.getEventsOnce().associateBy { it.id }
            for (doc in db.collection("events").get().await().documents) {
                if (localEvents[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertEvent(
                    MosqueEventEntity(
                        id = doc.id,
                        eventType = doc.getString("eventType") ?: MosqueEventType.JANAZA.name,
                        title = doc.getString("title").orEmpty(),
                        secondaryName = doc.getString("secondaryName").orEmpty(),
                        addressOrVenue = doc.getString("addressOrVenue").orEmpty(),
                        dateText = doc.getString("dateText").orEmpty(),
                        timeText = doc.getString("timeText").orEmpty(),
                        details = doc.getString("details").orEmpty(),
                        posterLocalPath = localEvents[doc.id]?.posterLocalPath,
                        createdBy = doc.getString("createdBy").orEmpty(),
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                count++
            }

            // Construction projects
            val localProjects = dao.getProjectsOnce().associateBy { it.id }
            for (doc in db.collection("construction_projects").get().await().documents) {
                if (localProjects[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertProject(
                    ConstructionProjectEntity(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        budget = (doc.get("budget") as? Number)?.toDouble() ?: 0.0,
                        collected = (doc.get("collected") as? Number)?.toDouble() ?: 0.0,
                        spent = (doc.get("spent") as? Number)?.toDouble() ?: 0.0,
                        progressPercent = (doc.get("progressPercent") as? Number)?.toInt() ?: 0,
                        photoLocalPath = localProjects[doc.id]?.photoLocalPath,
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                count++
            }

            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "public_mosque")
            Result.failure(e)
        }
    }

    suspend fun syncAllForAdmin(role: AdminRole): SyncResult {
        val db = dbOrNull ?: return SyncResult(
            errorMessage = "Firebase কনফিগার করা নেই। অ্যাপটি অফলাইন মোডে চলছে।"
        )
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return SyncResult(errorMessage = "ক্লাউড সিঙ্ক করতে Google অ্যাকাউন্টে লগইন করুন।")
        }

        var uploaded = 0
        var downloaded = 0
        var failed = 0
        var firstError: String? = null

        fun recordFailure(op: OperationType, path: String, e: Exception) {
            failed++
            if (firstError == null) firstError = e.localizedMessage ?: "সিঙ্ক ব্যর্থ হয়েছে"
            handleFirestoreError(e, op, path)
        }

        // Push Mosque profile
        dao.getProfileOnce()?.takeIf { it.syncStatus != SyncStatus.SYNCED.name }?.let { p ->
            val path = "mosque_config/profile"
            try {
                val payload = mapOf(
                    "name" to p.name.take(200),
                    "address" to p.address.take(400),
                    "rebuiltYear" to p.rebuiltYear.take(50),
                    "contactPhone" to p.contactPhone.take(40),
                    "contactEmail" to p.contactEmail.take(150),
                    "mapsUrl" to p.mapsUrl.take(500),
                    "publicMonthlyIncome" to p.publicMonthlyIncome,
                    "publicMonthlyExpense" to p.publicMonthlyExpense,
                    "publicBalance" to p.publicBalance,
                    "publicConstructionFund" to p.publicConstructionFund,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("mosque_config").document("profile").set(payload).await()
                dao.upsertProfile(p.copy(syncStatus = SyncStatus.SYNCED.name))
                uploaded++
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                dao.upsertProfile(p.copy(syncStatus = SyncStatus.FAILED.name))
                recordFailure(OperationType.WRITE, path, e)
            }
        }

        // Push Prayer times
        if (role.canPublishNotice) {
            for (pt in dao.getPrayerTimesOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                val path = "prayer_times/${pt.prayerKey}"
                try {
                    val payload = mapOf(
                        "prayerKey" to pt.prayerKey,
                        "nameBn" to pt.nameBn,
                        "azanTime" to pt.azanTime,
                        "jamaatTime" to pt.jamaatTime,
                        "sortOrder" to pt.sortOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    db.collection("prayer_times").document(pt.prayerKey).set(payload).await()
                    dao.upsertPrayerTime(pt.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertPrayerTime(pt.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, path, e)
                }
            }
        }

        // Push Committee / Advisory / Staff / Musallis
        if (role.canManagePeople) {
            for (m in dao.getCommitteeOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                try {
                    val docRef = db.collection("committee_members").document(m.id)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "name" to m.name.take(120),
                        "roleTitle" to m.roleTitle.take(100),
                        "phone" to m.phone.take(40),
                        "sortOrder" to m.sortOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                    dao.upsertCommitteeMember(m.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertCommitteeMember(m.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, "committee_members/${m.id}", e)
                }
            }
            for (m in dao.getAdvisoryOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                try {
                    val docRef = db.collection("advisory_members").document(m.id)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "name" to m.name.take(120),
                        "phone" to m.phone.take(40),
                        "note" to m.note.take(200),
                        "sortOrder" to m.sortOrder.coerceIn(0, 5),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                    dao.upsertAdvisoryMember(m.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertAdvisoryMember(m.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, "advisory_members/${m.id}", e)
                }
            }
            for (s in dao.getReligiousStaffOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                try {
                    val docRef = db.collection("religious_staff").document(s.id)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "staffType" to s.staffType,
                        "name" to s.name.take(120),
                        "phone" to s.phone.take(40),
                        "bio" to s.bio.take(600),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                    dao.upsertReligiousStaff(s.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertReligiousStaff(s.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, "religious_staff/${s.id}", e)
                }
            }
            for (mu in dao.getMusallisOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                try {
                    val docRef = db.collection("musallis").document(mu.id)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "name" to mu.name.take(120),
                        "fatherName" to mu.fatherName.take(120),
                        "address" to mu.address.take(300),
                        "phone" to mu.phone.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                    dao.upsertMusalli(mu.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertMusalli(mu.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, "musallis/${mu.id}", e)
                }
            }
        }

        // Push Notices & Events
        if (role.canPublishNotice) {
            for (n in dao.getNoticesOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                try {
                    val docRef = db.collection("notices").document(n.id)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "title" to n.title.take(200),
                        "description" to n.description.take(2000),
                        "category" to n.category.take(80),
                        "dateText" to n.dateText.take(60),
                        "timeText" to n.timeText.take(60),
                        "createdBy" to n.createdBy.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                    dao.upsertNotice(n.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertNotice(n.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, "notices/${n.id}", e)
                }
            }
            for (ev in dao.getEventsOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
                try {
                    val docRef = db.collection("events").document(ev.id)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "eventType" to ev.eventType,
                        "title" to ev.title.take(200),
                        "secondaryName" to ev.secondaryName.take(200),
                        "addressOrVenue" to ev.addressOrVenue.take(300),
                        "dateText" to ev.dateText.take(60),
                        "timeText" to ev.timeText.take(60),
                        "details" to ev.details.take(1500),
                        "createdBy" to ev.createdBy.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                    dao.upsertEvent(ev.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    dao.upsertEvent(ev.copy(syncStatus = SyncStatus.FAILED.name))
                    recordFailure(OperationType.WRITE, "events/${ev.id}", e)
                }
            }
        }

        // Push Construction projects
        for (pr in dao.getProjectsOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
            try {
                val docRef = db.collection("construction_projects").document(pr.id)
                val snap = docRef.get().await()
                val payload = mutableMapOf<String, Any>(
                    "title" to pr.title.take(200),
                    "description" to pr.description.take(2000),
                    "budget" to pr.budget.coerceAtLeast(0.0),
                    "collected" to pr.collected.coerceAtLeast(0.0),
                    "spent" to pr.spent.coerceAtLeast(0.0),
                    "progressPercent" to pr.progressPercent.coerceIn(0, 100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                if (snap.exists()) docRef.update(payload).await() else docRef.set(payload).await()
                dao.upsertProject(pr.copy(syncStatus = SyncStatus.SYNCED.name))
                uploaded++
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                dao.upsertProject(pr.copy(syncStatus = SyncStatus.FAILED.name))
                recordFailure(OperationType.WRITE, "construction_projects/${pr.id}", e)
            }
        }

        // Push Donations (Create / Cancel-request / Cancel-approve)
        for (d in dao.getDonationsOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
            try {
                val docRef = db.collection("donations").document(d.id)
                val snap = docRef.get().await()
                if (!snap.exists() && role.canManageFinance) {
                    val payload = mapOf(
                        "receiptNumber" to d.receiptNumber.take(80),
                        "donorName" to d.donorName.take(120),
                        "fatherName" to d.fatherName.take(120),
                        "address" to d.address.take(300),
                        "phone" to d.phone.take(40),
                        "amount" to d.amount,
                        "dateText" to d.dateText.take(60),
                        "epochMillis" to d.epochMillis,
                        "category" to d.category.take(80),
                        "note" to d.note.take(500),
                        "receiverName" to d.receiverName.take(120),
                        "createdByUid" to uid,
                        "receiptStatus" to "ACTIVE",
                        "cancelReason" to d.cancelReason.take(500),
                        "cancelRequestedBy" to d.cancelRequestedBy.take(120),
                        "cancelApprovedBy" to d.cancelApprovedBy.take(120),
                        "projectId" to d.projectId.take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                    dao.upsertDonation(d.copy(createdByUid = uid, syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } else if (snap.exists() && role == AdminRole.MAIN_ADMIN) {
                    docRef.update(
                        mapOf(
                            "receiptStatus" to d.receiptStatus,
                            "cancelReason" to d.cancelReason.take(500),
                            "cancelRequestedBy" to d.cancelRequestedBy.take(120),
                            "cancelApprovedBy" to d.cancelApprovedBy.take(120),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    dao.upsertDonation(d.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } else if (snap.exists() && role == AdminRole.CASHIER && d.receiptStatus == ReceiptStatus.CANCEL_REQUESTED.name) {
                    docRef.update(
                        mapOf(
                            "receiptStatus" to d.receiptStatus,
                            "cancelReason" to d.cancelReason.take(500),
                            "cancelRequestedBy" to d.cancelRequestedBy.take(120),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    dao.upsertDonation(d.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                dao.upsertDonation(d.copy(syncStatus = SyncStatus.FAILED.name))
                recordFailure(OperationType.WRITE, "donations/${d.id}", e)
            }
        }

        // Push Income
        for (inc in dao.getIncomeOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
            try {
                val docRef = db.collection("income_records").document(inc.id)
                val snap = docRef.get().await()
                if (!snap.exists() && role.canManageFinance) {
                    val payload = mapOf(
                        "description" to inc.description.take(300),
                        "amount" to inc.amount,
                        "dateText" to inc.dateText.take(60),
                        "epochMillis" to inc.epochMillis,
                        "category" to inc.category.take(80),
                        "receiptNumber" to inc.receiptNumber.take(80),
                        "receiverName" to inc.receiverName.take(120),
                        "createdByUid" to uid,
                        "recordStatus" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                    dao.upsertIncome(inc.copy(createdByUid = uid, syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } else if (snap.exists() && role == AdminRole.MAIN_ADMIN) {
                    docRef.update(
                        mapOf(
                            "recordStatus" to inc.recordStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    dao.upsertIncome(inc.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                dao.upsertIncome(inc.copy(syncStatus = SyncStatus.FAILED.name))
                recordFailure(OperationType.WRITE, "income_records/${inc.id}", e)
            }
        }

        // Push Expenses
        for (exp in dao.getExpensesOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
            try {
                val docRef = db.collection("expense_records").document(exp.id)
                val snap = docRef.get().await()
                if (!snap.exists() && role.canManageFinance) {
                    val payload = mapOf(
                        "description" to exp.description.take(300),
                        "amount" to exp.amount,
                        "dateText" to exp.dateText.take(60),
                        "epochMillis" to exp.epochMillis,
                        "category" to exp.category.take(80),
                        "enteredByName" to exp.enteredByName.take(120),
                        "createdByUid" to uid,
                        "approvalStatus" to "PENDING",
                        "approvedByName" to exp.approvedByName.take(120),
                        "approvedByUid" to exp.approvedByUid.take(128),
                        "rejectionReason" to exp.rejectionReason.take(400),
                        "projectId" to exp.projectId.take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                    dao.upsertExpense(exp.copy(createdByUid = uid, syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } else if (snap.exists() && role.canApproveExpense &&
                    exp.approvalStatus in listOf(ExpenseStatus.APPROVED.name, ExpenseStatus.REJECTED.name)
                ) {
                    docRef.update(
                        mapOf(
                            "approvalStatus" to exp.approvalStatus,
                            "approvedByName" to exp.approvedByName.take(120),
                            "approvedByUid" to uid,
                            "rejectionReason" to exp.rejectionReason.take(400),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    dao.upsertExpense(exp.copy(approvedByUid = uid, syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                dao.upsertExpense(exp.copy(syncStatus = SyncStatus.FAILED.name))
                recordFailure(OperationType.WRITE, "expense_records/${exp.id}", e)
            }
        }

        // Push Audit logs (append-only)
        for (log in dao.getAuditLogsOnce().filter { it.syncStatus != SyncStatus.SYNCED.name }) {
            try {
                val docRef = db.collection("audit_logs").document(log.id)
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    val payload = mapOf(
                        "actorUid" to uid,
                        "actorName" to log.actorName.take(120),
                        "actorRole" to log.actorRole.take(40),
                        "action" to log.action.take(100),
                        "targetType" to log.targetType.take(80),
                        "targetId" to log.targetId.take(128),
                        "details" to log.details.take(600),
                        "epochMillis" to log.epochMillis,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                }
                dao.insertAuditLog(log.copy(syncStatus = SyncStatus.SYNCED.name))
                uploaded++
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                recordFailure(OperationType.CREATE, "audit_logs/${log.id}", e)
            }
        }

        // Push Admin accounts if Main Admin
        if (role.canManageAdmins) {
            for (adm in dao.getAdminsOnce().filter { it.syncStatus != SyncStatus.SYNCED.name && it.uid.isNotBlank() }) {
                try {
                    val docRef = db.collection("admins").document(adm.uid)
                    val snap = docRef.get().await()
                    val payload = mutableMapOf<String, Any>(
                        "uid" to adm.uid.take(128),
                        "email" to adm.email.take(160),
                        "displayName" to adm.displayName.take(120),
                        "designation" to adm.designation.take(120),
                        "role" to adm.role,
                        "active" to adm.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) payload["createdAt"] = FieldValue.serverTimestamp()
                    if (snap.exists()) docRef.update(payload).await() else docRef.set(payload, SetOptions.merge()).await()
                    dao.upsertAdmin(adm.copy(syncStatus = SyncStatus.SYNCED.name))
                    uploaded++
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    recordFailure(OperationType.WRITE, "admins/${adm.uid}", e)
                }
            }
        }

        // Pull latest public + admin records
        pullPublicData().onSuccess { downloaded += it }.onFailure {
            if (firstError == null) firstError = it.localizedMessage
        }

        try {
            val localMusallis = dao.getMusallisOnce().associateBy { it.id }
            for (doc in db.collection("musallis").get().await().documents) {
                if (localMusallis[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertMusalli(
                    MusalliEntity(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        fatherName = doc.getString("fatherName").orEmpty(),
                        address = doc.getString("address").orEmpty(),
                        phone = doc.getString("phone").orEmpty(),
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                downloaded++
            }
            val localDonations = dao.getDonationsOnce().associateBy { it.id }
            for (doc in db.collection("donations").get().await().documents) {
                if (localDonations[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertDonation(
                    DonationEntity(
                        id = doc.id,
                        receiptNumber = doc.getString("receiptNumber").orEmpty(),
                        donorName = doc.getString("donorName").orEmpty(),
                        fatherName = doc.getString("fatherName").orEmpty(),
                        address = doc.getString("address").orEmpty(),
                        phone = doc.getString("phone").orEmpty(),
                        amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                        dateText = doc.getString("dateText").orEmpty(),
                        epochMillis = (doc.get("epochMillis") as? Number)?.toLong() ?: System.currentTimeMillis(),
                        category = doc.getString("category").orEmpty(),
                        note = doc.getString("note").orEmpty(),
                        receiverName = doc.getString("receiverName").orEmpty(),
                        createdByUid = doc.getString("createdByUid").orEmpty(),
                        receiptStatus = doc.getString("receiptStatus") ?: ReceiptStatus.ACTIVE.name,
                        cancelReason = doc.getString("cancelReason").orEmpty(),
                        cancelRequestedBy = doc.getString("cancelRequestedBy").orEmpty(),
                        cancelApprovedBy = doc.getString("cancelApprovedBy").orEmpty(),
                        projectId = doc.getString("projectId").orEmpty(),
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                downloaded++
            }
            val localIncome = dao.getIncomeOnce().associateBy { it.id }
            for (doc in db.collection("income_records").get().await().documents) {
                if (localIncome[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertIncome(
                    IncomeRecordEntity(
                        id = doc.id,
                        description = doc.getString("description").orEmpty(),
                        amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                        dateText = doc.getString("dateText").orEmpty(),
                        epochMillis = (doc.get("epochMillis") as? Number)?.toLong() ?: System.currentTimeMillis(),
                        category = doc.getString("category").orEmpty(),
                        receiptNumber = doc.getString("receiptNumber").orEmpty(),
                        linkedDonationId = localIncome[doc.id]?.linkedDonationId.orEmpty(),
                        receiverName = doc.getString("receiverName").orEmpty(),
                        createdByUid = doc.getString("createdByUid").orEmpty(),
                        recordStatus = doc.getString("recordStatus") ?: "ACTIVE",
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                downloaded++
            }
            val localExp = dao.getExpensesOnce().associateBy { it.id }
            for (doc in db.collection("expense_records").get().await().documents) {
                if (localExp[doc.id]?.syncStatus == SyncStatus.PENDING_UPLOAD.name) continue
                dao.upsertExpense(
                    ExpenseRecordEntity(
                        id = doc.id,
                        description = doc.getString("description").orEmpty(),
                        amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                        dateText = doc.getString("dateText").orEmpty(),
                        epochMillis = (doc.get("epochMillis") as? Number)?.toLong() ?: System.currentTimeMillis(),
                        category = doc.getString("category").orEmpty(),
                        voucherLocalPath = localExp[doc.id]?.voucherLocalPath,
                        enteredByName = doc.getString("enteredByName").orEmpty(),
                        createdByUid = doc.getString("createdByUid").orEmpty(),
                        approvalStatus = doc.getString("approvalStatus") ?: ExpenseStatus.PENDING.name,
                        approvedByName = doc.getString("approvedByName").orEmpty(),
                        approvedByUid = doc.getString("approvedByUid").orEmpty(),
                        rejectionReason = doc.getString("rejectionReason").orEmpty(),
                        projectId = doc.getString("projectId").orEmpty(),
                        syncStatus = SyncStatus.SYNCED.name,
                        createdAtMillis = doc.timestampMillis("createdAt"),
                        updatedAtMillis = doc.timestampMillis("updatedAt")
                    )
                )
                downloaded++
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordFailure(OperationType.LIST, "admin_collections", e)
        }

        return SyncResult(uploaded, downloaded, failed, firstError)
    }

    private fun DocumentSnapshot.timestampMillis(field: String): Long {
        return getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
    }
}
