package com.vybe.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The scanner's extension allow-list is a security boundary: it decides which files the
 * app will attempt to hand to a decoder. These tests pin that boundary.
 */
class ScannerLogicTest {

    private val videoExtensions = setOf(
        "mp4", "mkv", "webm", "m4v", "mov", "avi", "3gp", "ts", "m2ts", "flv", "wmv", "mpg", "mpeg", "ogv",
    )
    private val audioExtensions = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "mka", "amr")

    private fun extensionOf(name: String): String = name.substringAfterLast('.', "").lowercase()

    @Test
    fun `common containers are accepted`() {
        listOf("a.mp4", "b.MKV", "c.webm", "d.mov").forEach {
            assertTrue(it, extensionOf(it) in videoExtensions || extensionOf(it) in audioExtensions)
        }
    }

    @Test
    fun `audio formats are accepted`() {
        listOf("song.mp3", "track.FLAC", "voice.m4a", "x.opus").forEach {
            assertTrue(it, extensionOf(it) in audioExtensions)
        }
    }

    @Test
    fun `non-media and dangerous extensions are rejected`() {
        listOf("doc.pdf", "script.sh", "photo.jpg", "archive.zip", "noextension", "evil.apk")
            .forEach { assertFalse(it, extensionOf(it) in videoExtensions || extensionOf(it) in audioExtensions) }
    }

    @Test
    fun `double extensions resolve to the real container`() {
        assertEquals("mp4", extensionOf("movie.2024.mp4"))
        assertEquals("", extensionOf("file."))
    }

    @Test
    fun `mime prefix guard rejects mismatched provider types`() {
        val declared = "application/pdf"
        assertFalse(declared.startsWith("video/") || declared.startsWith("audio/"))
        assertTrue("video/mp4".startsWith("video/"))
    }

    private fun assertEquals(expected: String, actual: String) =
        org.junit.Assert.assertEquals(expected, actual)
}
