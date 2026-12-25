/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * The platform quick-unlock skeleton over a fake presence/custody platform: a real
 * DesktopPlatformUnlockStore and the shared sealed envelope, with the OS prompts replaced
 * by switches. What this pins is the part both native providers share — presence before
 * custody, verify-before-persist, kind-tag refusal, and cancellation — never the hardware.
 */
package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.DesktopPlatformUnlockStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec

class PlatformUnlockProviderTest {

    /** An in-memory platform: presence is a switch, custody is a map keyed by binding. */
    private class FakeProvider(store: DesktopPlatformUnlockStore, kind: PlatformUnlockKind) :
        BasePlatformUnlockProvider(kind, store) {

        var present = true
        var wrapFails = false
        var discarded = 0
        val custody = mutableMapOf<String, ByteArray>()

        override fun isAvailable(): Boolean = present

        override fun confirmPresence(token: HardwareKeyManager.CancelToken): Boolean =
            present && !token.isCanceled()

        override fun wrapSecret(binding: ByteArray, secret: ByteArray,
                                token: HardwareKeyManager.CancelToken): ByteArray? {
            if (wrapFails) return null
            custody[key(binding)] = secret.copyOf()
            return ByteArray(0)
        }

        override fun unwrapSecret(record: DesktopPlatformUnlockStore.Record,
                                  token: HardwareKeyManager.CancelToken): ByteArray? {
            if (!confirmPresence(token)) return null
            return custody[key(record.binding)]?.copyOf()
        }

        override fun discardCustody(record: DesktopPlatformUnlockStore.Record) {
            discarded++
            custody.remove(key(record.binding))
        }

        private fun key(binding: ByteArray): String =
            binding.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    private fun vaultKey(vararg seed: Int): SecretKeySpec =
        SecretKeySpec(ByteArray(32) { (seed[it % seed.size] + it).toByte() }, "AES")

    private fun token() = HardwareKeyManager.CancelToken()

    @Test
    fun enrollThenUnlockReturnsTheSealedKey() {
        val dir = Files.createTempDirectory("offlineotp-platform-").toFile()
        val store = DesktopPlatformUnlockStore(dir)
        val provider = FakeProvider(store, PlatformUnlockKind.FINGERPRINT)
        val key = vaultKey(3)

        assertEquals(HardwareKeyManager.Result.Ok(Unit), provider.enroll(key, token()))
        val record = checkNotNull(store.read())
        assertEquals(PlatformUnlockKind.FINGERPRINT.tag, record.kindTag)
        assertEquals(DesktopPlatformUnlockStore.BINDING_BYTES, record.binding.size)

        val unlocked = provider.unlock(token())
        assertTrue(unlocked is HardwareKeyManager.Result.Ok)
        assertArrayEquals(key.encoded, (unlocked as HardwareKeyManager.Result.Ok).value.encoded)
        assertTrue(File(dir, DesktopPlatformUnlockStore.RECORD_FILE).isFile)
    }

    @Test
    fun absentPresenceEnrollsNothingAndUnlocksNothing() {
        val store = DesktopPlatformUnlockStore(Files.createTempDirectory("offlineotp-platform-").toFile())
        val provider = FakeProvider(store, PlatformUnlockKind.WINDOWS_HELLO)
        val key = vaultKey(5)

        provider.present = false
        assertEquals(HardwareKeyManager.Result.Failed, provider.enroll(key, token()))
        assertNull(store.read())

        provider.present = true
        assertEquals(HardwareKeyManager.Result.Ok(Unit), provider.enroll(key, token()))
        provider.present = false
        assertEquals(HardwareKeyManager.Result.Failed, provider.unlock(token()))
    }

    @Test
    fun aRecordOfAnotherKindIsRefusedAndLeftAlone() {
        val store = DesktopPlatformUnlockStore(Files.createTempDirectory("offlineotp-platform-").toFile())
        val hello = FakeProvider(store, PlatformUnlockKind.WINDOWS_HELLO)
        assertEquals(HardwareKeyManager.Result.Ok(Unit), hello.enroll(vaultKey(7), token()))

        val fingerprint = FakeProvider(store, PlatformUnlockKind.FINGERPRINT)
        assertEquals(HardwareKeyManager.Result.Failed, fingerprint.unlock(token()))
        fingerprint.discard(checkNotNull(store.read()))
        assertEquals(0, fingerprint.discarded)
        assertTrue(hello.custody.isNotEmpty())
    }

    @Test
    fun wrapFailureAndCancellationWriteNoRecord() {
        val store = DesktopPlatformUnlockStore(Files.createTempDirectory("offlineotp-platform-").toFile())
        val provider = FakeProvider(store, PlatformUnlockKind.FINGERPRINT)

        provider.wrapFails = true
        assertEquals(HardwareKeyManager.Result.Failed, provider.enroll(vaultKey(9), token()))
        assertNull(store.read())

        provider.wrapFails = false
        val canceled = token().apply { cancel() }
        assertEquals(HardwareKeyManager.Result.Canceled, provider.enroll(vaultKey(9), canceled))
        assertNull(store.read())
        assertEquals(HardwareKeyManager.Result.Canceled, provider.unlock(canceled))
    }

    @Test
    fun reEnrollmentReplacesTheSealedKey() {
        val store = DesktopPlatformUnlockStore(Files.createTempDirectory("offlineotp-platform-").toFile())
        val provider = FakeProvider(store, PlatformUnlockKind.FINGERPRINT)
        val first = vaultKey(11)
        val second = vaultKey(23)

        assertEquals(HardwareKeyManager.Result.Ok(Unit), provider.enroll(first, token()))
        assertEquals(HardwareKeyManager.Result.Ok(Unit), provider.enroll(second, token()))
        val unlocked = provider.unlock(token())
        assertTrue(unlocked is HardwareKeyManager.Result.Ok)
        assertArrayEquals(second.encoded, (unlocked as HardwareKeyManager.Result.Ok).value.encoded)
    }

    @Test
    fun discardGoesThroughCustodyForItsOwnKindOnly() {
        val store = DesktopPlatformUnlockStore(Files.createTempDirectory("offlineotp-platform-").toFile())
        val provider = FakeProvider(store, PlatformUnlockKind.WINDOWS_HELLO)
        assertEquals(HardwareKeyManager.Result.Ok(Unit), provider.enroll(vaultKey(13), token()))

        provider.discard(checkNotNull(store.read()))
        assertEquals(1, provider.discarded)
        assertTrue(provider.custody.isEmpty())
        assertEquals(HardwareKeyManager.Result.Failed, provider.unlock(token()))
    }
}
