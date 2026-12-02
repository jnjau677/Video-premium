package com.premium.videoplayer.data

import com.premium.videoplayer.data.model.MediaSource
import com.premium.videoplayer.data.model.SubtitleTrack
import com.premium.videoplayer.data.model.Video

/**
 * Offline fallback playlist. Same public-domain sources the web app uses, so the
 * two clients feel identical when the backend is unreachable.
 */
object SampleVideos {

    private const val GOOGLE = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample"
    private const val SOUNDHELIX = "https://www.soundhelix.com/examples/mp3"

    val all: List<Video> = listOf(
        Video(
            id = 1,
            title = "Coastal Sunrise Timelapse",
            description = "Experience the breathtaking view of a coastal sunrise captured in this " +
                "stunning timelapse. Watch the colors of dawn transform cool blues into warm golds.",
            sources = listOf(MediaSource("$GOOGLE/ForBiggerBlazes.mp4", "video/mp4", "1080p")),
            poster = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1920&q=80",
            thumbnail = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=320&q=80",
            duration = 15,
            views = "145K",
            likes = "8.2K",
            dislikes = "42",
            channel = "Nature Videos",
            uploadedAgo = "3 days ago",
            downloadUrl = "$GOOGLE/ForBiggerBlazes.mp4",
        ),
        Video(
            id = 2,
            title = "Mountain Aurora Timelapse",
            description = "The aurora borealis dances across the night sky above majestic mountain peaks.",
            sources = listOf(MediaSource("$GOOGLE/BigBuckBunny.mp4", "video/mp4", "1080p")),
            poster = "https://images.unsplash.com/photo-1682686581221-c12733ca0c9b?w=1920&q=80",
            thumbnail = "https://images.unsplash.com/photo-1682686581221-c12733ca0c9b?w=320&q=80",
            duration = 596,
            views = "245K",
            likes = "12.5K",
            dislikes = "85",
            channel = "Nature Channel",
            uploadedAgo = "1 week ago",
            subtitles = listOf(
                SubtitleTrack(
                    src = "https://raw.githubusercontent.com/mozilla/vtt.js/master/tests/subtitles/subtitles.vtt",
                    label = "English",
                    srclang = "en",
                )
            ),
            downloadUrl = "$GOOGLE/BigBuckBunny.mp4",
        ),
        Video(
            id = 3,
            title = "Ocean Waves — Relaxing Sounds",
            description = "Relaxing ocean wave sounds for meditation, sleep or focus.",
            mediaType = "audio",
            sources = listOf(MediaSource("$SOUNDHELIX/SoundHelix-Song-1.mp3", "audio/mpeg", "320kbps")),
            poster = "https://images.unsplash.com/photo-1505142468610-359e7d316be0?w=1920&q=80",
            thumbnail = "https://images.unsplash.com/photo-1505142468610-359e7d316be0?w=320&q=80",
            duration = 360,
            views = "892K",
            likes = "45.2K",
            dislikes = "156",
            channel = "Ambient Sounds",
            uploadedAgo = "2 months ago",
            downloadUrl = "$SOUNDHELIX/SoundHelix-Song-1.mp3",
        ),
        Video(
            id = 4,
            title = "Desert Night Sky Timelapse",
            description = "The Milky Way rises over ancient rock formations in this desert timelapse.",
            sources = listOf(MediaSource("$GOOGLE/ElephantsDream.mp4", "video/mp4", "1080p")),
            poster = "https://images.unsplash.com/photo-1605196560545-41004030e2f5?w=1920&q=80",
            thumbnail = "https://images.unsplash.com/photo-1605196560545-41004030e2f5?w=320&q=80",
            duration = 654,
            views = "1.2M",
            likes = "78.4K",
            dislikes = "312",
            channel = "Stellar Views",
            uploadedAgo = "3 months ago",
            downloadUrl = "$GOOGLE/ElephantsDream.mp4",
        ),
        Video(
            id = 5,
            title = "Lo-Fi Hip Hop Beat",
            description = "Chill lo-fi beats for studying, working or relaxing.",
            mediaType = "audio",
            sources = listOf(MediaSource("$SOUNDHELIX/SoundHelix-Song-2.mp3", "audio/mpeg", "320kbps")),
            poster = "https://images.unsplash.com/photo-1511379938547-c1f69419868d?w=1920&q=80",
            thumbnail = "https://images.unsplash.com/photo-1511379938547-c1f69419868d?w=320&q=80",
            duration = 360,
            views = "3.5M",
            likes = "215K",
            dislikes = "1.2K",
            channel = "Lo-Fi Beats",
            uploadedAgo = "6 months ago",
            downloadUrl = "$SOUNDHELIX/SoundHelix-Song-2.mp3",
        ),
        Video(
            id = 6,
            title = "Urban Sunset Hyperlapse",
            description = "A fast-paced journey through a cityscape as day turns to night.",
            sources = listOf(MediaSource("$GOOGLE/ForBiggerEscapes.mp4", "video/mp4", "1080p")),
            poster = "https://images.unsplash.com/photo-1520034475321-cbe63696469a?w=1920&q=80",
            thumbnail = "https://images.unsplash.com/photo-1520034475321-cbe63696469a?w=320&q=80",
            duration = 15,
            views = "523K",
            likes = "42.7K",
            dislikes = "198",
            channel = "City Visuals",
            uploadedAgo = "2 weeks ago",
            downloadUrl = "$GOOGLE/ForBiggerEscapes.mp4",
        ),
    )
}
