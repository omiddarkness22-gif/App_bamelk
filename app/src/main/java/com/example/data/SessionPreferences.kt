package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bamelk_prefs")

data class CloudflareSession(
    val baseUrl: String = SessionPreferences.DEFAULT_CLOUDFLARE_BASE_URL,
    val token: String = "",
    val userId: String = "",
    val username: String = ""
) {
    val isAuthenticated: Boolean
        get() = baseUrl.isNotBlank() && token.isNotBlank() && userId.isNotBlank()
}

class SessionPreferences(private val context: Context) {
    companion object {
        const val DEFAULT_CLOUDFLARE_BASE_URL = "https://app-api.bamelkdez.ir"
    }

    private object Keys {
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val DIVAR_BOT_ACTIVE = booleanPreferencesKey("divar_bot_active")
        val SHOWN_NOTIFICATION_IDS = stringSetPreferencesKey("shown_notification_ids")
        val NOTIFIED_EXPIRED_PROPERTY_KEYS = stringSetPreferencesKey("notified_expired_property_keys")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val FAVORITE_PROPERTY_IDS = stringSetPreferencesKey("favorite_property_ids")
        val FAVORITE_BUYER_IDS = stringSetPreferencesKey("favorite_buyer_ids")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val HAS_PROMPTED_BIOMETRIC = booleanPreferencesKey("has_prompted_biometric")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BACKEND_MODE = stringPreferencesKey("backend_mode")
        val CLOUDFLARE_BASE_URL = stringPreferencesKey("cloudflare_base_url")
        val CLOUDFLARE_AUTH_TOKEN = stringPreferencesKey("cloudflare_auth_token")
        val CLOUDFLARE_USER_ID = stringPreferencesKey("cloudflare_user_id")
        val CLOUDFLARE_USERNAME = stringPreferencesKey("cloudflare_username")
    }

    val hasCompletedTour: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAS_COMPLETED_TOUR] ?: false }
    val favoritePropertyIds: Flow<Set<String>> = context.dataStore.data.map { it[Keys.FAVORITE_PROPERTY_IDS] ?: emptySet() }
    val favoriteBuyerIds: Flow<Set<String>> = context.dataStore.data.map { it[Keys.FAVORITE_BUYER_IDS] ?: emptySet() }
    val divarBotActive: Flow<Boolean> = context.dataStore.data.map { it[Keys.DIVAR_BOT_ACTIVE] ?: true }
    val biometricLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.BIOMETRIC_LOCK_ENABLED] ?: false }
    val hasPromptedBiometric: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAS_PROMPTED_BIOMETRIC] ?: false }
    val themeMode: Flow<String> = context.dataStore.data.map { it[Keys.THEME_MODE] ?: "dark" }
    val backendMode: Flow<String> = context.dataStore.data.map { it[Keys.BACKEND_MODE] ?: "cloudflare" }
    val cloudflareBaseUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CLOUDFLARE_BASE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_CLOUDFLARE_BASE_URL
    }
    val cloudflareSession: Flow<CloudflareSession> = context.dataStore.data.map { prefs ->
        CloudflareSession(
            baseUrl = prefs[Keys.CLOUDFLARE_BASE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_CLOUDFLARE_BASE_URL,
            token = prefs[Keys.CLOUDFLARE_AUTH_TOKEN] ?: "",
            userId = prefs[Keys.CLOUDFLARE_USER_ID] ?: "",
            username = prefs[Keys.CLOUDFLARE_USERNAME] ?: ""
        )
    }

    suspend fun getCloudflareSessionNow(): CloudflareSession = cloudflareSession.first()

    suspend fun getBackendModeNow(): String = backendMode.first()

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

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setBackendMode(mode: String) {
        context.dataStore.edit { it[Keys.BACKEND_MODE] = mode }
    }

    suspend fun setCloudflareBaseUrl(url: String) {
        context.dataStore.edit { it[Keys.CLOUDFLARE_BASE_URL] = url.trim().trimEnd('/') }
    }

    suspend fun saveCloudflareSession(baseUrl: String, token: String, userId: String, username: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKEND_MODE] = "cloudflare"
            prefs[Keys.CLOUDFLARE_BASE_URL] = baseUrl.trim().trimEnd('/')
            prefs[Keys.CLOUDFLARE_AUTH_TOKEN] = token
            prefs[Keys.CLOUDFLARE_USER_ID] = userId
            prefs[Keys.CLOUDFLARE_USERNAME] = username
        }
    }

    suspend fun clearCloudflareAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CLOUDFLARE_AUTH_TOKEN)
            prefs.remove(Keys.CLOUDFLARE_USER_ID)
            prefs.remove(Keys.CLOUDFLARE_USERNAME)
        }
    }

    suspend fun getShownNotificationIds(): Set<String> {
        return context.dataStore.data.map { it[Keys.SHOWN_NOTIFICATION_IDS] ?: emptySet() }.first()
    }

    suspend fun markNotificationsShown(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SHOWN_NOTIFICATION_IDS] ?: emptySet()
            val merged = (current + ids).toList().takeLast(500).toSet()
            prefs[Keys.SHOWN_NOTIFICATION_IDS] = merged
        }
    }

    suspend fun clearShownNotificationIds() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SHOWN_NOTIFICATION_IDS)
        }
    }

    suspend fun getNotifiedExpiredPropertyKeys(): Set<String> {
        return context.dataStore.data.map { it[Keys.NOTIFIED_EXPIRED_PROPERTY_KEYS] ?: emptySet() }.first()
    }

    suspend fun markExpiredPropertiesNotified(keys: Collection<String>) {
        if (keys.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.NOTIFIED_EXPIRED_PROPERTY_KEYS] ?: emptySet()
            val merged = (current + keys).toList().takeLast(500).toSet()
            prefs[Keys.NOTIFIED_EXPIRED_PROPERTY_KEYS] = merged
        }
    }

    suspend fun getDismissedUpdateVersion(): String {
        return context.dataStore.data.map { it[Keys.DISMISSED_UPDATE_VERSION] ?: "" }.first()
    }

    suspend fun setDismissedUpdateVersion(tag: String) {
        context.dataStore.edit { prefs ->
            if (tag.isBlank()) {
                prefs.remove(Keys.DISMISSED_UPDATE_VERSION)
            } else {
                prefs[Keys.DISMISSED_UPDATE_VERSION] = tag.trim()
            }
        }
    }

    suspend fun toggleFavoriteProperty(propertyId: String) {
        if (propertyId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_PROPERTY_IDS] ?: emptySet()
            prefs[Keys.FAVORITE_PROPERTY_IDS] = if (propertyId in current) {
                current - propertyId
            } else {
                current + propertyId
            }
        }
    }

    suspend fun toggleFavoriteBuyer(buyerId: String) {
        if (buyerId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_BUYER_IDS] ?: emptySet()
            prefs[Keys.FAVORITE_BUYER_IDS] = if (buyerId in current) {
                current - buyerId
            } else {
                current + buyerId
            }
        }
    }
}
