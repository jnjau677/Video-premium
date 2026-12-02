package com.premium.videoplayer.data.model

/**
 * Mirrors the web client's `MediaSource` / `Video` types so the same
 * `GET /api/videos` payload works without a second API shape.
 */
data class MediaSource(
    val src: String,
    val type: String,
    val quality: String? = null,
)

data class SubtitleTrack(
    val src: String,
    val label: String,
    val srclang: String,
)

data class Video(
    val id: Int,
    val title: String,
    val description: String,
    val mediaType: String = "video",
    val sources: List<MediaSource> = emptyList(),
    val poster: String = "",
    val thumbnail: String = "",
    val duration: Int = 0,
    val views: String = "",
    val likes: String = "",
    val dislikes: String = "",
    val channel: String = "",
    val uploadedAgo: String = "",
    val subtitles: List<SubtitleTrack>? = null,
    val downloadUrl: String? = null,
) {
    val isAudio: Boolean get() = mediaType.equals("audio", ignoreCase = true)

    /** The seed `duration` is in seconds; ExoPlayer reports millis. Keep them apart. */
    val durationSeconds: Long get() = duration.toLong()

    /** Best-effort playable URL: highest quality source wins, else the first one. */
    val playableUrl: String?
        get() = (sources.firstOrNull { it.quality == "1080p" } ?: sources.firstOrNull())?.src

    /** Distinct quality labels for a real quality selector (the web app hardcodes "1080p"). */
    val qualities: List<String>
        get() = sources.mapNotNull { it.quality }.distinct()

    fun sourceFor(quality: String?): MediaSource? =
        if (quality == null) sources.firstOrNull()
        else sources.firstOrNull { it.quality == quality } ?: sources.firstOrNull()
}
