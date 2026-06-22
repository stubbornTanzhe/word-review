package com.example.wordreview.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val speechRateKey = floatPreferencesKey(SPEECH_RATE_KEY)
    private val baseUrlKey = stringPreferencesKey(BASE_URL_KEY)

    val speechRate: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[speechRateKey] ?: DEFAULT_SPEECH_RATE
    }

    val baseUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[baseUrlKey] ?: DEFAULT_BASE_URL
    }

    suspend fun setSpeechRate(rate: Float) {
        context.dataStore.edit { prefs ->
            prefs[speechRateKey] = rate.coerceIn(MIN_RATE, MAX_RATE)
        }
    }

    suspend fun setBaseUrl(url: String) {
        val normalized = url.trim().removeSuffix("/")
        context.dataStore.edit { prefs ->
            prefs[baseUrlKey] = if (normalized.isEmpty()) DEFAULT_BASE_URL else normalized
        }
    }

    companion object {
        // Default points at the host's Tailscale IP so any device on the same
        // tailnet (including the pad) works out of the box. Override in
        // Settings if running without Tailscale (e.g. emulator -> 10.0.2.2).
        const val DEFAULT_BASE_URL = "http://100.117.242.117:8765"
        const val DEFAULT_SPEECH_RATE = 0.85f
        const val MIN_RATE = 0.4f
        const val MAX_RATE = 1.6f

        private const val SPEECH_RATE_KEY = "speech_rate"
        private const val BASE_URL_KEY = "base_url"
    }
}
