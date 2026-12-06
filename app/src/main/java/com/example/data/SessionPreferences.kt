package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bamelk_prefs")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val LOGGED_IN_USER_ID = stringPreferencesKey("logged_in_user_id")
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val DIVAR_BOT_ACTIVE = booleanPreferencesKey("divar_bot_active")
    }

    val loggedInUserId: Flow<String?> = context.dataStore.data.map { it[Keys.LOGGED_IN_USER_ID] }
    val isDarkMode: Flow<Boolean?> = context.dataStore.data.map { it[Keys.IS_DARK_MODE] }
    val hasCompletedTour: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAS_COMPLETED_TOUR] ?: false }
    val divarBotActive: Flow<Boolean> = context.dataStore.data.map { it[Keys.DIVAR_BOT_ACTIVE] ?: true }

    suspend fun setLoggedInUserId(userId: String?) {
        context.dataStore.edit { prefs ->
            if (userId == null) prefs.remove(Keys.LOGGED_IN_USER_ID)
            else prefs[Keys.LOGGED_IN_USER_ID] = userId
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_MODE] = enabled }
    }

    suspend fun setHasCompletedTour(completed: Boolean) {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_TOUR] = completed }
    }

    suspend fun setDivarBotActive(active: Boolean) {
        context.dataStore.edit { it[Keys.DIVAR_BOT_ACTIVE] = active }
    }
}
