package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bamelk_prefs")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val DIVAR_BOT_ACTIVE = booleanPreferencesKey("divar_bot_active")
        val SHOWN_NOTIFICATION_IDS = stringSetPreferencesKey("shown_notification_ids")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val HAS_PROMPTED_BIOMETRIC = booleanPreferencesKey("has_prompted_biometric")
    }

    val hasCompletedTour: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAS_COMPLETED_TOUR] ?: false }
    val divarBotActive: Flow<Boolean> = context.dataStore.data.map { it[Keys.DIVAR_BOT_ACTIVE] ?: true }
    val biometricLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.BIOMETRIC_LOCK_ENABLED] ?: false }
    val hasPromptedBiometric: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAS_PROMPTED_BIOMETRIC] ?: false }

    suspend fun setHasCompletedTour(completed: Boolean) {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_TOUR] = completed }
    }

    suspend fun setDivarBotActive(active: Boolean) {
        context.dataStore.edit { it[Keys.DIVAR_BOT_ACTIVE] = active }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setHasPromptedBiometric(prompted: Boolean) {
        context.dataStore.edit { it[Keys.HAS_PROMPTED_BIOMETRIC] = prompted }
    }

    suspend fun getShownNotificationIds(): Set<String> {
        return context.dataStore.data.map { it[Keys.SHOWN_NOTIFICATION_IDS] ?: emptySet() }.first()
    }

    suspend fun markNotificationsShown(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SHOWN_NOTIFICATION_IDS] ?: emptySet()
            val merged = (current + ids).toList().takeLast(250).toSet()
            prefs[Keys.SHOWN_NOTIFICATION_IDS] = merged
        }
    }

    suspend fun clearShownNotificationIds() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SHOWN_NOTIFICATION_IDS)
        }
    }
}
