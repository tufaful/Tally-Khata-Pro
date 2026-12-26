package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AutoBackupSchedule
import com.example.domain.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tally_khata_prefs")

sealed class PinVerificationResult {
    data object Success : PinVerificationResult()
    data class Invalid(val remainingAttempts: Int) : PinVerificationResult()
    data class LockedOut(val lockoutUntilMs: Long) : PinVerificationResult()
}

class UserPreferences(private val context: Context) {
    companion object {
        val KEY_ACTIVE_KHATA_ID = longPreferencesKey("active_khata_id")
        val KEY_BUSINESS_NAME = stringPreferencesKey("business_name")
        val KEY_OWNER_NAME = stringPreferencesKey("owner_name")
        val KEY_PHONE = stringPreferencesKey("phone")
        val KEY_ADDRESS = stringPreferencesKey("address")
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_PRIVACY_MODE = booleanPreferencesKey("privacy_mode")
        val KEY_PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        // Legacy plaintext key kept solely to migrate & wipe existing installs
        val KEY_LEGACY_PIN_CODE = stringPreferencesKey("pin_code")
        val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
        val KEY_PIN_SALT = stringPreferencesKey("pin_salt")
        val KEY_PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val KEY_PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val KEY_AUTO_BACKUP = stringPreferencesKey("auto_backup")
        val KEY_LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val KEY_PINNED_KHATA_IDS = stringSetPreferencesKey("pinned_khata_ids")

        const val MAX_FAILED_PIN_ATTEMPTS = 5
        const val BASE_LOCKOUT_MS = 30_000L
        const val MAX_LOCKOUT_MS = 300_000L
    }

