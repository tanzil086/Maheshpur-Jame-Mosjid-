package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.mosqueDataStore by preferencesDataStore(name = "mosque_preferences")

class DevicePreferences(private val context: Context) {
    private object Keys {
        val DEVICE_CODE = stringPreferencesKey("device_code")
        val RECEIPT_SEQ = intPreferencesKey("receipt_seq")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val NOTIF_PROMPTED = booleanPreferencesKey("notif_prompted")
        val LOCAL_ADMIN_USER_ID = stringPreferencesKey("local_admin_user_id")
        val LOCAL_ADMIN_SALT = stringPreferencesKey("local_admin_salt")
        val LOCAL_ADMIN_HASH = stringPreferencesKey("local_admin_hash")
        val RAMADAN_SCHEDULE_JSON = stringPreferencesKey("ramadan_schedule_json")
    }

    val darkModeFlow: Flow<Boolean?> = context.mosqueDataStore.data.map { it[Keys.DARK_MODE] }
    val lastSyncMillisFlow: Flow<Long> = context.mosqueDataStore.data.map { it[Keys.LAST_SYNC_MILLIS] ?: 0L }
    val lastBackupMillisFlow: Flow<Long> = context.mosqueDataStore.data.map { it[Keys.LAST_BACKUP_MILLIS] ?: 0L }
    val localAdminUserIdFlow: Flow<String> = context.mosqueDataStore.data.map { it[Keys.LOCAL_ADMIN_USER_ID].orEmpty() }
    val ramadanScheduleJsonFlow: Flow<String> = context.mosqueDataStore.data.map { it[Keys.RAMADAN_SCHEDULE_JSON].orEmpty() }

    suspend fun getOrCreateDeviceCode(): String {
        val current = context.mosqueDataStore.data.first()[Keys.DEVICE_CODE]
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString().replace("-", "").take(3).uppercase()
        context.mosqueDataStore.edit { it[Keys.DEVICE_CODE] = generated }
        return generated
    }

    suspend fun nextReceiptSequence(): Int {
        var nextVal = 1
        context.mosqueDataStore.edit { prefs ->
            val current = prefs[Keys.RECEIPT_SEQ] ?: 0
            nextVal = current + 1
            prefs[Keys.RECEIPT_SEQ] = nextVal
        }
        return nextVal
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.mosqueDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        context.mosqueDataStore.edit { it[Keys.LAST_SYNC_MILLIS] = millis }
    }

    suspend fun setLastBackupMillis(millis: Long) {
        context.mosqueDataStore.edit { it[Keys.LAST_BACKUP_MILLIS] = millis }
    }

    suspend fun wasNotifPrompted(): Boolean = context.mosqueDataStore.data.first()[Keys.NOTIF_PROMPTED] ?: false

    suspend fun setNotifPrompted() {
        context.mosqueDataStore.edit { it[Keys.NOTIF_PROMPTED] = true }
    }

    suspend fun saveLocalAdminCredentials(userId: String, saltBase64: String, hashBase64: String) {
        context.mosqueDataStore.edit { prefs ->
            prefs[Keys.LOCAL_ADMIN_USER_ID] = userId.trim()
            prefs[Keys.LOCAL_ADMIN_SALT] = saltBase64
            prefs[Keys.LOCAL_ADMIN_HASH] = hashBase64
        }
    }

    suspend fun verifyLocalAdminCredentials(
        userId: String,
        password: String,
        verifier: (password: String, salt: String, hash: String) -> Boolean
    ): Boolean {
        val data = context.mosqueDataStore.data.first()
        val storedId = data[Keys.LOCAL_ADMIN_USER_ID].orEmpty()
        val storedSalt = data[Keys.LOCAL_ADMIN_SALT].orEmpty()
        val storedHash = data[Keys.LOCAL_ADMIN_HASH].orEmpty()
        if (storedId.isBlank() || storedSalt.isBlank() || storedHash.isBlank()) return false
        if (!storedId.equals(userId.trim(), ignoreCase = true)) return false
        return verifier(password, storedSalt, storedHash)
    }

    suspend fun verifyLocalAdminPasswordOnly(
        password: String,
        verifier: (password: String, salt: String, hash: String) -> Boolean
    ): Boolean {
        val data = context.mosqueDataStore.data.first()
        val storedSalt = data[Keys.LOCAL_ADMIN_SALT].orEmpty()
        val storedHash = data[Keys.LOCAL_ADMIN_HASH].orEmpty()
        if (storedSalt.isBlank() || storedHash.isBlank()) return false
        return verifier(password, storedSalt, storedHash)
    }

    suspend fun saveRamadanScheduleJson(json: String) {
        context.mosqueDataStore.edit { it[Keys.RAMADAN_SCHEDULE_JSON] = json }
    }
}
