package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MosqueProfileEntity::class,
        PrayerTimeEntity::class,
        CommitteeMemberEntity::class,
        AdvisoryMemberEntity::class,
        ReligiousStaffEntity::class,
        NoticeEntity::class,
        MosqueEventEntity::class,
        ConstructionProjectEntity::class,
        AdminAccountEntity::class,
        MusalliEntity::class,
        DonationEntity::class,
        IncomeRecordEntity::class,
        ExpenseRecordEntity::class,
        SignatureAssetEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MosqueDatabase : RoomDatabase() {
    abstract fun mosqueDao(): MosqueDao

    companion object {
        @Volatile
        private var INSTANCE: MosqueDatabase? = null

        fun getInstance(context: Context): MosqueDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): MosqueDatabase {
            return Room.databaseBuilder(
                context,
                MosqueDatabase::class.java,
                "maheshpur_mosque.db"
            ).addCallback(object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(Dispatchers.IO).launch {
                        seedInitialIdentity(getInstance(context).mosqueDao())
                    }
                }
            }).build()
        }

        suspend fun seedInitialIdentity(dao: MosqueDao) {
            val existingProfile = dao.getProfileOnce()
            if (existingProfile == null) {
                dao.upsertProfile(
                    MosqueProfileEntity(
                        id = "profile",
                        name = MosqueConstants.MOSQUE_NAME_BN,
                        address = MosqueConstants.MOSQUE_ADDRESS_BN,
                        rebuiltYear = MosqueConstants.MOSQUE_REBUILT_YEAR,
                        contactPhone = "01733149609",
                        mapsUrl = MosqueConstants.DEFAULT_MAPS_QUERY,
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
            } else if (existingProfile.contactPhone.isBlank()) {
                dao.upsertProfile(existingProfile.copy(contactPhone = "01733149609"))
            }
            if (dao.getPrayerTimesOnce().isEmpty()) {
                dao.upsertPrayerTimes(defaultPrayerTimes())
            }
            val existingCommittee = dao.getCommitteeOnce()
            if (existingCommittee.isEmpty()) {
                dao.upsertCommitteeMember(
                    CommitteeMemberEntity(
                        id = "committee_president_official",
                        name = "মোঃ মোকছেদুল আলম (শুভ)",
                        roleTitle = "সভাপতি",
                        phone = "01733149609",
                        photoLocalPath = "res://img_portrait_president",
                        sortOrder = 1,
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
                dao.upsertCommitteeMember(
                    CommitteeMemberEntity(
                        id = "committee_vp_official",
                        name = "মোঃ রেজ্জাকুল মন্ডল",
                        roleTitle = "সহ-সভাপতি",
                        phone = "",
                        photoLocalPath = "res://img_portrait_vice_president",
                        sortOrder = 2,
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
                dao.upsertCommitteeMember(
                    CommitteeMemberEntity(
                        id = "committee_cashier_official",
                        name = "মোঃ গোলাম আজম",
                        roleTitle = "অর্থ সম্পাদক (ক্যাশিয়ার)",
                        phone = "01739040458",
                        photoLocalPath = "res://img_portrait_cashier",
                        sortOrder = 3,
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
                dao.upsertCommitteeMember(
                    CommitteeMemberEntity(
                        id = "committee_org_sec_official",
                        name = MosqueConstants.MAIN_ADMIN_NAME,
                        roleTitle = MosqueConstants.MAIN_ADMIN_DESIGNATION,
                        phone = "",
                        photoLocalPath = "res://img_portrait_organizing_secretary",
                        sortOrder = 4,
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
            } else {
                // Attach official portraits and upgrade default placeholder names without overwriting custom edits
                existingCommittee.forEach { m ->
                    val updatedPhoto = if (m.photoLocalPath.isNullOrBlank()) {
                        when (m.id) {
                            "committee_president_official" -> "res://img_portrait_president"
                            "committee_cashier_official" -> "res://img_portrait_cashier"
                            "committee_vp_official" -> "res://img_portrait_vice_president"
                            "committee_org_sec_official" -> "res://img_portrait_organizing_secretary"
                            else -> m.photoLocalPath
                        }
                    } else {
                        m.photoLocalPath
                    }
                    val updatedName = when {
                        m.id == "committee_vp_official" && (m.name.isBlank() || m.name == "সহ-সভাপতি") ->
                            "মোঃ রেজ্জাকুল মন্ডল"
                        m.id == "committee_org_sec_official" && (m.name.isBlank() || m.name == "Tanzil Hasan") ->
                            MosqueConstants.MAIN_ADMIN_NAME
                        else -> m.name
                    }
                    if (updatedPhoto != m.photoLocalPath || updatedName != m.name) {
                        dao.upsertCommitteeMember(
                            m.copy(
                                name = updatedName,
                                photoLocalPath = updatedPhoto
                            )
                        )
                    }
                }
                if (existingCommittee.none { it.id == "committee_vp_official" || it.roleTitle == "সহ-সভাপতি" }) {
                    dao.upsertCommitteeMember(
                        CommitteeMemberEntity(
                            id = "committee_vp_official",
                            name = "মোঃ রেজ্জাকুল মন্ডল",
                            roleTitle = "সহ-সভাপতি",
                            phone = "",
                            photoLocalPath = "res://img_portrait_vice_president",
                            sortOrder = 2,
                            syncStatus = SyncStatus.PENDING_UPLOAD.name
                        )
                    )
                }
                if (existingCommittee.none {
                        it.id == "committee_org_sec_official" ||
                            it.name == MosqueConstants.MAIN_ADMIN_NAME ||
                            it.name == "Tanzil Hasan"
                    }
                ) {
                    dao.upsertCommitteeMember(
                        CommitteeMemberEntity(
                            id = "committee_org_sec_official",
                            name = MosqueConstants.MAIN_ADMIN_NAME,
                            roleTitle = MosqueConstants.MAIN_ADMIN_DESIGNATION,
                            phone = "",
                            photoLocalPath = "res://img_portrait_organizing_secretary",
                            sortOrder = 4,
                            syncStatus = SyncStatus.PENDING_UPLOAD.name
                        )
                    )
                }
            }
            val existingStaff = dao.getReligiousStaffOnce()
            if (existingStaff.none { it.staffType == "KHATIB" }) {
                dao.upsertReligiousStaff(
                    ReligiousStaffEntity(
                        id = "staff_khatib_official",
                        staffType = "KHATIB",
                        name = "সম্মানিত খতিব",
                        phone = "",
                        bio = "মহেশপুর দক্ষিণ-পশ্চিমপাড়া জামে মসজিদ",
                        photoLocalPath = "res://img_portrait_khatib",
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
            }
            val existingMainAdmin = dao.findAdminByEmail(MosqueConstants.MAIN_ADMIN_EMAIL)
            if (existingMainAdmin == null) {
                dao.upsertAdmin(
                    AdminAccountEntity(
                        id = "main_admin_tanzil",
                        uid = "",
                        email = MosqueConstants.MAIN_ADMIN_EMAIL,
                        displayName = MosqueConstants.MAIN_ADMIN_NAME,
                        designation = MosqueConstants.MAIN_ADMIN_DESIGNATION,
                        role = AdminRole.MAIN_ADMIN.name,
                        active = true,
                        syncStatus = SyncStatus.PENDING_UPLOAD.name
                    )
                )
            } else if (existingMainAdmin.displayName.isBlank() || existingMainAdmin.displayName == "Tanzil Hasan") {
                dao.upsertAdmin(
                    existingMainAdmin.copy(displayName = MosqueConstants.MAIN_ADMIN_NAME)
                )
            }
        }

        fun defaultPrayerTimes(): List<PrayerTimeEntity> = listOf(
            PrayerTimeEntity("FAJR", "ফজর", "05:15", "05:40", 1),
            PrayerTimeEntity("DHUHR", "যোহর", "12:15", "13:15", 2),
            PrayerTimeEntity("ASR", "আসর", "15:45", "16:15", 3),
            PrayerTimeEntity("MAGHRIB", "মাগরিব", "17:20", "17:25", 4),
            PrayerTimeEntity("ISHA", "এশা", "18:45", "19:30", 5),
            PrayerTimeEntity("JUMUAH", "জুমআ", "12:15", "13:30", 6)
        )
    }
}
