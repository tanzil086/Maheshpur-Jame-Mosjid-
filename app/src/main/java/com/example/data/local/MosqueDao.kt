package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MosqueDao {
    // Profile
    @Query("SELECT * FROM mosque_profile WHERE id = 'profile' LIMIT 1")
    fun observeProfile(): Flow<MosqueProfileEntity?>

    @Query("SELECT * FROM mosque_profile WHERE id = 'profile' LIMIT 1")
    suspend fun getProfileOnce(): MosqueProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: MosqueProfileEntity)

    // Prayer times
    @Query("SELECT * FROM prayer_times ORDER BY sortOrder ASC")
    fun observePrayerTimes(): Flow<List<PrayerTimeEntity>>

    @Query("SELECT * FROM prayer_times ORDER BY sortOrder ASC")
    suspend fun getPrayerTimesOnce(): List<PrayerTimeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayerTime(item: PrayerTimeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayerTimes(items: List<PrayerTimeEntity>)

    // Committee
    @Query("SELECT * FROM committee_members ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeCommittee(): Flow<List<CommitteeMemberEntity>>

    @Query("SELECT * FROM committee_members ORDER BY sortOrder ASC")
    suspend fun getCommitteeOnce(): List<CommitteeMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommitteeMember(item: CommitteeMemberEntity)

    @Query("DELETE FROM committee_members WHERE id = :id")
    suspend fun deleteCommitteeMember(id: String)

    // Advisory (max 5 enforced in repo)
    @Query("SELECT * FROM advisory_members ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeAdvisory(): Flow<List<AdvisoryMemberEntity>>

    @Query("SELECT * FROM advisory_members ORDER BY sortOrder ASC")
    suspend fun getAdvisoryOnce(): List<AdvisoryMemberEntity>

    @Query("SELECT COUNT(*) FROM advisory_members")
    suspend fun countAdvisory(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdvisoryMember(item: AdvisoryMemberEntity)

    @Query("DELETE FROM advisory_members WHERE id = :id")
    suspend fun deleteAdvisoryMember(id: String)

    // Religious staff
    @Query("SELECT * FROM religious_staff ORDER BY staffType ASC")
    fun observeReligiousStaff(): Flow<List<ReligiousStaffEntity>>

    @Query("SELECT * FROM religious_staff ORDER BY staffType ASC")
    suspend fun getReligiousStaffOnce(): List<ReligiousStaffEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReligiousStaff(item: ReligiousStaffEntity)

    @Query("DELETE FROM religious_staff WHERE id = :id")
    suspend fun deleteReligiousStaff(id: String)

    // Notices
    @Query("SELECT * FROM notices ORDER BY createdAtMillis DESC")
    fun observeNotices(): Flow<List<NoticeEntity>>

    @Query("SELECT * FROM notices ORDER BY createdAtMillis DESC")
    suspend fun getNoticesOnce(): List<NoticeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotice(item: NoticeEntity)

    @Query("DELETE FROM notices WHERE id = :id")
    suspend fun deleteNotice(id: String)

    // Events (Janaza / Mahfil)
    @Query("SELECT * FROM events ORDER BY createdAtMillis DESC")
    fun observeEvents(): Flow<List<MosqueEventEntity>>

    @Query("SELECT * FROM events ORDER BY createdAtMillis DESC")
    suspend fun getEventsOnce(): List<MosqueEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(item: MosqueEventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: String)

    // Construction Projects
    @Query("SELECT * FROM construction_projects ORDER BY updatedAtMillis DESC")
    fun observeProjects(): Flow<List<ConstructionProjectEntity>>

    @Query("SELECT * FROM construction_projects ORDER BY updatedAtMillis DESC")
    suspend fun getProjectsOnce(): List<ConstructionProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(item: ConstructionProjectEntity)

    @Query("DELETE FROM construction_projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    // Admin accounts
    @Query("SELECT * FROM admin_accounts ORDER BY role ASC, createdAtMillis ASC")
    fun observeAdmins(): Flow<List<AdminAccountEntity>>

    @Query("SELECT * FROM admin_accounts")
    suspend fun getAdminsOnce(): List<AdminAccountEntity>

    @Query("SELECT * FROM admin_accounts WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun findAdminByEmail(email: String): AdminAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdmin(item: AdminAccountEntity)

    @Query("DELETE FROM admin_accounts WHERE id = :id")
    suspend fun deleteAdmin(id: String)

    // Musallis
    @Query("SELECT * FROM musallis ORDER BY name ASC")
    fun observeMusallis(): Flow<List<MusalliEntity>>

    @Query("SELECT * FROM musallis ORDER BY name ASC")
    suspend fun getMusallisOnce(): List<MusalliEntity>

    @Query("SELECT * FROM musallis WHERE phone = :phone LIMIT 1")
    suspend fun findMusalliByPhone(phone: String): MusalliEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMusalli(item: MusalliEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMusallis(items: List<MusalliEntity>)

    @Query("DELETE FROM musallis WHERE id = :id")
    suspend fun deleteMusalli(id: String)

    // Donations (NO delete query!)
    @Query("SELECT * FROM donations ORDER BY epochMillis DESC, createdAtMillis DESC")
    fun observeDonations(): Flow<List<DonationEntity>>

    @Query("SELECT * FROM donations ORDER BY epochMillis DESC")
    suspend fun getDonationsOnce(): List<DonationEntity>

    @Query("SELECT * FROM donations WHERE id = :id LIMIT 1")
    suspend fun getDonationById(id: String): DonationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDonation(item: DonationEntity)

    // Income records (NO delete query!)
    @Query("SELECT * FROM income_records ORDER BY epochMillis DESC, createdAtMillis DESC")
    fun observeIncome(): Flow<List<IncomeRecordEntity>>

    @Query("SELECT * FROM income_records ORDER BY epochMillis DESC")
    suspend fun getIncomeOnce(): List<IncomeRecordEntity>

    @Query("SELECT * FROM income_records WHERE linkedDonationId = :donationId LIMIT 1")
    suspend fun findIncomeByDonationId(donationId: String): IncomeRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIncome(item: IncomeRecordEntity)

    // Expense records (NO delete query!)
    @Query("SELECT * FROM expense_records ORDER BY epochMillis DESC, createdAtMillis DESC")
    fun observeExpenses(): Flow<List<ExpenseRecordEntity>>

    @Query("SELECT * FROM expense_records ORDER BY epochMillis DESC")
    suspend fun getExpensesOnce(): List<ExpenseRecordEntity>

    @Query("SELECT * FROM expense_records WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: String): ExpenseRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(item: ExpenseRecordEntity)

    // Signature assets
    @Query("SELECT * FROM signature_assets ORDER BY updatedAtMillis DESC")
    fun observeSignatures(): Flow<List<SignatureAssetEntity>>

    @Query("SELECT * FROM signature_assets")
    suspend fun getSignaturesOnce(): List<SignatureAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignature(item: SignatureAssetEntity)

    @Query("DELETE FROM signature_assets WHERE id = :id")
    suspend fun deleteSignature(id: String)

    // Audit logs (append-only!)
    @Query("SELECT * FROM audit_logs ORDER BY epochMillis DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY epochMillis DESC")
    suspend fun getAuditLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(item: AuditLogEntity)

    // Pending sync counts
    @Query("""
        SELECT
            (SELECT COUNT(*) FROM mosque_profile WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM prayer_times WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM committee_members WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM advisory_members WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM religious_staff WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM notices WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM events WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM construction_projects WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM admin_accounts WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM musallis WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM donations WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM income_records WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM expense_records WHERE syncStatus != 'SYNCED') +
            (SELECT COUNT(*) FROM audit_logs WHERE syncStatus != 'SYNCED')
    """)
    fun observePendingSyncCount(): Flow<Int>
}
