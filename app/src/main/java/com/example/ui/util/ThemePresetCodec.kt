package com.example.ui.util

import com.example.data.model.ThemePresetBundle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull

object ThemePresetCodec {
    private const val MAX_CUSTOM_PRESETS = 12

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun encodeBundle(bundle: ThemePresetBundle): String {
        return json.encodeToString(bundle.sanitized().copy(isBuiltIn = false))
    }

    fun decodeBundle(rawJson: String): Result<ThemePresetBundle> = runCatching {
        require(rawJson.isNotBlank()) { "Theme preset file is empty." }
        val element = json.parseToJsonElement(rawJson)
        val obj = element.jsonObject
        val version = obj["version"]?.jsonPrimitive?.intOrNull ?: 1
        require(version in 1..ThemePresetBundle.CURRENT_VERSION) {
            "Unsupported theme preset version ($version)."
        }
        val decoded = json.decodeFromString<ThemePresetBundle>(rawJson)
        decoded.sanitized().copy(isBuiltIn = false)
    }

    fun encodeCustomPresetList(presets: List<ThemePresetBundle>): String {
        val cleaned = presets
            .map { it.sanitized().copy(isBuiltIn = false) }
            .distinctBy { it.name.lowercase() }
            .take(MAX_CUSTOM_PRESETS)
        return json.encodeToString(cleaned)
    }

    fun decodeCustomPresetList(rawJson: String): List<ThemePresetBundle> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<ThemePresetBundle>>(rawJson)
                .map { it.sanitized().copy(isBuiltIn = false) }
                .distinctBy { it.name.lowercase() }
                .take(MAX_CUSTOM_PRESETS)
        }.getOrDefault(emptyList())
    }
}
