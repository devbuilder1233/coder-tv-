package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectMode
import com.example.data.model.EpgPresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "worldcast_prefs")

data class UserPrefs(
    val httpsOnly: Boolean = false,
    val epgUrl: String = EpgPresets.items.first().url,
    val customM3uUrl: String = "",
    val lastChannelSyncMs: Long = 0L,
    val lastEpgSyncMs: Long = 0L,
    val aspectMode: AspectMode = AspectMode.FIT
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val EPG_URL = stringPreferencesKey("epg_url")
        val CUSTOM_M3U_URL = stringPreferencesKey("custom_m3u_url")
        val LAST_CHANNEL_SYNC = longPreferencesKey("last_channel_sync_ms")
        val LAST_EPG_SYNC = longPreferencesKey("last_epg_sync_ms")
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        val savedAspect = prefs[Keys.ASPECT_MODE]
        val aspect = AspectMode.entries.firstOrNull { it.name == savedAspect } ?: AspectMode.FIT
        UserPrefs(
            httpsOnly = prefs[Keys.HTTPS_ONLY] ?: false,
            epgUrl = prefs[Keys.EPG_URL] ?: EpgPresets.items.first().url,
            customM3uUrl = prefs[Keys.CUSTOM_M3U_URL] ?: "",
            lastChannelSyncMs = prefs[Keys.LAST_CHANNEL_SYNC] ?: 0L,
            lastEpgSyncMs = prefs[Keys.LAST_EPG_SYNC] ?: 0L,
            aspectMode = aspect
        )
    }

    suspend fun setHttpsOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HTTPS_ONLY] = enabled }
    }

    suspend fun setEpgUrl(url: String) {
        context.dataStore.edit { it[Keys.EPG_URL] = url.trim() }
    }

    suspend fun setCustomM3uUrl(url: String) {
        context.dataStore.edit { it[Keys.CUSTOM_M3U_URL] = url.trim() }
    }

    suspend fun setLastChannelSyncMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_CHANNEL_SYNC] = timestampMs }
    }

    suspend fun setLastEpgSyncMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_EPG_SYNC] = timestampMs }
    }

    suspend fun setAspectMode(mode: AspectMode) {
        context.dataStore.edit { it[Keys.ASPECT_MODE] = mode.name }
    }
}
