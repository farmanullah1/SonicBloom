package com.example.ui.util

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import com.example.data.model.AudioTrack
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

data class FileTagPayload(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val lyrics: String? = null,
    val artworkBytes: ByteArray? = null,
    val artworkMimeType: String? = null,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null
)

enum class FileWriteStatus {
    WRITTEN,
    REQUIRES_PERMISSION,
    UNSUPPORTED_FORMAT,
    FAILED
}

data class FileWriteResult(
    val track: AudioTrack,
    val status: FileWriteStatus,
    val recoverableIntent: PendingIntent? = null,
    val message: String? = null
)

data class BatchFileWriteSummary(
    val writtenCount: Int,
    val unsupportedCount: Int,
    val failedCount: Int,
    val permissionRequiredTracks: List<AudioTrack>,
    val permissionIntent: PendingIntent? = null
)

sealed interface PendingMediaStoreWriteAction {
    data class SingleTrackTags(
        val track: AudioTrack,
        val payload: FileTagPayload
    ) : PendingMediaStoreWriteAction

    data class BatchTrackTags(
        val tracks: List<AudioTrack>,
        val artist: String?,
        val album: String?,
        val genre: String?,
        val year: Int?
    ) : PendingMediaStoreWriteAction

    data class TrackLyricsEmbed(
        val track: AudioTrack,
        val rawLrc: String
    ) : PendingMediaStoreWriteAction
}

object AudioTagWriter {

    private const val MAX_REWRITE_BYTES = 128 * 1024 * 1024
    private const val MAX_ARTWORK_EMBED_BYTES = 2 * 1024 * 1024

    fun supportsEmbeddedTagWriteback(mimeType: String, headerBytes: ByteArray? = null): Boolean {
        if (headerBytes != null && headerBytes.size >= 4) {
            if (isFlacHeader(headerBytes)) return true
            if (isId3Header(headerBytes)) return true
            if (Mp4TagWriter.isMp4Header(headerBytes)) return true
            if (OggTagWriter.isOggHeader(headerBytes)) return true
            if (WavTagWriter.isWavHeader(headerBytes)) return true
        }
        val lower = mimeType.lowercase()
        return lower.contains("mpeg") ||
            lower.contains("mp3") ||
            lower.contains("flac") ||
            lower.contains("mp4") ||
            lower.contains("m4a") ||
            lower.contains("aac") ||
            lower.contains("ogg") ||
            lower.contains("vorbis") ||
            lower.contains("opus") ||
            lower.contains("wav") ||
            lower.contains("wave")
    }

