package com.vybe.player.core.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Single formatting entry point — used by lists, the player, and the info panel. */
object Fmt {

    fun duration(millis: Long): String {
        if (millis <= 0) return "00:00"
        val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(millis)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun bytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return if (unit == 0) "${bytes} B"
        else String.format(Locale.US, "%.1f %s", value, units[unit])
    }

    fun date(epochMillis: Long, pattern: Int = DateFormat.MEDIUM): String {
        if (epochMillis <= 0) return "—"
        return DateFormat.getDateInstance(pattern).format(Date(epochMillis))
    }

    fun bitrate(bitsPerSecond: Long): String =
        if (bitsPerSecond <= 0) "—" else "${bitsPerSecond / 1000} kbps"

    /** "1920 × 1080" or "Unknown" — never guess. */
    fun resolution(width: Int, height: Int): String =
        if (width > 0 && height > 0) "$width × $height" else "Unknown"

    fun aspectRatio(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "—"
        val g = gcd(width, height).coerceAtLeast(1)
        return "${width / g}:${height / g}"
    }

    fun frameRate(fps: Float): String =
        if (fps > 0f) String.format(Locale.US, "%.2f fps", fps) else "Unknown"

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}

/** Disk/IO helpers that never touch the main thread. */
object Io {
    suspend fun <T> onIo(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }
}
