package com.premium.videoplayer.data

import com.premium.videoplayer.BuildConfig
import com.premium.videoplayer.data.model.MediaSource
import com.premium.videoplayer.data.model.SubtitleTrack
import com.premium.videoplayer.data.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Reads the playlist from the existing Express backend (`GET /api/videos`).
 *
 * Deliberately hand-parsed with org.json rather than pulling in
 * kotlinx-serialization/Moshi: the payload is a fixed, flat array and keeping the
 * dependency surface small is worth more than generated parsers here.
 *
 * On any network/parse failure we fall back to [SampleVideos], so the app is
 * demoable with no backend — the same trade the web app makes with MemStorage.
 */
class VideoRepository(
    private val baseUrl: String = BuildConfig.API_BASE_URL,
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun loadVideos(): Result<List<Video>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/videos")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                val array = JSONArray(body)
                buildList {
                    for (i in 0 until array.length()) {
                        add(array.getJSONObject(i).toVideo())
                    }
                }.ifEmpty { error("Empty playlist") }
            }
        }
    }

    private fun JSONObject.toVideo(): Video {
        return Video(
            id = optInt("id"),
            title = optString("title"),
            description = optString("description"),
            mediaType = optString("mediaType", "video"),
            sources = optJSONArray("sources").toMediaSources(),
            poster = optString("poster"),
            thumbnail = optString("thumbnail", optString("poster")),
            duration = optInt("duration"),
            views = optString("views"),
            likes = optString("likes"),
            dislikes = optString("dislikes"),
            channel = optString("channel"),
            uploadedAgo = optString("uploadedAgo"),
            subtitles = optJSONArray("subtitles")?.let { tracks ->
                buildList {
                    for (i in 0 until tracks.length()) {
                        val t = tracks.getJSONObject(i)
                        add(
                            SubtitleTrack(
                                src = t.optString("src"),
                                label = t.optString("label"),
                                srclang = t.optString("srclang", "en"),
                            )
                        )
                    }
                }
            },
            downloadUrl = optString("downloadUrl").takeIf { it.isNotBlank() },
        )
    }

    private fun JSONArray?.toMediaSources(): List<MediaSource> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = getJSONObject(i)
                add(
                    MediaSource(
                        src = s.optString("src"),
                        type = s.optString("type"),
                        quality = s.optString("quality").takeIf { it.isNotBlank() },
                    )
                )
            }
        }
    }

    private companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
