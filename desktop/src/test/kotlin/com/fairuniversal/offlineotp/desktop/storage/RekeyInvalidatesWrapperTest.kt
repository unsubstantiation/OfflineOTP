package com.fairuniversal.offlineotp.desktop.storage

import com.fairuniversal.offlineotp.Utilities.HardwareUnlockEnvelope
import com.fairuniversal.offlineotp.Utilities.PasswordVault
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A re-key must not leave a hardware-unlock record behind that wraps the previous key. Android
 * deletes its equivalent inside the preferences transaction; on the desktop the record is a file
 * beside `vault.properties`, so the settings adapter deletes it when credentials are published.
 */
class RekeyInvalidatesWrapperTest {
    private val random = SecureRandom()

    private fun envelope(vaultKey: ByteArray = ByteArray(16) { it.toByte() }): ByteArray {
        val salt = ByteArray(HardwareUnlockEnvelope.SALT_BYTES).also { random.nextBytes(it) }
        val prf = ByteArray(HardwareUnlockEnvelope.PRF_BYTES).also { random.nextBytes(it) }
        return HardwareUnlockEnvelope.seal("credential-1234".toByteArray(), salt, prf, vaultKey, random)
    }

    @Test
    fun changingThePasswordRemovesTheEnvelopeThatWrappedTheOldKey() {
        val dir = Files.createTempDirectory("offlineotp-rekey-").toFile()
        try {
            val vault = DesktopStorage.open(dir)
            assertEquals(VaultWriteResult.Saved, vault.create("first password"))
            val store = DesktopHardwareUnlockStore(dir)
            assertTrue(store.writeEnvelope(envelope()))
            assertNotNull(store.readEnvelope())

            assertTrue(vault.changePassword("first password", "second password") is PasswordVault.ReKey.Changed)

            assertFalse("the old envelope must not survive the rekey",
                File(dir, DesktopStorage.HARDWARE_UNLOCK_FILE).exists())
            assertEquals(null, store.readEnvelope())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun aRefusedRekeyKeepsTheEnvelopeUsable() {
        val dir = Files.createTempDirectory("offlineotp-rekey-fail-").toFile()
        try {
            val vault = DesktopStorage.open(dir)
            assertEquals(VaultWriteResult.Saved, vault.create("first password"))
            val store = DesktopHardwareUnlockStore(dir)
            assertTrue(store.writeEnvelope(envelope()))

            assertTrue(vault.changePassword("not the password", "second password") is PasswordVault.ReKey.Failed)

            assertNotNull("a refused rekey changed no key, so the wrapper still matches", store.readEnvelope())
        } finally { dir.deleteRecursively() }
    }
}
