package com.premium.videoplayer.util

import android.content.Context
import android.content.SharedPreferences

/**
 * Playback preferences that survive restarts. The web app has zero persistence —
 * volume, speed and autoplay reset on every reload. Here they are cheap to keep.
 */
class PlayerPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("player_prefs", Context.MODE_PRIVATE)

    var volume: Float
        get() = prefs.getFloat(KEY_VOLUME, 1f).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat(KEY_VOLUME, value.coerceIn(0f, 1f)).apply()

    var playbackSpeed: Float
        get() = prefs.getFloat(KEY_SPEED, 1f).coerceIn(0.25f, 3f)
        set(value) = prefs.edit().putFloat(KEY_SPEED, value.coerceIn(0.25f, 3f)).apply()

    var autoplay: Boolean
        get() = prefs.getBoolean(KEY_AUTOPLAY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTOPLAY, value).apply()

    fun resumePosition(videoId: Int): Long = prefs.getLong("pos_$videoId", 0L)

    fun saveResumePosition(videoId: Int, positionMs: Long) {
        prefs.edit().putLong("pos_$videoId", positionMs.coerceAtLeast(0L)).apply()
    }

    fun clearResumePosition(videoId: Int) {
        prefs.edit().remove("pos_$videoId").apply()
    }

    private companion object {
        const val KEY_VOLUME = "volume"
        const val KEY_SPEED = "speed"
        const val KEY_AUTOPLAY = "autoplay"
    }
}
