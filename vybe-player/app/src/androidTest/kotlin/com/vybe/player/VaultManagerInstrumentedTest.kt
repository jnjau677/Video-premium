package com.vybe.player

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vybe.player.data.vault.VaultManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented because the real VaultManager depends on the AndroidKeyStore provider,
 * which does not exist on the JVM. This test verifies the security properties we claim:
 *  - a set PIN verifies,
 *  - a wrong PIN fails,
 *  - the PIN never appears in stored preferences,
 *  - lockout engages after repeated failures,
 *  - clearing the vault invalidates the Keystore key.
 */
@RunWith(AndroidJUnit4::class)
class VaultManagerInstrumentedTest {

    private lateinit var vault: VaultManager

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        vault = VaultManager(context)
        vault.clear()
    }

    @After
    fun tearDown() = vault.clear()

    @Test
    fun setThenVerifySucceeds() = runBlocking {
        val result = vault.setPin("4821")
        assertTrue(result is VaultManager.Result.Ok)
        assertTrue(vault.verify("4821") is VaultManager.Result.Ok)
    }

    @Test
    fun wrongPinFails() = runBlocking {
        vault.setPin("4821")
        val result = vault.verify("1111")
        assertTrue(result is VaultManager.Result.Error)
    }

    @Test
    fun pinIsNotPersistedInPlaintext() = runBlocking {
        vault.setPin("4821")
        val prefs = InstrumentationRegistry.getInstrumentation()
            .targetContext.getSharedPreferences("vybe_vault", android.content.Context.MODE_PRIVATE)
        val dump = prefs.all.entries.joinToString { "${it.key}=${it.value}" }
        assertFalse("Stored preferences leaked the PIN", dump.contains("4821"))
        assertTrue("Expected a stored MAC", prefs.contains("pin_mac"))
    }

    @Test
    fun repeatedFailuresTriggerLockout() = runBlocking {
        vault.setPin("4821")
        repeat(3) { vault.verify("0000") }
        val result = vault.verify("4821")
        assertTrue("Fourth attempt should be locked out", result is VaultManager.Result.LockedOut)
        assertTrue(vault.isLockedOut() > 0)
    }

    @Test
    fun clearInvalidatesVaultAndKey() = runBlocking {
        vault.setPin("4821")
        assertTrue(vault.clear() is VaultManager.Result.Ok)
        assertFalse(vault.state().configured)
        // A stale MAC cannot be replayed against a new key.
        assertTrue(vault.verify("4821") is VaultManager.Result.Error)
    }

    @Test
    fun encryptionRoundTripUsesKeystore() {
        val plain = "vault-metadata".toByteArray()
        val cipher = vault.encrypt(plain)
        assertFalse("Ciphertext must differ from plaintext", cipher.contentEquals(plain))
        assertTrue(vault.decrypt(cipher).contentEquals(plain))
    }
}
