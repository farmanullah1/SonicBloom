package com.example.ui.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Portable JSON format for sharing and importing custom 10-band EQ curves offline.
 */
@Serializable
data class EqPresetJsonPayload(
    val schemaVersion: Int = 1,
    val name: String,
    val dspBandsMb: List<Int>,
    val preampGainDb: Float = 0.0f,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val stereoWidth: Float = 1.0f,
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.35f,
    val nightCompressorEnabled: Boolean = false
) {
    fun sanitized(): EqPresetJsonPayload = copy(
        name = name.trim().ifBlank { "Custom Curve" }.take(40),
        dspBandsMb = List(10) { idx -> dspBandsMb.getOrElse(idx) { 0 }.coerceIn(-1500, 1500) },
        preampGainDb = preampGainDb.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f,
        bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
        virtualizerStrength = virtualizerStrength.coerceIn(0, 1000),
        stereoWidth = stereoWidth.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: 1f,
        crossfeedStrength = crossfeedStrength.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.35f
    )
}

object EqPresetJsonCodec {
    private const val DIR_NAME = "shared_eq_presets"
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun encode(payload: EqPresetJsonPayload): String =
        json.encodeToString(payload.sanitized())

    fun decode(raw: String): Result<EqPresetJsonPayload> = runCatching {
        val parsed = json.decodeFromString<EqPresetJsonPayload>(raw)
        require(parsed.dspBandsMb.isNotEmpty()) { "EQ preset has no frequency bands." }
        parsed.sanitized()
    }

    fun sharePresetJson(context: Context, payload: EqPresetJsonPayload): Result<Unit> = runCatching {
        val safe = payload.sanitized()
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val slug = safe.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "eq_preset" }
        val file = File(dir, "sonicbloom_eq_$slug.json")
        file.writeText(encode(safe), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "SonicBloom EQ Curve: ${safe.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share EQ Preset JSON").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
