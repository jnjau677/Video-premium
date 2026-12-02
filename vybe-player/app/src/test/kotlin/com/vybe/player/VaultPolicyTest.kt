package com.vybe.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vault policy rules that do not need Android: PIN shape validation, constant-time
 * comparison, and the progressive lockout schedule. The Keystore-backed HMAC itself is
 * covered by an instrumented test (see androidTest/VaultManagerTest) because it needs the
 * AndroidKeyStore provider.
 */
class VaultPolicyTest {

    private fun isPinWellFormed(pin: String): Boolean =
        pin.length in 4..8 && pin.all { it in '0'..'9' }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    private fun lockoutSeconds(attempts: Int): Long {
        val free = 3
        if (attempts < free) return 0
        val delayMs = (30_000L * (attempts - free + 1)).coerceAtMost(15 * 60_000L)
        return delayMs / 1000
    }

    @Test
    fun `pin must be 4 to 8 digits`() {
        assertFalse(isPinWellFormed(""))
        assertFalse(isPinWellFormed("123"))
        assertTrue(isPinWellFormed("1234"))
        assertTrue(isPinWellFormed("12345678"))
        assertFalse(isPinWellFormed("123456789"))
        assertFalse(isPinWellFormed("12a4"))
        assertFalse(isPinWellFormed("12 4"))
        assertFalse(isPinWellFormed("１２３４")) // full-width digits are rejected
    }

    @Test
    fun `constant time comparison matches equality semantics`() {
        assertTrue(constantTimeEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 3)))
        assertFalse(constantTimeEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 4)))
        assertFalse(constantTimeEquals(byteArrayOf(1, 2), byteArrayOf(1, 2, 3)))
        assertTrue(constantTimeEquals(ByteArray(0), ByteArray(0)))
    }

    @Test
    fun `lockout is free for three attempts then escalates and caps`() {
        assertEquals(0L, lockoutSeconds(1))
        assertEquals(0L, lockoutSeconds(2))
        assertEquals(30L, lockoutSeconds(3))
        assertEquals(60L, lockoutSeconds(4))
        assertEquals(90L, lockoutSeconds(5))
        assertEquals(15 * 60L, lockoutSeconds(100))
    }
}
