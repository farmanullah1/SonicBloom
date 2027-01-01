package com.example.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.model.Phase26StudioConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object Phase26PreferencesKeys {
    val PHASE26_CONFIG_JSON = stringPreferencesKey("phase26_studio_config_json")
}

internal object Phase26PreferencesHelper {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun applyTo(prefs: Preferences, base: PlayerPreferences): PlayerPreferences {
        val raw = prefs[Phase26PreferencesKeys.PHASE26_CONFIG_JSON] ?: return base
        val parsed = runCatching {
            json.decodeFromString<Phase26StudioConfig>(raw).sanitized()
        }.getOrDefault(Phase26StudioConfig())
        return base.copy(studioExt = parsed)
    }

    suspend fun updateConfig(
        store: DataStore<Preferences>,
        transform: (Phase26StudioConfig) -> Phase26StudioConfig
    ) {
        store.edit { prefs ->
            val current = prefs[Phase26PreferencesKeys.PHASE26_CONFIG_JSON]?.let { raw ->
                runCatching { json.decodeFromString<Phase26StudioConfig>(raw) }.getOrNull()
            } ?: Phase26StudioConfig()
            val next = transform(current).sanitized()
            prefs[Phase26PreferencesKeys.PHASE26_CONFIG_JSON] = json.encodeToString(next)
        }
    }

    suspend fun setConfig(store: DataStore<Preferences>, config: Phase26StudioConfig) {
        val clean = config.sanitized()
        store.edit { prefs ->
            prefs[Phase26PreferencesKeys.PHASE26_CONFIG_JSON] = json.encodeToString(clean)
        }
    }

    suspend fun restoreFromBackup(store: DataStore<Preferences>, payload: Phase26StudioConfig?) {
        if (payload == null) return
        setConfig(store, payload)
    }
}
