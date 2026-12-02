package com.vybe.player.data.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads real metadata from the file itself. Every field is reported as found or left
 * unknown ("—" in the UI) — never guessed from the file name.
 *
 * Used lazily: the info panel and the scan backfill call this, not every list row.
 */
@Singleton
class MetadataProbe @Inject constructor(private val context: Context) {

    data class Info(
        val durationMs: Long? = null,
        val width: Int? = null,
        val height: Int? = null,
        val videoCodec: String? = null,
        val audioCodec: String? = null,
        val bitrate: Long? = null,
        val frameRate: Float? = null,
        val audioSampleRate: Int? = null,
        val audioChannels: Int? = null,
        val hasEmbeddedSubtitles: Boolean = false,
        val subtitleTrackCount: Int = 0,
        val mimeType: String? = null,
        val isHdr: Boolean? = null,
        val isDolbyVision: Boolean? = null,
    ) {
        val isEmpty: Boolean
            get() = durationMs == null && width == null && videoCodec == null && audioCodec == null
    }

    suspend fun probe(uri: Uri): Info = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var info = Info()
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)
                info = info.copy(
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull(),
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull(),
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull(),
                    mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                    bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toLongOrNull(),
                    frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                        ?.toFloatOrNull(),
                    audioSampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                        ?.toIntOrNull(),
                    hasEmbeddedSubtitles = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO
                    ) != null && hasSubtitleTrack(pfd.fileDescriptor),
                    isHdr = readHdrFlag(retriever),
                )
            }
        } catch (e: Exception) {
            // Malformed/unreadable media is a normal outcome, not a crash.
            Log.w(TAG, "Metadata probe failed for $uri", e)
            return@withContext Info()
        } finally {
            runCatching { retriever.release() }
        }
        info
    }

    private fun readHdrFlag(retriever: MediaMetadataRetriever): Boolean? = runCatching {
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_STANDARD)
            ?.let { stand -> stand == "6" /* BT.2020 */ || stand == "7" }
    }.getOrNull()

    /** Walks tracks with MediaExtractor — the only reliable way to see embedded subs + codecs. */
    private fun extractTracks(fd: java.io.FileDescriptor): Pair<String?, String?> {
        var videoCodec: String? = null
        var audioCodec: String? = null
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(fd)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                when {
                    mime.startsWith("video/") && videoCodec == null -> videoCodec = prettyCodec(mime)
                    mime.startsWith("audio/") && audioCodec == null -> audioCodec = prettyCodec(mime)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Track extraction failed", e)
        } finally {
            runCatching { extractor.release() }
        }
        return videoCodec to audioCodec
    }

    private fun hasSubtitleTrack(fd: java.io.FileDescriptor): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(fd)
            (0 until extractor.trackCount).any { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)
                    ?.let { it.startsWith("text/") || it.startsWith("application/x-subrip") || it == MimeTypes.APPLICATION_SUBRIP }
                    ?: false
            }
        } catch (e: Exception) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun probeDetailed(uri: Uri): Info = withContext(Dispatchers.IO) {
        val base = probe(uri)
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val (vCodec, aCodec) = extractTracks(pfd.fileDescriptor)
                base.copy(videoCodec = vCodec, audioCodec = aCodec)
            } ?: base
        }.getOrDefault(base)
    }

    /** Turns `video/avc` into `H.264 (AVC)` so the panel is readable, without inventing data. */
    private fun prettyCodec(mime: String): String = when (mime.lowercase()) {
        "video/avc" -> "H.264 (AVC)"
        "video/hevc" -> "H.265 (HEVC)"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/av01" -> "AV1"
        "video/mp4v-es" -> "MPEG-4 Visual"
        "video/3gpp" -> "H.263"
        "video/dolby-vision" -> "Dolby Vision"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/flac" -> "FLAC"
        "audio/ac3" -> "AC-3"
        "audio/eac3" -> "E-AC-3"
        "audio/raw" -> "PCM"
        else -> mime
    }

    private companion object {
        const val TAG = "MetadataProbe"
    }
}
