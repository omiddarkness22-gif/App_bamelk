package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bamelk_prefs")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val DIVAR_BOT_ACTIVE = booleanPreferencesKey("divar_bot_active")
    }

    val hasCompletedTour: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAS_COMPLETED_TOUR] ?: false }
    val divarBotActive: Flow<Boolean> = context.dataStore.data.map { it[Keys.DIVAR_BOT_ACTIVE] ?: true }

    suspend fun setHasCompletedTour(completed: Boolean) {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_TOUR] = completed }
    }

    suspend fun setDivarBotActive(active: Boolean) {
        context.dataStore.edit { it[Keys.DIVAR_BOT_ACTIVE] = active }
    }
}
