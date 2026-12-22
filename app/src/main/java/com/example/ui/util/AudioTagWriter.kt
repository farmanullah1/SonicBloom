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
    private const val ID3_PADDING_BYTES = 128
    private const val VORBIS_DEFAULT_VENDOR = "SonicBloom"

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

    fun rewriteMp3Bytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        val audioStartOffset = if (isId3Header(bytes)) {
            val major = bytes[3].toInt() and 0xFF
            val headerFlags = bytes[5].toInt() and 0xFF
            val tagBodySize = decodeSyncSafe(bytes, 6)
            val footerSize = if (major == 4 && (headerFlags and 0x10) != 0) 10 else 0
            (10 + tagBodySize + footerSize).coerceIn(10, bytes.size)
        } else {
            0
        }
        val existingTagBytes = if (audioStartOffset > 0) bytes.copyOfRange(0, audioStartOffset) else null
        val newTagBytes = buildId3v24TagBytes(existingTagBytes, payload)
        val out = ByteArrayOutputStream(newTagBytes.size + (bytes.size - audioStartOffset))
        out.write(newTagBytes)
        out.write(bytes, audioStartOffset, bytes.size - audioStartOffset)
        return out.toByteArray()
    }

    internal fun buildId3v24TagBytes(existingTagBytes: ByteArray?, payload: FileTagPayload): ByteArray {
        val replacedIds = buildSet {
            if (payload.title != null) add("TIT2")
            if (payload.artist != null) add("TPE1")
            if (payload.album != null) add("TALB")
            if (payload.genre != null) add("TCON")
            if (payload.year != null) {
                add("TDRC")
                add("TYER")
            }
            if (payload.lyrics != null) add("USLT")
            if (payload.artworkBytes != null && payload.artworkBytes.isNotEmpty()) add("APIC")
        }
        val replacedTxxxDescs = buildSet {
            if (payload.replayGainTrackDb != null) add("REPLAYGAIN_TRACK_GAIN")
            if (payload.replayGainAlbumDb != null) add("REPLAYGAIN_ALBUM_GAIN")
        }

        val preservedFrames = mutableListOf<Pair<String, ByteArray>>()
        if (existingTagBytes != null && isId3Header(existingTagBytes)) {
            val major = existingTagBytes[3].toInt() and 0xFF
            val headerFlags = existingTagBytes[5].toInt() and 0xFF
            val tagBodySize = decodeSyncSafe(existingTagBytes, 6)
            if (major in 3..4) {
                var pos = 10
                val tagLimit = (10 + tagBodySize).coerceAtMost(existingTagBytes.size)
                if ((headerFlags and 0x40) != 0 && pos + 4 <= tagLimit) {
                    pos += if (major == 4) {
                        decodeSyncSafe(existingTagBytes, pos).coerceAtLeast(4)
                    } else {
                        (readBeInt(existingTagBytes, pos) + 4).coerceAtLeast(4)
                    }
                }

                while (pos + 10 <= tagLimit) {
                    val frameId = String(existingTagBytes, pos, 4, Charsets.ISO_8859_1)
                    if (frameId.all { it == '\u0000' }) break
                    if (!isValidFrameId(frameId)) break

                    val frameSize = if (major == 4) {
                        decodeSyncSafe(existingTagBytes, pos + 4)
                    } else {
                        readBeInt(existingTagBytes, pos + 4)
                    }
                    if (frameSize <= 0 || pos + 10 + frameSize > tagLimit) break

                    val frameData = existingTagBytes.copyOfRange(pos + 10, pos + 10 + frameSize)
                    val dropTxxx = frameId == "TXXX" &&
                        replacedTxxxDescs.isNotEmpty() &&
                        extractTxxxDescription(frameData)?.uppercase() in replacedTxxxDescs

                    if (!replacedIds.contains(frameId) && !dropTxxx) {
                        preservedFrames.add(frameId to frameData)
                    }
                    pos += 10 + frameSize
                }
            }
        }

        val framesStream = ByteArrayOutputStream()
        for ((frameId, frameData) in preservedFrames) {
            writeId3v24Frame(framesStream, frameId, frameData)
        }
        payload.title?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TIT2", encodeTextFramePayloadUtf8(it))
        }
        payload.artist?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TPE1", encodeTextFramePayloadUtf8(it))
        }
        payload.album?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TALB", encodeTextFramePayloadUtf8(it))
        }
        payload.genre?.trim()?.takeIf { it.isNotEmpty() }?.let {
            writeId3v24Frame(framesStream, "TCON", encodeTextFramePayloadUtf8(it))
        }
        payload.year?.takeIf { it > 0 }?.let { year ->
            writeId3v24Frame(framesStream, "TDRC", encodeTextFramePayloadUtf8(year.toString()))
        }
        payload.lyrics?.trim()?.takeIf { it.isNotEmpty() }?.let { lyricsText ->
            writeId3v24Frame(framesStream, "USLT", encodeUsltFramePayloadUtf8(lyricsText))
        }
        payload.replayGainTrackDb?.takeIf { it.isFinite() }?.let { gainDb ->
            writeId3v24Frame(
                framesStream,
                "TXXX",
                encodeTxxxFramePayloadUtf8("REPLAYGAIN_TRACK_GAIN", ReplayGainScanner.formatGainTag(gainDb))
            )
        }
        payload.replayGainAlbumDb?.takeIf { it.isFinite() }?.let { gainDb ->
            writeId3v24Frame(
                framesStream,
                "TXXX",
                encodeTxxxFramePayloadUtf8("REPLAYGAIN_ALBUM_GAIN", ReplayGainScanner.formatGainTag(gainDb))
            )
        }
        payload.artworkBytes?.takeIf { it.isNotEmpty() }?.let { artBytes ->
            val mime = payload.artworkMimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg"
            writeId3v24Frame(framesStream, "APIC", encodeApicFramePayload(artBytes, mime))
        }

        framesStream.write(ByteArray(ID3_PADDING_BYTES))
        val tagBody = framesStream.toByteArray()

        val out = ByteArrayOutputStream(10 + tagBody.size)
        out.write('I'.code)
        out.write('D'.code)
        out.write('3'.code)
        out.write(0x04) // ID3v2.4
        out.write(0x00)
        out.write(0x00)
        out.write(encodeSyncSafe(tagBody.size))
        out.write(tagBody)
        return out.toByteArray()
    }

    fun rewriteFlacBytes(bytes: ByteArray, payload: FileTagPayload): ByteArray {
        require(isFlacHeader(bytes)) { "Not a valid FLAC stream." }

        val nonVorbisBlocks = mutableListOf<Pair<Int, ByteArray>>()
        var vendor = VORBIS_DEFAULT_VENDOR
        val comments = mutableListOf<String>()
        var audioStartOffset = 4
        var pos = 4

        while (pos + 4 <= bytes.size) {
            val header0 = bytes[pos].toInt() and 0xFF
            val isLast = (header0 and 0x80) != 0
            val blockType = header0 and 0x7F
            val len = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            val dataStart = pos + 4
            if (len < 0 || dataStart + len > bytes.size) {
                error("Corrupted FLAC metadata block header.")
            }
            val blockData = bytes.copyOfRange(dataStart, dataStart + len)
            when (blockType) {
                4 -> {
                    val (parsedVendor, parsedComments) = parseVorbisCommentBlock(blockData)
                    if (parsedVendor.isNotBlank()) vendor = parsedVendor
                    comments.addAll(parsedComments)
                }
                1 -> {
                    // Omit old PADDING blocks; we emit a fresh compact padding tail block.
                }
                6 -> {
                    if (payload.artworkBytes == null || payload.artworkBytes.isEmpty()) {
                        nonVorbisBlocks.add(blockType to blockData)
                    }
                }
                else -> nonVorbisBlocks.add(blockType to blockData)
            }
            pos = dataStart + len
            audioStartOffset = pos
            if (isLast) break
        }

        val updatedComments = applyVorbisCommentUpdates(comments, payload, includeArtwork = false)
        val vorbisPayload = encodeVorbisCommentBlock(vendor, updatedComments)

        val blocksToWrite = mutableListOf<Pair<Int, ByteArray>>()
        val streamInfoIdx = nonVorbisBlocks.indexOfFirst { it.first == 0 }
        if (streamInfoIdx >= 0) {
            blocksToWrite.add(nonVorbisBlocks[streamInfoIdx])
            blocksToWrite.add(4 to vorbisPayload)
            nonVorbisBlocks.forEachIndexed { index, pair ->
                if (index != streamInfoIdx) blocksToWrite.add(pair)
            }
        } else {
            blocksToWrite.add(4 to vorbisPayload)
            blocksToWrite.addAll(nonVorbisBlocks)
        }
        payload.artworkBytes?.takeIf { it.isNotEmpty() }?.let { artBytes ->
            val mime = payload.artworkMimeType?.takeIf { it.isNotBlank() } ?: "image/jpeg"
            blocksToWrite.add(6 to encodeFlacPictureBlock(artBytes, mime))
        }
        blocksToWrite.add(1 to ByteArray(ID3_PADDING_BYTES))

        val out = ByteArrayOutputStream(bytes.size + vorbisPayload.size + ID3_PADDING_BYTES)
        out.write('f'.code)
        out.write('L'.code)
        out.write('a'.code)
        out.write('C'.code)

        blocksToWrite.forEachIndexed { index, (blockType, data) ->
            val isLastBit = if (index == blocksToWrite.lastIndex) 0x80 else 0x00
            val len = data.size
            out.write((blockType and 0x7F) or isLastBit)
            out.write((len ushr 16) and 0xFF)
            out.write((len ushr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(data)
        }
        out.write(bytes, audioStartOffset, bytes.size - audioStartOffset)
        return out.toByteArray()
    }

    internal fun applyVorbisCommentUpdates(
        existing: List<String>,
        payload: FileTagPayload,
        @Suppress("UNUSED_PARAMETER") includeArtwork: Boolean = false
    ): List<String> {
        val keysToReplace = buildSet {
            if (payload.title != null) add("TITLE")
            if (payload.artist != null) add("ARTIST")
            if (payload.album != null) add("ALBUM")
            if (payload.genre != null) add("GENRE")
            if (payload.year != null) add("DATE")
            if (payload.lyrics != null) {
                add("LYRICS")
                add("UNSYNCEDLYRICS")
            }
            if (payload.replayGainTrackDb != null) add("REPLAYGAIN_TRACK_GAIN")
            if (payload.replayGainAlbumDb != null) add("REPLAYGAIN_ALBUM_GAIN")
        }

        val result = existing.filter { comment ->
            val key = comment.substringBefore('=').trim().uppercase()
            !keysToReplace.contains(key)
        }.toMutableList()

        payload.title?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("TITLE=$it") }
        payload.artist?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("ARTIST=$it") }
        payload.album?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("ALBUM=$it") }
        payload.genre?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("GENRE=$it") }
        payload.year?.takeIf { it > 0 }?.let { result.add("DATE=$it") }
        payload.lyrics?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add("LYRICS=$it") }
        payload.replayGainTrackDb?.takeIf { it.isFinite() }?.let {
            result.add("REPLAYGAIN_TRACK_GAIN=${ReplayGainScanner.formatGainTag(it)}")
        }
        payload.replayGainAlbumDb?.takeIf { it.isFinite() }?.let {
            result.add("REPLAYGAIN_ALBUM_GAIN=${ReplayGainScanner.formatGainTag(it)}")
        }
        return result
    }

    private fun parseVorbisCommentBlock(data: ByteArray): Pair<String, List<String>> =
        parseVorbisCommentSlice(data, 0)

    internal fun parseVorbisCommentSlice(data: ByteArray, offset: Int): Pair<String, List<String>> {
        if (offset < 0 || data.size - offset < 8) return VORBIS_DEFAULT_VENDOR to emptyList()
        var pos = offset
        val vendorLen = readLeInt(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > data.size) {
            return VORBIS_DEFAULT_VENDOR to emptyList()
        }
        val vendor = String(data, pos, vendorLen, Charsets.UTF_8)
        pos += vendorLen
        val count = readLeInt(data, pos)
        pos += 4
        val comments = mutableListOf<String>()
        for (i in 0 until count.coerceIn(0, 4096)) {
            if (pos + 4 > data.size) break
            val len = readLeInt(data, pos)
            pos += 4
            if (len < 0 || pos + len > data.size) break
            comments.add(String(data, pos, len, Charsets.UTF_8))
            pos += len
        }
        return vendor to comments
    }

    internal fun encodeVorbisCommentBlock(vendor: String, comments: List<String>): ByteArray {
        val vendorBytes = vendor.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        writeLeInt(out, vendorBytes.size)
        out.write(vendorBytes)
        writeLeInt(out, comments.size)
        comments.forEach { entry ->
            val entryBytes = entry.toByteArray(Charsets.UTF_8)
            writeLeInt(out, entryBytes.size)
            out.write(entryBytes)
        }
        return out.toByteArray()
    }

    internal fun encodeFlacPictureBlock(imageBytes: ByteArray, mimeType: String): ByteArray {
        val mimeBytes = mimeType.toByteArray(Charsets.ISO_8859_1)
        val out = ByteArrayOutputStream(32 + mimeBytes.size + imageBytes.size)
        writeBeInt(out, 3) // Picture type 3 = Cover (front)
        writeBeInt(out, mimeBytes.size)
        out.write(mimeBytes)
        writeBeInt(out, 0) // description length
        writeBeInt(out, 0) // width (0 = unspecified)
        writeBeInt(out, 0) // height (0 = unspecified)
        writeBeInt(out, 0) // color depth
        writeBeInt(out, 0) // indexed palette colors
        writeBeInt(out, imageBytes.size)
        out.write(imageBytes)
        return out.toByteArray()
    }

    private fun encodeApicFramePayload(imageBytes: ByteArray, mimeType: String): ByteArray {
        val mimeBytes = mimeType.toByteArray(Charsets.ISO_8859_1)
        val out = ByteArrayOutputStream(4 + mimeBytes.size + imageBytes.size)
        out.write(0x00) // ISO-8859-1 encoding for empty description
        out.write(mimeBytes)
        out.write(0x00) // mime terminator
        out.write(0x03) // picture type 3 = Cover (front)
        out.write(0x00) // empty description terminator
        out.write(imageBytes)
        return out.toByteArray()
    }

    private fun writeBeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeId3v24Frame(out: ByteArrayOutputStream, frameId: String, payload: ByteArray) {
        val idBytes = frameId.toByteArray(Charsets.ISO_8859_1)
        if (idBytes.size != 4) return
        out.write(idBytes)
        out.write(encodeSyncSafe(payload.size))
        out.write(0x00)
        out.write(0x00)
        out.write(payload)
    }

    private fun encodeTextFramePayloadUtf8(value: String): ByteArray {
        val textBytes = value.toByteArray(Charsets.UTF_8)
        return ByteArray(1 + textBytes.size).apply {
            this[0] = 0x03 // UTF-8
            System.arraycopy(textBytes, 0, this, 1, textBytes.size)
        }
    }

    private fun encodeUsltFramePayloadUtf8(lyrics: String): ByteArray {
        val textBytes = lyrics.toByteArray(Charsets.UTF_8)
        return ByteArray(5 + textBytes.size).apply {
            this[0] = 0x03 // UTF-8
            this[1] = 'e'.code.toByte()
            this[2] = 'n'.code.toByte()
            this[3] = 'g'.code.toByte()
            this[4] = 0x00 // empty descriptor terminator
            System.arraycopy(textBytes, 0, this, 5, textBytes.size)
        }
    }

    private fun encodeTxxxFramePayloadUtf8(description: String, value: String): ByteArray {
        val descBytes = description.toByteArray(Charsets.UTF_8)
        val valBytes = value.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream(2 + descBytes.size + valBytes.size)
        out.write(0x03) // UTF-8
        out.write(descBytes)
        out.write(0x00)
        out.write(valBytes)
        return out.toByteArray()
    }

    private fun extractTxxxDescription(frameData: ByteArray): String? {
        if (frameData.size < 2) return null
        val encoding = frameData[0].toInt() and 0xFF
        val nullPos = if (encoding == 1 || encoding == 2) {
            var idx = 1
            var found = -1
            while (idx + 1 < frameData.size) {
                if (frameData[idx] == 0.toByte() && frameData[idx + 1] == 0.toByte()) {
                    found = idx
                    break
                }
                idx += 2
            }
            found
        } else {
            (1 until frameData.size).firstOrNull { frameData[it] == 0.toByte() } ?: -1
        }
        if (nullPos <= 1) return null
        val charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return runCatching { String(frameData, 1, nullPos - 1, charset).trim() }.getOrNull()
    }

    private fun isId3Header(bytes: ByteArray): Boolean =
        bytes.size >= 10 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()

    private fun isFlacHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 'f'.code.toByte() &&
            bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'a'.code.toByte() &&
            bytes[3] == 'C'.code.toByte()

    private fun isValidFrameId(frameId: String): Boolean =
        frameId.length == 4 && frameId.all { it in 'A'..'Z' || it in '0'..'9' }

    private fun decodeSyncSafe(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun encodeSyncSafe(value: Int): ByteArray {
        val safe = value.coerceAtLeast(0)
        return byteArrayOf(
            ((safe ushr 21) and 0x7F).toByte(),
            ((safe ushr 14) and 0x7F).toByte(),
            ((safe ushr 7) and 0x7F).toByte(),
            (safe and 0x7F).toByte()
        )
    }

    private fun readBeInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun writeLeInt(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }
}
