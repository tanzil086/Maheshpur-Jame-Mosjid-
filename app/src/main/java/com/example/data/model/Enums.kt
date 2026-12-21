package com.example.data.model

object MosqueConstants {
    const val MOSQUE_NAME_BN = "মহেশপুর দক্ষিণ-পশ্চিমপাড়া জামে মসজিদ"
    const val MOSQUE_SHORT_NAME_BN = "মহেশপুর জামে মসজিদ"
    const val MOSQUE_ADDRESS_BN = "মহেশপুর, মোলামগাড়ীহাট, কালাই, জয়পুরহাট-৫৯২০"
    const val MOSQUE_REBUILT_YEAR = "পূর্ণনির্মাণ-২০২৫"
    const val DEFAULT_TIMEZONE = "Asia/Dhaka"
    const val MAIN_ADMIN_NAME = "মোঃ তানজিল হাসান"
    const val MAIN_ADMIN_EMAIL = "tanzilhasan086@gmail.com"
    const val MAIN_ADMIN_DESIGNATION = "সাংগঠনিক সম্পাদক"
    const val MAIN_ADMIN_APP_ROLE = "Main Admin & App Developer"
    const val MAX_ADVISORY_MEMBERS = 5
    const val DEFAULT_MAPS_QUERY = "https://www.google.com/maps/search/?api=1&query=Maheshpur+Molamgarihat+Kalai+Joypurhat+5920"

    val COMMITTEE_DESIGNATIONS = listOf(
        "সভাপতি",
        "সহ-সভাপতি",
        "সাধারণ সম্পাদক (সেক্রেটারি)",
        "অর্থ সম্পাদক (ক্যাশিয়ার)",
        "যুগ্ম সাধারণ সম্পাদক",
        "সাংগঠনিক সম্পাদক",
        "সহ-সাংগঠনিক সম্পাদক",
        "দপ্তর সম্পাদক",
        "প্রচার সম্পাদক",
        "কার্যনির্বাহী সদস্য"
    )

    val DONATION_CATEGORIES = listOf(
        "সাধারণ অনুদান",
        "জুমার দিনের অনুদান",
        "মসজিদ নির্মাণ অনুদান",
        "রমজান অনুদান",
        "যাকাত",
        "ফিতরা",
        "অন্যান্য"
    )

    val INCOME_CATEGORIES = listOf(
        "জুমার অনুদান",
        "সাধারণ অনুদান",
        "সদস্যদের অনুদান",
        "নির্মাণ অনুদান",
        "যাকাত ও ফিতরা",
        "অন্যান্য আয়"
    )

    val EXPENSE_CATEGORIES = listOf(
        "বিদ্যুৎ বিল",
        "পানির বিল",
        "ইমাম ও মোয়াজ্জেমের সম্মানী",
        "পরিষ্কার-পরিচ্ছন্নতা",
        "মেরামত",
        "নির্মাণকাজ",
        "অন্যান্য ব্যয়"
    )

    val NOTICE_CATEGORIES = listOf(
        "জুমার দিনের নোটিশ",
        "কমিটির সভা",
        "মাহফিল",
        "জানাজা",
        "রমজানের সময়সূচি",
        "ঈদের নামাজ",
        "জরুরি ঘোষণা"
    )

    val SIGNATURE_DOCUMENT_TYPES = listOf(
        "GENERAL_RECEIPT" to "সাধারণ অনুদানের রসিদ",
        "CONSTRUCTION_RECEIPT" to "নির্মাণ অনুদানের রসিদ",
        "EXPENSE_VOUCHER" to "ব্যয়ের ভাউচার",
        "OTHER_DOCUMENT" to "অন্যান্য অনুমোদিত ডকুমেন্ট"
    )
}

enum class AdminRole(val labelBn: String, val designationBn: String) {
    MAIN_ADMIN("Main Admin", "সাংগঠনিক সম্পাদক"),
    PRESIDENT("সভাপতি", "সভাপতি"),
    SECRETARY("সাধারণ সম্পাদক", "সাধারণ সম্পাদক (সেক্রেটারি)"),
    CASHIER("অর্থ সম্পাদক", "অর্থ সম্পাদক (ক্যাশিয়ার)");

    val canApproveExpense: Boolean get() = this == MAIN_ADMIN || this == PRESIDENT
    val canCancelReceiptDirectly: Boolean get() = this == MAIN_ADMIN
    val canRequestReceiptCancel: Boolean get() = this == CASHIER || this == MAIN_ADMIN
    val canManageFinance: Boolean get() = this == MAIN_ADMIN || this == CASHIER
    val canManagePeople: Boolean get() = this == MAIN_ADMIN || this == SECRETARY
    val canPublishNotice: Boolean get() = this == MAIN_ADMIN || this == PRESIDENT || this == SECRETARY
    val canManageAdmins: Boolean get() = this == MAIN_ADMIN
    val canViewAuditLogs: Boolean get() = this == MAIN_ADMIN || this == PRESIDENT
    val canManageSignatures: Boolean get() = this == MAIN_ADMIN
    val canManageBackup: Boolean get() = this == MAIN_ADMIN

    companion object {
        fun fromRaw(raw: String?): AdminRole? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class SyncStatus {
    PENDING_UPLOAD,
    SYNCED,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_UPLOAD
    }
}

enum class ReceiptStatus(val labelBn: String) {
    ACTIVE("সক্রিয়"),
    CANCEL_REQUESTED("বাতিলের আবেদন"),
    CANCELLED("বাতিলকৃত");

    companion object {
        fun fromRaw(raw: String?): ReceiptStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ExpenseStatus(val labelBn: String) {
    PENDING("অনুমোদনের অপেক্ষায়"),
    APPROVED("অনুমোদিত"),
    REJECTED("প্রত্যাখ্যাত");

    companion object {
        fun fromRaw(raw: String?): ExpenseStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MosqueEventType(val labelBn: String) {
    JANAZA("জানাজা"),
    MAHFIL("মাহফিল");

    companion object {
        fun fromRaw(raw: String?): MosqueEventType =
            entries.firstOrNull { it.name == raw } ?: JANAZA
    }
}

enum class PrayerKey(val nameBn: String, val sortOrder: Int) {
    FAJR("ফজর", 1),
    DHUHR("যোহর", 2),
    ASR("আসর", 3),
    MAGHRIB("মাগরিব", 4),
    ISHA("এশা", 5),
    JUMUAH("জুমআ", 6);

    companion object {
        fun fromRaw(raw: String?): PrayerKey =
            entries.firstOrNull { it.name == raw } ?: FAJR
    }
}
