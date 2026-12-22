package com.example.ui.util

import com.example.data.model.AutoEqFilterSpec
import com.example.data.model.AutoEqFilterType
import com.example.data.model.AutoEqProfile
import kotlin.math.abs

object AutoEqParser {

    private val preampRegex = Regex(
        """^\s*Preamp:\s*([+-]?\d+(?:[.,]\d+)?)\s*dB""",
        RegexOption.IGNORE_CASE
    )

    private val filterRegex = Regex(
        """^\s*Filter(?:\s+\d+)?:\s*(ON|OFF)\s+([A-Z]+)\s+Fc\s+([+-]?\d+(?:[.,]\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:[.,]\d+)?)\s*dB(?:\s+Q\s+([+-]?\d+(?:[.,]\d+)?))?""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        rawText: String,
        profileName: String
    ): Result<AutoEqProfile> = runCatching {
        require(rawText.isNotBlank()) { "AutoEq file is empty." }
        var preampDb = 0f
        val filters = mutableListOf<AutoEqFilterSpec>()

        rawText.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach

            preampRegex.find(trimmed)?.let { match ->
                val rawPreamp = match.groupValues[1].replace(',', '.').toFloatOrNull()
                if (rawPreamp != null && rawPreamp.isFinite()) {
                    preampDb = rawPreamp.coerceIn(-24f, 12f)
                }
                return@forEach
            }

            filterRegex.find(trimmed)?.let { match ->
                val state = match.groupValues[1].uppercase()
                if (state != "ON") return@forEach

                val typeToken = match.groupValues[2].uppercase()
                val filterType = when (typeToken) {
                    "PK", "PEQ", "PEAKING" -> AutoEqFilterType.PEAKING
                    "LS", "LSC", "LOWSHELF", "LOW_SHELF" -> AutoEqFilterType.LOW_SHELF
                    "HS", "HSC", "HIGHSHELF", "HIGH_SHELF" -> AutoEqFilterType.HIGH_SHELF
                    else -> null
                } ?: return@forEach

                val freqHz = match.groupValues[3].replace(',', '.').toFloatOrNull()
                    ?.takeIf { it.isFinite() }
                    ?.coerceIn(20f, 20_000f)
                    ?: return@forEach

                val gainDb = match.groupValues[4].replace(',', '.').toFloatOrNull()
                    ?.takeIf { it.isFinite() }
                    ?.coerceIn(-24f, 24f)
                    ?: return@forEach

                val qValue = match.groupValues.getOrNull(5)
                    ?.takeIf { it.isNotBlank() }
                    ?.replace(',', '.')
                    ?.toFloatOrNull()
                    ?.takeIf { it.isFinite() }
                    ?.coerceIn(0.1f, 20f)
                    ?: if (filterType == AutoEqFilterType.PEAKING) 1.41f else 0.707f

                if (abs(gainDb) >= 0.01f) {
                    filters += AutoEqFilterSpec(
                        enabled = true,
                        type = filterType,
                        freqHz = freqHz,
                        gainDb = gainDb,
                        q = qValue
                    )
                }
            }
        }

        require(filters.isNotEmpty()) {
            "No valid EqualizerAPO AutoEq filters found in this file."
        }

        AutoEqProfile(
            name = sanitizeProfileName(profileName),
            sourceFormat = "ParametricEQ",
            preampDb = preampDb,
            filters = filters.take(24)
        )
    }

    fun sanitizeProfileName(rawName: String): String {
        return rawName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace(Regex("""\s+ParametricEQ$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { "AutoEq Profile" }
    }
}
