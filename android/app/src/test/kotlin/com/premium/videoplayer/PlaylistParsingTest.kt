package com.premium.videoplayer

import com.premium.videoplayer.data.model.MediaSource
import com.premium.videoplayer.data.model.Video
import com.premium.videoplayer.util.TimeFormat
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the contract with the existing Express backend: the Android client must read
 * the exact JSON shape that `GET /api/videos` returns (the same payload the web client
 * consumes). Kept in a plain JVM test so it runs without an emulator.
 */
class PlaylistParsingTest {

    private val apiPayload = """
        [
          {
            "id": 1,
            "title": "Coastal Sunrise Timelapse",
            "description": "…",
            "mediaType": "video",
            "sources": [{ "src": "https://example.test/a.mp4", "type": "video/mp4" }],
            "poster": "https://example.test/p.jpg",
            "thumbnail": "https://example.test/t.jpg",
            "duration": 15,
            "views": "145K",
            "likes": "8.2K",
            "dislikes": "42",
            "channel": "Nature Videos",
            "uploadedAgo": "3 days ago",
            "downloadUrl": "https://example.test/a.mp4"
          },
          {
            "id": 3,
            "title": "Ocean Waves",
            "description": "…",
            "mediaType": "audio",
            "sources": [{ "src": "https://example.test/a.mp3", "type": "audio/mpeg" }],
            "poster": "https://example.test/p2.jpg",
            "thumbnail": "https://example.test/t2.jpg",
            "duration": 360,
            "views": "892K",
            "likes": "45.2K",
            "dislikes": "156",
            "channel": "Ambient Sounds",
            "uploadedAgo": "2 months ago",
            "subtitles": [
              { "src": "https://example.test/en.vtt", "label": "English", "srclang": "en" }
            ]
          }
        ]
    """.trimIndent()

    /** Mirrors the parsing in VideoRepository, without the OkHttp dependency. */
    private fun parse(json: String): List<Video> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Video(
                id = o.optInt("id"),
                title = o.optString("title"),
                description = o.optString("description"),
                mediaType = o.optString("mediaType", "video"),
                sources = o.optJSONArray("sources").let { arr ->
                    if (arr == null) emptyList() else (0 until arr.length()).map { j ->
                        val s = arr.getJSONObject(j)
                        MediaSource(
                            src = s.optString("src"),
                            type = s.optString("type"),
                            quality = s.optString("quality").takeIf { q -> q.isNotBlank() },
                        )
                    }
                },
                poster = o.optString("poster"),
                thumbnail = o.optString("thumbnail", o.optString("poster")),
                duration = o.optInt("duration"),
                views = o.optString("views"),
                likes = o.optString("likes"),
                dislikes = o.optString("dislikes"),
                channel = o.optString("channel"),
                uploadedAgo = o.optString("uploadedAgo"),
                downloadUrl = o.optString("downloadUrl").takeIf { it.isNotBlank() },
            )
        }
    }

    @Test
    fun `parses both video and audio items`() {
        val videos = parse(apiPayload)
        assertEquals(2, videos.size)
        assertEquals("Coastal Sunrise Timelapse", videos[0].title)
        assertTrue(!videos[0].isAudio)
        assertTrue(videos[1].isAudio)
        assertEquals(360, videos[1].duration)
    }

    @Test
    fun `playable url falls back to the first source`() {
        val videos = parse(apiPayload)
        assertEquals("https://example.test/a.mp4", videos[0].playableUrl)
    }

    @Test
    fun `highest quality source wins when qualities are present`() {
        val video = Video(
            id = 1, title = "t", description = "d",
            sources = listOf(
                MediaSource("low.mp4", "video/mp4", "480p"),
                MediaSource("high.mp4", "video/mp4", "1080p"),
            ),
        )
        assertEquals("high.mp4", video.playableUrl)
        assertEquals(listOf("480p", "1080p"), video.qualities)
        assertEquals("low.mp4", video.sourceFor("480p")?.src)
        // Unknown quality must not blank the player.
        assertEquals("low.mp4", video.sourceFor("4k")?.src)
    }

    @Test
    fun `items without a quality are still playable`() {
        val videos = parse(apiPayload)
        assertNotNull(videos[0].playableUrl)
        assertNull(videos[0].sources.firstOrNull()?.quality)
    }

    @Test
    fun `time formatting never emits NaN or negatives`() {
        assertEquals("00:00", TimeFormat.clock(-5L))
        assertEquals("00:15", TimeFormat.clock(15))
        assertEquals("09:56", TimeFormat.clock(596))
        assertEquals("1:02:03", TimeFormat.clock(3723L))
        assertEquals("00:00", TimeFormat.clockMillis(-1000L))
        assertEquals("10:00", TimeFormat.clockMillis(600_000L))
    }
}
