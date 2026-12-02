package com.vybe.player

import com.vybe.player.core.util.Fmt
import org.junit.Assert.assertEquals
import org.junit.Test

/** Formatting is user-visible arithmetic; every branch is pinned. */
class FmtTest {

    @Test
    fun `duration handles zero negative and hour boundaries`() {
        assertEquals("00:00", Fmt.duration(0))
        assertEquals("00:00", Fmt.duration(-1_000))
        assertEquals("00:15", Fmt.duration(15_000))
        assertEquals("09:56", Fmt.duration(596_000))
        assertEquals("59:59", Fmt.duration(3_599_000))
        assertEquals("1:00:00", Fmt.duration(3_600_000))
        assertEquals("2:05:07", Fmt.duration(7_507_000))
    }

    @Test
    fun `bytes scales and never prints negative sizes`() {
        assertEquals("0 B", Fmt.bytes(0))
        assertEquals("0 B", Fmt.bytes(-42))
        assertEquals("512 B", Fmt.bytes(512))
        assertEquals("1.0 KB", Fmt.bytes(1024))
        assertEquals("1.5 MB", Fmt.bytes(1_572_864))
        assertEquals("2.0 GB", Fmt.bytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun `resolution and aspect report unknown instead of guessing`() {
        assertEquals("Unknown", Fmt.resolution(0, 0))
        assertEquals("1920 × 1080", Fmt.resolution(1920, 1080))
        assertEquals("—", Fmt.aspectRatio(0, 1080))
        assertEquals("16:9", Fmt.aspectRatio(1920, 1080))
        assertEquals("4:3", Fmt.aspectRatio(1440, 1080))
        assertEquals("9:16", Fmt.aspectRatio(1080, 1920))
    }

    @Test
    fun `bitrate and frame rate degrade gracefully`() {
        assertEquals("—", Fmt.bitrate(0))
        assertEquals("1280 kbps", Fmt.bitrate(1_280_000))
        assertEquals("Unknown", Fmt.frameRate(0f))
        assertEquals("23.98 fps", Fmt.frameRate(23.976f))
    }

    @Test
    fun `date epoch zero is not rendered as 1970`() {
        assertEquals("—", Fmt.date(0))
    }
}
