package com.premium.videoplayer.util

import java.util.Locale

/**
 * Single source of truth for time formatting — the web app has three duplicated
 * implementations, which is exactly how its playlist badge drifted from the player clock.
 */
object TimeFormat {
    fun clock(seconds: Long): String {
        if (seconds < 0) return "00:00"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun clock(seconds: Int): String = clock(seconds.toLong())

    /**
     * ExoPlayer reports positions in milliseconds; `duration` from the API is plain
     * seconds. Two different units in one domain is the classic source of a 1000x bug,
     * so both funnel through here.
     */
    fun clockMillis(millis: Long): String = clock((millis / 1000).coerceAtLeast(0))
}
