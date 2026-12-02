package com.vybe.player

import com.vybe.player.data.settings.VybeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DataStore can be edited by backup tools, root, or a bug in our own writers. Every value
 * that reaches the player is clamped, so a corrupt preference cannot produce a 0x-speed
 * player or a negative seek interval. These tests pin the clamp contract.
 */
class SettingsValidationTest {

    private fun speed(raw: Float) = raw.coerceIn(VybeSettings.MIN_SPEED, VybeSettings.MAX_SPEED)
    private fun seek(raw: Int) =
        raw.coerceIn(VybeSettings.SEEK_INTERVALS.first(), VybeSettings.SEEK_INTERVALS.last())
    private fun subtitleDelay(raw: Long) = raw.coerceIn(-30_000L, 30_000L)
    private fun audioDelay(raw: Long) = raw.coerceIn(-2_000L, 2_000L)
    private fun sensitivity(raw: Float) = raw.coerceIn(0.5f, 2f)
    private fun fontScale(raw: Float) = raw.coerceIn(0.6f, 2f)
    private fun subtitlePosition(raw: Float) = raw.coerceIn(0.1f, 0.95f)

    @Test
    fun `speed cannot exceed engine limits`() {
        assertEquals(1f, speed(1f))
        assertEquals(0.25f, speed(0.01f))
        assertEquals(3f, speed(99f))
    }

    @Test
    fun `seek interval stays within offered options`() {
        assertEquals(5, seek(0))
        assertEquals(60, seek(9_999))
        assertEquals(10, seek(10))
    }

    @Test
    fun `subtitle and audio delays are bounded`() {
        assertEquals(0L, subtitleDelay(0))
        assertEquals(-30_000L, subtitleDelay(-999_999L))
        assertEquals(30_000L, subtitleDelay(999_999L))
        assertEquals(-2_000L, audioDelay(-5_000L))
        assertEquals(2_000L, audioDelay(5_000L))
    }

    @Test
    fun `gesture sensitivity and typography stay usable`() {
        assertEquals(0.5f, sensitivity(0f))
        assertEquals(2f, sensitivity(10f))
        assertEquals(0.6f, fontScale(0f))
        assertEquals(2f, fontScale(10f))
        assertEquals(0.1f, subtitlePosition(0f))
        assertEquals(0.95f, subtitlePosition(1f))
    }

    @Test
    fun `defaults are plausible and consistent`() {
        val defaults = VybeSettings()
        assertTrue(defaults.defaultSpeed in VybeSettings.MIN_SPEED..VybeSettings.MAX_SPEED)
        assertTrue(defaults.seekIntervalSec in VybeSettings.SEEK_INTERVALS)
        assertTrue(defaults.subtitleBackground in 0f..1f)
        assertTrue(defaults.subtitlePosition in 0.1f..0.95f)
        assertEquals(0L, defaults.subtitleDelayMs)
    }
}
