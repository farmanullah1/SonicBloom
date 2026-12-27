package com.example.ui.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.ThemePresetBundle
import java.io.File

/**
 * Writes sanitized theme preset JSON files into `cacheDir/shared_presets/` and builds
 * zero-permission `FileProvider` share intents with automatic 24-hour cache cleanup.
 */
object ThemePresetSharer {
    private const val SHARED_PRESETS_DIR = "shared_presets"
    private const val MAX_CACHE_AGE_MS = 24L * 60L * 60L * 1000L

    fun purgeExpiredSharedPresets(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        runCatching {
            val dir = File(context.cacheDir, SHARED_PRESETS_DIR)
            if (!dir.exists()) return
            dir.listFiles()?.forEach { file ->
                if (nowMillis - file.lastModified() > MAX_CACHE_AGE_MS) {
                    file.delete()
                }
            }
        }
    }

    fun writeSharedPresetFile(context: Context, bundle: ThemePresetBundle): Result<File> = runCatching {
        purgeExpiredSharedPresets(context)
        val dir = File(context.cacheDir, SHARED_PRESETS_DIR).apply {
            if (!exists()) mkdirs()
        }
        val slug = bundle.name
            .lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(32)
            .ifEmpty { "sonicbloom_theme" }
        val file = File(dir, "$slug.json")
        val encoded = ThemePresetCodec.encodeBundle(bundle)
        file.writeText(encoded, Charsets.UTF_8)
        file
    }

    fun buildShareIntent(context: Context, bundle: ThemePresetBundle): Result<Intent> =
        writeSharedPresetFile(context, bundle).map { file ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SonicBloom Theme: ${bundle.name}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Share theme preset").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
}
