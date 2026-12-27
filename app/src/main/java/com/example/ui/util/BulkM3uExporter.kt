package com.example.ui.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.AudioTrack
import com.example.data.model.PlaylistInfo
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports multiple playlists into portable UTF-8 `.m3u8` files bundled inside a single offline ZIP
 * archive and shares it via [FileProvider] (`shared_playlists/`).
 */
object BulkM3uExporter {

    private const val DIR_NAME = "shared_playlists"

    fun formatM3u8(tracks: List<AudioTrack>): String = buildString {
        appendLine("#EXTM3U")
        for (track in tracks) {
            val sec = (track.durationMs / 1000L).coerceAtLeast(0L)
            val artist = track.artist.ifBlank { "Unknown Artist" }
            val title = track.title.ifBlank { "Untitled" }
            appendLine("#EXTINF:$sec,$artist - $title")
            appendLine(track.contentUri.ifBlank { "$artist - $title.mp3" })
        }
    }

    fun writeZipArchive(
        outputFile: File,
        playlists: List<Pair<PlaylistInfo, List<AudioTrack>>>
    ): Int {
        outputFile.parentFile?.mkdirs()
        var exportedCount = 0
        val usedNames = mutableSetOf<String>()
        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            for ((playlist, tracks) in playlists) {
                if (tracks.isEmpty()) continue
                val baseSlug = playlist.name.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "playlist_${playlist.id}" }
                var candidate = "$baseSlug.m3u8"
                var suffix = 2
                while (!usedNames.add(candidate)) {
                    candidate = "${baseSlug}_$suffix.m3u8"
                    suffix++
                }
                zos.putNextEntry(ZipEntry(candidate))
                zos.write(formatM3u8(tracks).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                exportedCount++
            }
        }
        return exportedCount
    }

    fun shareAllPlaylistsZip(
        context: Context,
        playlists: List<Pair<PlaylistInfo, List<AudioTrack>>>
    ): Result<Int> = runCatching {
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val zipFile = File(dir, "sonicbloom_playlists.zip")
        val count = writeZipArchive(zipFile, playlists)
        require(count > 0) { "No non-empty playlists to export." }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "SonicBloom Playlists ($count M3U8 files)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Export Playlists (.m3u8 ZIP)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        count
    }
}