    val activeKhataId: Flow<Long> = context.dataStore.data.map { it[KEY_ACTIVE_KHATA_ID] ?: 1L }
    val pinnedKhataIds: Flow<Set<Long>> = context.dataStore.data.map { prefs ->
        prefs[KEY_PINNED_KHATA_IDS]
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()
    }
    val businessName: Flow<String> = context.dataStore.data.map { prefs ->
        val stored = prefs[KEY_BUSINESS_NAME]
        if (!stored.isNullOrBlank()) stored
        else if (prefs[KEY_LANGUAGE] == "en") "My Shop" else "আমার দোকান"
    }
    val ownerName: Flow<String> = context.dataStore.data.map { it[KEY_OWNER_NAME] ?: "" }
    val phone: Flow<String> = context.dataStore.data.map { it[KEY_PHONE] ?: "" }
    val address: Flow<String> = context.dataStore.data.map { it[KEY_ADDRESS] ?: "" }
    val language: Flow<AppLanguage> = context.dataStore.data.map {
        if (it[KEY_LANGUAGE] == "en") AppLanguage.ENGLISH else AppLanguage.BANGLA
    }
    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map {
        when (it[KEY_THEME]) {
            "light" -> AppThemeMode.LIGHT
            "dark" -> AppThemeMode.DARK
            else -> AppThemeMode.SYSTEM
        }
    }
    val privacyMode: Flow<Boolean> = context.dataStore.data.map { it[KEY_PRIVACY_MODE] ?: false }
    val pinEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_PIN_ENABLED] ?: false }
    val biometricEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_BIOMETRIC_ENABLED] ?: false }
    val pinLockoutUntil: Flow<Long> = context.dataStore.data.map { it[KEY_PIN_LOCKOUT_UNTIL] ?: 0L }
    val pinFailedAttempts: Flow<Int> = context.dataStore.data.map { it[KEY_PIN_FAILED_ATTEMPTS] ?: 0 }

    val autoBackupSchedule: Flow<AutoBackupSchedule> = context.dataStore.data.map {
        when (it[KEY_AUTO_BACKUP]) {
            "daily" -> AutoBackupSchedule.DAILY
            "weekly" -> AutoBackupSchedule.WEEKLY
            "monthly" -> AutoBackupSchedule.MONTHLY
            else -> AutoBackupSchedule.OFF
        }
    }
    val lastAutoBackupAt: Flow<Long> = context.dataStore.data.map { it[KEY_LAST_AUTO_BACKUP_AT] ?: 0L }
    val isOnboardingDone: Flow<Boolean> = context.dataStore.data.map { it[KEY_ONBOARDING_DONE] ?: false }

    suspend fun setActiveKhataId(id: Long) {
        context.dataStore.edit { it[KEY_ACTIVE_KHATA_ID] = id }
    }

    suspend fun togglePinnedKhata(id: Long) {
        val keyStr = id.toString()
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_PINNED_KHATA_IDS]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(keyStr)) {
                current.remove(keyStr)
            } else {
                current.add(keyStr)
            }
            prefs[KEY_PINNED_KHATA_IDS] = current
        }
    }

    suspend fun removePinnedKhata(id: Long) {
        val keyStr = id.toString()
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_PINNED_KHATA_IDS]
            if (current != null && current.contains(keyStr)) {
                val next = current.toMutableSet()
                next.remove(keyStr)
                prefs[KEY_PINNED_KHATA_IDS] = next
            }
        }
    }

    suspend fun setBusinessDetails(name: String, owner: String, phone: String, address: String) {
        context.dataStore.edit {
            it[KEY_BUSINESS_NAME] = SecurityUtils.sanitizeTextInput(name, 120)
            it[KEY_OWNER_NAME] = SecurityUtils.sanitizeTextInput(owner, 120)
            it[KEY_PHONE] = SecurityUtils.sanitizeTextInput(phone, 30)
            it[KEY_ADDRESS] = SecurityUtils.sanitizeTextInput(address, 250)
        }
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.dataStore.edit { it[KEY_LANGUAGE] = lang.code }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit {
            it[KEY_THEME] = when (mode) {
                AppThemeMode.LIGHT -> "light"
                AppThemeMode.DARK -> "dark"
                AppThemeMode.SYSTEM -> "system"
            }
        }
    }

    suspend fun setPrivacyMode(enabled: Boolean) {
        context.dataStore.edit { it[KEY_PRIVACY_MODE] = enabled }
    }

    /**
     * Migrates any legacy plaintext PIN stored in DataStore to a salted PBKDF2-HMAC-SHA256 hash
     * and deletes the plaintext preference key.
     */
    suspend fun migrateLegacyPinIfNeeded() = withContext(Dispatchers.Default) {
        val prefs = context.dataStore.data.first()
        val legacyPin = prefs[KEY_LEGACY_PIN_CODE]
        if (!legacyPin.isNullOrEmpty()) {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPin(legacyPin, salt)
            context.dataStore.edit {
                if (it[KEY_PIN_HASH].isNullOrEmpty()) {
                    it[KEY_PIN_SALT] = salt
                    it[KEY_PIN_HASH] = hash
                }
                it.remove(KEY_LEGACY_PIN_CODE)
            }
        }
    }

    /**
     * Stores a salted PBKDF2-HMAC-SHA256 hash of [pin] when enabling PIN lock,
     * or clears stored PIN credentials when disabling.
     */
    suspend fun setPin(pin: String, enabled: Boolean) = withContext(Dispatchers.Default) {
        if (enabled) {
            if (!SecurityUtils.isValidPin(pin)) return@withContext
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPin(pin, salt)
            context.dataStore.edit {
                it[KEY_PIN_SALT] = salt
                it[KEY_PIN_HASH] = hash
                it[KEY_PIN_ENABLED] = true
                it[KEY_PIN_FAILED_ATTEMPTS] = 0
                it[KEY_PIN_LOCKOUT_UNTIL] = 0L
                it.remove(KEY_LEGACY_PIN_CODE)
            }
        } else {
            context.dataStore.edit {
                it.remove(KEY_PIN_SALT)
                it.remove(KEY_PIN_HASH)
                it.remove(KEY_LEGACY_PIN_CODE)
                it[KEY_PIN_ENABLED] = false
                it[KEY_BIOMETRIC_ENABLED] = false
                it[KEY_PIN_FAILED_ATTEMPTS] = 0
                it[KEY_PIN_LOCKOUT_UNTIL] = 0L
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun resetPinAttempts() {
        context.dataStore.edit {
            it[KEY_PIN_FAILED_ATTEMPTS] = 0
            it[KEY_PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    /**
     * Verifies [candidatePin] off the main thread with constant-time comparison and
     * persisted exponential-backoff lockout after repeated failed attempts.
     */
    suspend fun verifyPin(candidatePin: String): PinVerificationResult = withContext(Dispatchers.Default) {
        val now = System.currentTimeMillis()
        val initialPrefs = context.dataStore.data.first()
        if (!initialPrefs[KEY_LEGACY_PIN_CODE].isNullOrEmpty()) {
            migrateLegacyPinIfNeeded()
        }

        var result: PinVerificationResult = PinVerificationResult.Invalid(MAX_FAILED_PIN_ATTEMPTS)
        context.dataStore.edit { prefs ->
            val lockoutUntil = prefs[KEY_PIN_LOCKOUT_UNTIL] ?: 0L
            if (lockoutUntil > now) {
                result = PinVerificationResult.LockedOut(lockoutUntil)
                return@edit
            }

            val storedHash = prefs[KEY_PIN_HASH].orEmpty()
            val storedSalt = prefs[KEY_PIN_SALT].orEmpty()
            val matched = SecurityUtils.verifyPin(candidatePin, storedHash, storedSalt)

            if (matched) {
                prefs[KEY_PIN_FAILED_ATTEMPTS] = 0
                prefs[KEY_PIN_LOCKOUT_UNTIL] = 0L
                result = PinVerificationResult.Success
            } else {
                val newFailedAttempts = (prefs[KEY_PIN_FAILED_ATTEMPTS] ?: 0) + 1
                if (newFailedAttempts >= MAX_FAILED_PIN_ATTEMPTS) {
                    val multiplier = (1L shl (newFailedAttempts - MAX_FAILED_PIN_ATTEMPTS).coerceAtMost(4))
                    val duration = (BASE_LOCKOUT_MS * multiplier).coerceAtMost(MAX_LOCKOUT_MS)
                    val nextLockoutUntil = now + duration
                    prefs[KEY_PIN_FAILED_ATTEMPTS] = newFailedAttempts
                    prefs[KEY_PIN_LOCKOUT_UNTIL] = nextLockoutUntil
                    result = PinVerificationResult.LockedOut(nextLockoutUntil)
                } else {
                    prefs[KEY_PIN_FAILED_ATTEMPTS] = newFailedAttempts
                    result = PinVerificationResult.Invalid(MAX_FAILED_PIN_ATTEMPTS - newFailedAttempts)
                }
            }
        }
        result
    }

    suspend fun setAutoBackup(schedule: AutoBackupSchedule) {
        context.dataStore.edit {
            it[KEY_AUTO_BACKUP] = when (schedule) {
                AutoBackupSchedule.DAILY -> "daily"
                AutoBackupSchedule.WEEKLY -> "weekly"
                AutoBackupSchedule.MONTHLY -> "monthly"
                AutoBackupSchedule.OFF -> "off"
            }
        }
    }

    suspend fun setLastAutoBackupAt(timestampMs: Long) {
        context.dataStore.edit { it[KEY_LAST_AUTO_BACKUP_AT] = timestampMs }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }
}
