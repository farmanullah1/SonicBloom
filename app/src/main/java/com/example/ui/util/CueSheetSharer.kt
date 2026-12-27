package com.example.ui.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.TrackBookmark
import java.io.File

/**
 * Exports `.cue` chapter sheets to `cacheDir/shared_cues/` and shares them offline
 * via [FileProvider] with zero extra permissions.
 */
object CueSheetSharer {

    private const val DIR_NAME = "shared_cues"
    private const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun purgeExpired(context: Context) {
        val dir = File(context.cacheDir, DIR_NAME)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
    }

    fun shareCueSheet(
        context: Context,
        trackTitle: String,
        bookmarks: List<TrackBookmark>,
        notesByKey: Map<String, String>
    ): Result<Unit> = runCatching {
        require(bookmarks.isNotEmpty()) { "Add at least one bookmark or chapter first." }
        purgeExpired(context)
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val safeBase = trackTitle
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .take(48)
            .ifBlank { "chapters" }
        val cueFile = File(dir, "$safeBase.cue")
        val content = CueSheetParser.exportCueSheet(
            title = trackTitle,
            audioFileName = "$safeBase.audio",
            bookmarks = bookmarks,
            notesByKey = notesByKey
        )
        cueFile.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cueFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$trackTitle (.cue)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export .cue Chapters").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