    fun readArtworkPayload(context: Context, artUriString: String?): Pair<ByteArray, String>? {
        val raw = artUriString?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = runCatching { raw.toUri() }.getOrNull() ?: return null
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_ARTWORK_EMBED_BYTES) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val mime = when {
            bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'N'.code.toByte() &&
                bytes[3] == 'G'.code.toByte() -> "image/png"
            else -> "image/jpeg"
        }
        return bytes to mime
    }

    fun rewriteAudioBytes(
        originalBytes: ByteArray,
        mimeType: String,
        payload: FileTagPayload
    ): Result<ByteArray> = runCatching {
        if (originalBytes.isEmpty()) error("Audio file is empty.")
        when {
            isFlacHeader(originalBytes) -> rewriteFlacBytes(originalBytes, payload)
            Mp4TagWriter.isMp4Header(originalBytes) -> Mp4TagWriter.rewriteMp4Bytes(originalBytes, payload)
            OggTagWriter.isOggHeader(originalBytes) -> OggTagWriter.rewriteOggBytes(originalBytes, payload)
            WavTagWriter.isWavHeader(originalBytes) -> WavTagWriter.rewriteWavBytes(originalBytes, payload)
            isId3Header(originalBytes) || mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) ->
                rewriteMp3Bytes(originalBytes, payload)
            else -> error("Embedded tag writeback supports MP3, FLAC, M4A, OGG, Opus, and WAV files.")
        }
    }

    fun writeTagsToTrack(
        context: Context,
        track: AudioTrack,
        payload: FileTagPayload
    ): FileWriteResult {
        val uri = runCatching { track.contentUri.toUri() }.getOrNull()
            ?: return FileWriteResult(track, FileWriteStatus.FAILED, message = "Invalid audio URI.")
        val resolver = context.contentResolver

        val probeBytes = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(16)
                val count = stream.read(buf)
                if (count > 0) buf.copyOf(count) else ByteArray(0)
            }
        }.getOrNull() ?: return FileWriteResult(
            track = track,
            status = FileWriteStatus.FAILED,
            message = "Unable to open audio file for reading."
        )

        if (!supportsEmbeddedTagWriteback(track.mimeType, probeBytes)) {
            return FileWriteResult(
                track = track,
                status = FileWriteStatus.UNSUPPORTED_FORMAT,
                message = "Embedded tag writeback supports MP3, FLAC, M4A, OGG, Opus, and WAV files."
            )
        }

        val originalBytes = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_REWRITE_BYTES) {
                        error("Audio file exceeds 128 MB rewrite safety cap.")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: error("Audio stream unavailable.")
        }.getOrElse { err ->
            return FileWriteResult(
                track = track,
                status = FileWriteStatus.FAILED,
                message = err.localizedMessage ?: "Failed to read audio bytes."
            )
        }

        val updatedResult = rewriteAudioBytes(originalBytes, track.mimeType, payload)
        val updatedBytes = updatedResult.getOrElse { err ->
            return FileWriteResult(
                track = track,
                status = FileWriteStatus.UNSUPPORTED_FORMAT,
                message = err.localizedMessage ?: "Unsupported audio container."
            )
        }

        return try {
            val pfd = resolver.openFileDescriptor(uri, "rw")
                ?: return FileWriteResult(
                    track = track,
                    status = FileWriteStatus.FAILED,
                    message = "Audio file is not writable."
                )
            pfd.use { descriptor ->
                FileOutputStream(descriptor.fileDescriptor).use { fos ->
                    fos.channel.position(0L)
                    fos.write(updatedBytes)
                    fos.channel.truncate(updatedBytes.size.toLong())
                    fos.flush()
                    runCatching { descriptor.fileDescriptor.sync() }
                }
            }
            FileWriteResult(track = track, status = FileWriteStatus.WRITTEN)
        } catch (sec: SecurityException) {
            val recoverableIntent = if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q &&
                sec is RecoverableSecurityException
            ) {
                sec.userAction.actionIntent
            } else {
                null
            }
            FileWriteResult(
                track = track,
                status = FileWriteStatus.REQUIRES_PERMISSION,
                recoverableIntent = recoverableIntent,
                message = "Write approval required for audio file."
            )
        } catch (err: Throwable) {
            FileWriteResult(
                track = track,
                status = FileWriteStatus.FAILED,
                message = err.localizedMessage ?: "Unable to write tags to audio file."
            )
        }
    }

    fun writeTagsBatch(
        context: Context,
        tracks: List<AudioTrack>,
        payloadProvider: (AudioTrack) -> FileTagPayload
    ): BatchFileWriteSummary {
        var written = 0
        var unsupported = 0
        var failed = 0
        val permissionRequired = mutableListOf<AudioTrack>()
        var qRecoverable: PendingIntent? = null

        for (track in tracks) {
            val res = writeTagsToTrack(context, track, payloadProvider(track))
            when (res.status) {
                FileWriteStatus.WRITTEN -> written++
                FileWriteStatus.UNSUPPORTED_FORMAT -> unsupported++
                FileWriteStatus.REQUIRES_PERMISSION -> {
                    permissionRequired.add(track)
                    if (qRecoverable == null) {
                        qRecoverable = res.recoverableIntent
                    }
                }
                FileWriteStatus.FAILED -> failed++
            }
        }

        val permissionIntent = if (permissionRequired.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val uris = permissionRequired
                    .filter { !it.isImported }
                    .mapNotNull { runCatching { it.contentUri.toUri() }.getOrNull() }
                if (uris.isNotEmpty()) {
                    runCatching {
                        MediaStore.createWriteRequest(context.contentResolver, uris)
                    }.getOrNull()
                } else {
                    qRecoverable
                }
            } else {
                qRecoverable
            }
        } else {
            null
        }

        return BatchFileWriteSummary(
            writtenCount = written,
            unsupportedCount = unsupported,
            failedCount = failed,
            permissionRequiredTracks = permissionRequired,
            permissionIntent = permissionIntent
        )
    }

    fun rewriteMp3Bytes(bytes: ByteArray, payload: FileTagPayload): ByteArray =
        Id3v24Codec.rewriteMp3Bytes(bytes, payload)

    internal fun buildId3v24TagBytes(existingTagBytes: ByteArray?, payload: FileTagPayload): ByteArray =
        Id3v24Codec.buildId3v24TagBytes(existingTagBytes, payload)

    fun rewriteFlacBytes(bytes: ByteArray, payload: FileTagPayload): ByteArray =
        FlacVorbisCodec.rewriteFlacBytes(bytes, payload)

    internal fun applyVorbisCommentUpdates(
        existing: List<String>,
        payload: FileTagPayload,
        includeArtwork: Boolean = false
    ): List<String> = FlacVorbisCodec.applyVorbisCommentUpdates(existing, payload, includeArtwork)

    internal fun parseVorbisCommentSlice(data: ByteArray, offset: Int): Pair<String, List<String>> =
        FlacVorbisCodec.parseVorbisCommentSlice(data, offset)

    internal fun encodeVorbisCommentBlock(vendor: String, comments: List<String>): ByteArray =
        FlacVorbisCodec.encodeVorbisCommentBlock(vendor, comments)

    internal fun encodeFlacPictureBlock(imageBytes: ByteArray, mimeType: String): ByteArray =
        FlacVorbisCodec.encodeFlacPictureBlock(imageBytes, mimeType)

    private fun isId3Header(bytes: ByteArray): Boolean = Id3v24Codec.isId3Header(bytes)

    private fun isFlacHeader(bytes: ByteArray): Boolean = FlacVorbisCodec.isFlacHeader(bytes)
}
