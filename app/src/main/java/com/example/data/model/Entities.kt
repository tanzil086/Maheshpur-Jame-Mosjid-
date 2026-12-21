package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "mosque_profile")
data class MosqueProfileEntity(
    @PrimaryKey val id: String = "profile",
    val name: String = MosqueConstants.MOSQUE_NAME_BN,
    val address: String = MosqueConstants.MOSQUE_ADDRESS_BN,
    val rebuiltYear: String = MosqueConstants.MOSQUE_REBUILT_YEAR,
    val contactPhone: String = "",
    val contactEmail: String = "",
    val mapsUrl: String = MosqueConstants.DEFAULT_MAPS_QUERY,
    val logoLocalPath: String? = null,
    val bannerLocalPath: String? = null,
    val publicMonthlyIncome: Double = 0.0,
    val publicMonthlyExpense: Double = 0.0,
    val publicBalance: Double = 0.0,
    val publicConstructionFund: Double = 0.0,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "prayer_times")
data class PrayerTimeEntity(
    @PrimaryKey val prayerKey: String,
    val nameBn: String,
    val azanTime: String,   // HH:mm 24h format for reliable scheduling & GMT+6 math
    val jamaatTime: String, // HH:mm 24h format
    val sortOrder: Int,
    val azanNotifEnabled: Boolean = false,
    val jamaatNotifEnabled: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "committee_members")
data class CommitteeMemberEntity(
    @PrimaryKey val id: String,
    val name: String,
    val roleTitle: String,
    val phone: String,
    val photoLocalPath: String? = null,
    val sortOrder: Int = 10,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "advisory_members")
data class AdvisoryMemberEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val note: String = "",
    val photoLocalPath: String? = null,
    val sortOrder: Int = 1,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "religious_staff")
data class ReligiousStaffEntity(
    @PrimaryKey val id: String,
    val staffType: String, // KHATIB or MUAZZIN
    val name: String,
    val phone: String,
    val bio: String = "",
    val photoLocalPath: String? = null,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val dateText: String,
    val timeText: String,
    val posterLocalPath: String? = null,
    val createdBy: String,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "events")
data class MosqueEventEntity(
    @PrimaryKey val id: String,
    val eventType: String, // JANAZA or MAHFIL
    val title: String,     // Deceased name (Janaza) or Mahfil name
    val secondaryName: String = "", // Father's name (Janaza) or Speakers (Mahfil)
    val addressOrVenue: String,
    val dateText: String,
    val timeText: String,
    val details: String = "",
    val posterLocalPath: String? = null,
    val createdBy: String,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "construction_projects")
data class ConstructionProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val budget: Double,
    val collected: Double = 0.0,
    val spent: Double = 0.0,
    val progressPercent: Int = 0,
    val photoLocalPath: String? = null,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "admin_accounts")
data class AdminAccountEntity(
    @PrimaryKey val id: String,
    val uid: String = "",
    val email: String,
    val displayName: String,
    val designation: String,
    val role: String, // AdminRole name
    val active: Boolean = true,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "musallis",
    indices = [Index(value = ["phone"])]
)
data class MusalliEntity(
    @PrimaryKey val id: String,
    val name: String,
    val fatherName: String = "",
    val address: String = "",
    val phone: String,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "donations",
    indices = [Index(value = ["receiptNumber"], unique = true)]
)
data class DonationEntity(
    @PrimaryKey val id: String,
    val receiptNumber: String,
    val donorName: String,
    val fatherName: String = "",
    val address: String = "",
    val phone: String = "",
    val amount: Double,
    val dateText: String,
    val epochMillis: Long,
    val category: String,
    val note: String = "",
    val receiverName: String,
    val createdByUid: String,
    val receiptStatus: String = ReceiptStatus.ACTIVE.name,
    val cancelReason: String = "",
    val cancelRequestedBy: String = "",
    val cancelApprovedBy: String = "",
    val projectId: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "income_records",
    indices = [Index(value = ["linkedDonationId"])]
)
data class IncomeRecordEntity(
    @PrimaryKey val id: String,
    val description: String,
    val amount: Double,
    val dateText: String,
    val epochMillis: Long,
    val category: String,
    val receiptNumber: String = "",
    val linkedDonationId: String = "",
    val receiverName: String,
    val createdByUid: String,
    val recordStatus: String = "ACTIVE", // ACTIVE or CANCELLED
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "expense_records")
data class ExpenseRecordEntity(
    @PrimaryKey val id: String,
    val description: String,
    val amount: Double,
    val dateText: String,
    val epochMillis: Long,
    val category: String,
    val voucherLocalPath: String? = null,
    val enteredByName: String,
    val createdByUid: String,
    val approvalStatus: String = ExpenseStatus.PENDING.name,
    val approvedByName: String = "",
    val approvedByUid: String = "",
    val rejectionReason: String = "",
    val projectId: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "signature_assets")
data class SignatureAssetEntity(
    @PrimaryKey val id: String,
    val label: String,
    val ownerName: String,
    val designation: String,
    val localPath: String,
    val assignedDocType: String = "", // GENERAL_RECEIPT, CONSTRUCTION_RECEIPT, EXPENSE_VOUCHER, OTHER_DOCUMENT
    val roleSlot: String = "AUTHORIZED", // RECEIVER or AUTHORIZED
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actorUid: String,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val targetType: String,
    val targetId: String = "",
    val details: String,
    val epochMillis: Long,
    val syncStatus: String = SyncStatus.PENDING_UPLOAD.name
)
