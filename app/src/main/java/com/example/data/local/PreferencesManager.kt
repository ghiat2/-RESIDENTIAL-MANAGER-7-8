package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.utils.AdminCodeHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "residential_manager_prefs")

data class UserPreferences(
    val language: String = "ar",
    val themeMode: String = "light", // light, dark, system
    val accentPreset: String = "blue", // blue, navy, red
    val isAdminUnlocked: Boolean = false,
    val activeResidentId: Long? = null,
    val notificationsEnabled: Boolean = true
)

class PreferencesManager(private val context: Context) {
    companion object {
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT_PRESET = stringPreferencesKey("accent_preset")
        private val KEY_ADMIN_UNLOCKED = booleanPreferencesKey("admin_unlocked")
        private val KEY_ADMIN_CODE_HASH = stringPreferencesKey("admin_code_hash")
        private val KEY_ACTIVE_RESIDENT_ID = longPreferencesKey("active_resident_id")
        private val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            language = prefs[KEY_LANGUAGE] ?: "ar",
            themeMode = prefs[KEY_THEME_MODE] ?: "light",
            accentPreset = prefs[KEY_ACCENT_PRESET] ?: "blue",
            isAdminUnlocked = prefs[KEY_ADMIN_UNLOCKED] ?: false,
            activeResidentId = prefs[KEY_ACTIVE_RESIDENT_ID],
            notificationsEnabled = prefs[KEY_NOTIFICATIONS] ?: true
        )
    }

    private suspend fun getOrInitStoredCodeHash(): String {
        val prefs = context.dataStore.data.first()
        val existing = prefs[KEY_ADMIN_CODE_HASH]
        if (!existing.isNullOrBlank()) return existing
        val initialHash = AdminCodeHasher.defaultInitialCodeHash()
        context.dataStore.edit { it[KEY_ADMIN_CODE_HASH] = initialHash }
        return initialHash
    }

    suspend fun verifyAndUnlockAdmin(enteredCode: String): Boolean {
        val storedHash = getOrInitStoredCodeHash()
        val ok = AdminCodeHasher.verifyHash(storedHash, enteredCode)
        if (ok) {
            context.dataStore.edit { it[KEY_ADMIN_UNLOCKED] = true }
        }
        return ok
    }

    suspend fun lockAdminMode() {
        context.dataStore.edit { it[KEY_ADMIN_UNLOCKED] = false }
    }

    suspend fun setAdminUnlockedFromApprovedRequest() {
        context.dataStore.edit { it[KEY_ADMIN_UNLOCKED] = true }
    }

    suspend fun changeAdminAccessCode(currentCode: String, newCode: String): Boolean {
        val storedHash = getOrInitStoredCodeHash()
        if (!AdminCodeHasher.verifyHash(storedHash, currentCode)) return false
        val newHash = AdminCodeHasher.hashNewCode(newCode)
        context.dataStore.edit { it[KEY_ADMIN_CODE_HASH] = newHash }
        return true
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[KEY_LANGUAGE] = lang }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode }
    }

    suspend fun setAccentPreset(preset: String) {
        context.dataStore.edit { it[KEY_ACCENT_PRESET] = preset }
    }

    suspend fun setActiveResidentId(id: Long?) {
        context.dataStore.edit { prefs ->
            if (id == null) prefs.remove(KEY_ACTIVE_RESIDENT_ID)
            else prefs[KEY_ACTIVE_RESIDENT_ID] = id
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NOTIFICATIONS] = enabled }
    }
}
