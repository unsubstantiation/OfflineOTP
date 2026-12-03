/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless vectors for the desktop security-key workflows. Real PC/SC hardware cannot exist in
 * this environment, so the same scripted yubikit stubs the core sandbox checks use stand in for
 * the key: OathSandbox for OATH and FidoSandbox for the FIDO2 PRF. The envelope store is the
 * real file-backed DesktopHardwareUnlockStore over a temporary directory.
 */
package com.fairuniversal.offlineotp.desktop.hardware

import com.yubico.yubikit.core.YubiKeyDevice
import com.yubico.yubikit.core.smartcard.SmartCardConnection
import com.yubico.yubikit.fido.client.FidoSandbox
import com.yubico.yubikit.fido.webauthn.Extensions
import com.yubico.yubikit.fido.webauthn.PublicKeyCredential
import com.yubico.yubikit.oath.Code
import com.yubico.yubikit.oath.Credential
import com.yubico.yubikit.oath.OathSandbox
import com.yubico.yubikit.oath.OathType
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockStoragePort
import com.fairuniversal.offlineotp.desktop.control.HardwareKeyManager
import com.fairuniversal.offlineotp.desktop.control.VaultController
import com.fairuniversal.offlineotp.desktop.storage.DesktopHardwareUnlockStore
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator

class HardwareKeyManagerTest {

    @Test fun renameChecksIdentityCollisionConsentAndPermissionWithoutCalculating() {
        val client = com.fairuniversal.offlineotp.Utilities.HardwareOathClient
        val selected = Credential("old".toByteArray(), OathType.TOTP, null, "old", 60)
        fun attempt(device: String = "fake-device", confirmed: Boolean = true, issuer: String = "example",
                    name: String = "new", permitted: () -> Boolean = { true }): Boolean = try {
            client.renameOnKey(smartCardDevice(), null, device, selected, issuer, name, confirmed, permitted); true
        } catch (_: Exception) { false }
        OathSandbox.reset()
        try {
            OathSandbox.credentials = listOf(selected)
            assertTrue(!attempt(confirmed = false)); assertTrue(!attempt(device = "other"))
            assertTrue(!attempt(issuer = "ambiguous:issuer")); assertTrue(!attempt(name = "a".repeat(65)))
            assertTrue(!attempt(permitted = { false }))
            OathSandbox.credentials = listOf(selected, Credential("60/example:new".toByteArray()))
            assertTrue(!attempt())
            OathSandbox.credentials = listOf(selected, selected)
            assertTrue(!attempt())
            OathSandbox.credentials = listOf(Credential(selected.id, OathType.TOTP, null, "old", 30))
            assertTrue(!attempt())
            OathSandbox.credentials = listOf(selected)
            var checks = 0
            assertTrue(!attempt(permitted = { ++checks < 4 }))
            assertEquals(0, OathSandbox.renames)
            assertTrue(attempt()); assertEquals(1, OathSandbox.renames)
            assertEquals("60/example:new", String(OathSandbox.renamedId!!))
            assertEquals(0, OathSandbox.calculations); assertEquals(0, OathSandbox.writes); assertEquals(0, OathSandbox.deletions)
            OathSandbox.credentials = listOf(Credential("60/old".toByteArray(), OathType.TOTP, null, "old", 60))
            val canonical = OathSandbox.credentials.single()
            var rejected = false
            try { client.renameOnKey(smartCardDevice(), null, "fake-device", canonical, "", "old", true) { true } }
            catch (_: Exception) { rejected = true }
            assertTrue(rejected); assertEquals(1, OathSandbox.renames)
        } finally { OathSandbox.reset() }
    }

    @Test fun deletionRequiresConfirmationExactIdentityAndLivePermission() {
        val client = com.fairuniversal.offlineotp.Utilities.HardwareOathClient
        val selected = Credential(byteArrayOf(1), OathType.HOTP, "issuer", "account")
        fun attempt(device: String = "fake-device", confirmed: Boolean = true, permitted: () -> Boolean = { true }): Boolean =
            try { client.deleteFromKey(smartCardDevice(), null, device, selected, confirmed, permitted); true }
            catch (_: Exception) { false }
        OathSandbox.reset()
        try {
            OathSandbox.credentials = listOf(selected)
            assertTrue(!attempt(confirmed = false)); assertTrue(!attempt(device = "other"))
            assertTrue(!attempt(permitted = { false }))
            OathSandbox.credentials = listOf(Credential(byteArrayOf(1), OathType.HOTP, "issuer", "changed"))
            assertTrue(!attempt())
            OathSandbox.credentials = listOf(selected, selected)
            assertTrue(!attempt())
            assertEquals(0, OathSandbox.deletions)
            OathSandbox.credentials = listOf(selected)
            // withSession checks permission three times before entering the deletion body.
            var checks = 0
            assertTrue(!attempt(permitted = { ++checks < 4 }))
            assertEquals(0, OathSandbox.deletions)
            assertTrue(attempt()); assertEquals(1, OathSandbox.deletions)
            assertEquals(0, OathSandbox.calculations); assertEquals(0, OathSandbox.writes)
            assertTrue(OathSandbox.credentials.isEmpty())
        } finally { OathSandbox.reset() }
    }

    private class FakeSource(var devices: List<YubiKeyDevice>) : HardwareDeviceSource {
        var closed = false
            private set
        override fun scan(): List<YubiKeyDevice> = devices
        override fun close() { closed = true }
    }

    /** A key whose CCID connection is accepted by the stubbed OathSession. */
    private fun smartCardDevice(): YubiKeyDevice = object : YubiKeyDevice {
        override fun <T> openConnection(type: Class<T>): T = type.cast(
            object : SmartCardConnection { override fun close() {} })!!
    }

    private fun failingDevice(): YubiKeyDevice = object : YubiKeyDevice {
        override fun <T> openConnection(type: Class<T>): T =
            throw RuntimeException("detail that must never reach the caller")
    }

    private fun manager(source: HardwareDeviceSource, dir: File): HardwareKeyManager =
        HardwareKeyManager(source, DesktopHardwareUnlockStore(dir))

    private fun managerWithStore(source: HardwareDeviceSource, store: HardwareUnlockStoragePort) =
        HardwareKeyManager(source, store)

    /** Re-arms the PRF assertion after enrollment: Enrollment.close() wipes the shared stub
     *  array, while a real key evaluates the PRF afresh on every calculate(). The producer builds
     *  a fresh value array rather than reusing the zeroed enrollment instance. */
    private fun rearmAssertion(id: ByteArray, prfValues: () -> ByteArray) {
        FidoSandbox.assertion = PublicKeyCredential(
            id.clone(),
            Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to prfValues())))))
    }

    private class RejectingStore : HardwareUnlockStoragePort {
        var writes = 0
            private set
        override fun readEnvelope(): ByteArray? = null
        override fun writeEnvelope(envelope: ByteArray): Boolean {
            writes++
            return false
        }
        override fun removeEnvelope() {}
    }

    @After
    fun resetSandboxes() {
        OathSandbox.reset()
        FidoSandbox.reset()
    }

    @Test fun composeOathBrowserShowsEveryUsableListedCodeAndHidesExpiredOnes() {
        val state = com.fairuniversal.offlineotp.desktop.control.DesktopVaultState(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES"))
        val tasks = arrayListOf<Runnable>(); val delivered = arrayListOf<Runnable>()
        val credential = Credential(byteArrayOf(1), OathType.TOTP, "Example", "alice")
        val counter = Credential(byteArrayOf(2), OathType.HOTP, "Example", "counter")
        val accounts = com.fairuniversal.offlineotp.Utilities.HardwareOathClient.Accounts("bound-device", listOf(
            com.fairuniversal.offlineotp.Utilities.HardwareOathClient.Account(credential, "123456", 30000, 0),
            com.fairuniversal.offlineotp.Utilities.HardwareOathClient.Account(counter, null, 0)))
        var calculations = 0
        val owner = com.fairuniversal.offlineotp.desktop.control.DesktopHardwareOath(state,
            java.util.concurrent.Executor { tasks.add(it) }, { delivered.add(it) }, {},
            { _, _ -> HardwareKeyManager.Result.Ok(accounts) }, { _, device, selected, _ ->
                assertEquals("bound-device", device); calculations++
                HardwareKeyManager.Result.Ok(com.fairuniversal.offlineotp.Utilities.HardwareOathClient.Account(selected.credential, "654321", 30000, 0))
            })
        try {
            owner.open(); val request = owner.pending!!
            owner.submit(request, charArrayOf(), null) { true }; tasks.removeAt(0).run(); delivered.removeAt(0).run()
            // Listing already made the key calculate these codes; the form shows them while the
            // key's window is open, exactly as the phone's page does. HOTP waits for consent.
            assertEquals("123456", owner.rows(request, 1000)[0].code)
            assertEquals(null, owner.rows(request, 1000)[1].code)
            assertEquals(null, owner.rows(request, 30000)[0].code)
            assertEquals(0, calculations)
            owner.submit(request, charArrayOf(), 0) { true }; tasks.removeAt(0).run(); delivered.removeAt(0).run()
            assertEquals("654321", owner.rows(request, 1000)[0].code)
            assertEquals(null, owner.rows(request, 30000)[0].code)
            owner.submit(request, charArrayOf(), 1) { true }; tasks.removeAt(0).run(); delivered.removeAt(0).run()
            assertEquals(2, calculations); assertTrue(owner.rows(request, 40000)[1].counter)
            assertEquals("654321", owner.rows(request, 40000)[1].code)
        } finally { owner.close(); state.lock() }
    }

    @Test
    fun missingKeyCancellationAndProviderFailureAreTypedResults() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        val empty = manager(FakeSource(emptyList()), dir)

        assertTrue(empty.listOathAccounts(null, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.NoKey)
        assertTrue(empty.unlockWithKey(null, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Failed) // no enrollment yet

        val token = HardwareKeyManager.CancelToken().also { it.cancel() }
        assertTrue(empty.listOathAccounts(null, token) is HardwareKeyManager.Result.Canceled)

        val broken = manager(FakeSource(listOf(failingDevice())), dir)
        assertTrue(broken.listOathAccounts(null, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Failed)
    }

    @Test
    fun oathListAndCalculateRunThroughTheFakeKey() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        val credential = Credential(byteArrayOf(1, 2), OathType.TOTP, "Example", "alice")
        OathSandbox.codes = mapOf(credential to Code("123456", 0L, Long.MAX_VALUE))
        val manager = manager(FakeSource(listOf(smartCardDevice())), dir)

        val listed = manager.listOathAccounts(null, HardwareKeyManager.CancelToken())
        assertTrue(listed is HardwareKeyManager.Result.Ok)
        assertEquals(1, (listed as HardwareKeyManager.Result.Ok).value.items.size)

        val calculated = manager.calculateOath(
            null, "fake-device",
            com.fairuniversal.offlineotp.Utilities.HardwareOathClient.Account(
                credential, null, 0),
            HardwareKeyManager.CancelToken())
        assertTrue(calculated is HardwareKeyManager.Result.Ok)
        assertEquals("123456", (calculated as HardwareKeyManager.Result.Ok).value.code)
        assertEquals(1, OathSandbox.calculations)
    }

    @Test fun enrollmentWipesEncodedKeyOnSuccessFailureAndPostDeviceCancellation() {
        for (mode in 0..3) {
            val id = byteArrayOf(4, 2)
            FidoSandbox.enrollment = PublicKeyCredential(id, Extensions(mapOf("prf" to mapOf("enabled" to true))))
            rearmAssertion(id) { ByteArray(32) { 7 } }
            val token = HardwareKeyManager.CancelToken()
            val original = ByteArray(32) { (it + 1).toByte() }
            var encoded: ByteArray? = null
            val key = object : javax.crypto.SecretKey {
                override fun getAlgorithm() = "AES"
                override fun getFormat() = "RAW"
                override fun getEncoded(): ByteArray = original.clone().also {
                    encoded = it
                    if (mode == 2) token.cancel() // After the device returns, before local write.
                }
            }
            var writes = 0
            val store = object : HardwareUnlockStoragePort {
                override fun readEnvelope(): ByteArray? = null
                override fun writeEnvelope(envelope: ByteArray): Boolean {
                    writes++
                    if (mode == 3) error("storage failure")
                    return mode == 0
                }
                override fun removeEnvelope() {}
            }
            val manager = managerWithStore(FakeSource(listOf(smartCardDevice())), store)
            val pin = "123456".toCharArray()
            try {
                val result = manager.enroll(pin, key, token)
                when (mode) {
                    0 -> assertTrue(result is HardwareKeyManager.Result.Ok)
                    2 -> assertTrue(result is HardwareKeyManager.Result.Canceled)
                    else -> assertTrue(result is HardwareKeyManager.Result.Failed)
                }
                assertEquals(if (mode == 2) 0 else 1, writes)
                assertTrue(encoded!!.all { it == 0.toByte() })
                assertTrue(pin.all { it == ' ' })
                assertArrayEquals(ByteArray(32) { (it + 1).toByte() }, original)
            } finally { manager.close() }
        }
    }

    @Test
    fun enrollmentPersistsAnEnvelopeAndHardwareUnlockRecoversTheVaultKey() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        val vaultKey = KeyGenerator.getInstance("AES").generateKey()
        val id = byteArrayOf(3, 1, 4, 1, 5)
        val prf = ByteArray(32) { (it + 1).toByte() }
        FidoSandbox.enrollment = PublicKeyCredential(
            id, Extensions(mapOf("prf" to mapOf("enabled" to true))))
        FidoSandbox.assertion = PublicKeyCredential(
            id.clone(),
            Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to prf)))))

        val manager = manager(FakeSource(listOf(smartCardDevice())), dir)
        assertTrue(manager.enroll(null, vaultKey, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Ok)
        assertTrue(manager.isEnrolled())

        rearmAssertion(id) { ByteArray(32) { (it + 1).toByte() } }
        val recovered = manager.unlockWithKey(null, HardwareKeyManager.CancelToken())
        assertTrue(recovered is HardwareKeyManager.Result.Ok)
        assertArrayEquals(vaultKey.encoded, (recovered as HardwareKeyManager.Result.Ok).value.encoded)

        assertTrue(manager.removeEnrollment())
        assertTrue(!manager.isEnrolled())
    }

    @Test
    fun failedEnrollmentPersistsNothingAndCanceledEnrollmentDoesNotTouchTheStore() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        val vaultKey = KeyGenerator.getInstance("AES").generateKey()
        val id = byteArrayOf(9)
        FidoSandbox.enrollment = PublicKeyCredential(
            id, Extensions(mapOf("prf" to mapOf("enabled" to true))))
        FidoSandbox.assertion = PublicKeyCredential(
            id, Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to ByteArray(32) { 2 })))))

        // The stubbed WebAuthnClient never opens the device, so a rejecting store is the reliable
        // way to exercise the persistence-failure branch.
        val rejecting = RejectingStore()
        val failed = managerWithStore(FakeSource(listOf(smartCardDevice())), rejecting)
        assertTrue(failed.enroll(null, vaultKey, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Failed)
        assertEquals(1, rejecting.writes)
        assertTrue(rejecting.readEnvelope() == null)

        val callsBeforeCancel = FidoSandbox.makeCalls
        val token = HardwareKeyManager.CancelToken().also { it.cancel() }
        val canceled = manager(FakeSource(listOf(smartCardDevice())), dir)
        assertTrue(canceled.enroll(null, vaultKey, token) is HardwareKeyManager.Result.Canceled)
        assertTrue(!canceled.isEnrolled())
        // A pre-canceled token must not reach the device at all.
        assertEquals(callsBeforeCancel, FidoSandbox.makeCalls)
    }

    @Test
    fun recoveredKeyOpensTheVaultThroughTheController() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        val password = "hardware-controller-password"
        val controller = VaultController(DesktopStorage.open(dir))
        val opened = controller.createVault(password) as VaultController.Session.Loaded

        val id = byteArrayOf(7, 7, 7)
        val prf = ByteArray(32) { (it + 4).toByte() }
        FidoSandbox.enrollment = PublicKeyCredential(
            id, Extensions(mapOf("prf" to mapOf("enabled" to true))))
        FidoSandbox.assertion = PublicKeyCredential(
            id.clone(),
            Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to prf)))))

        val manager = manager(FakeSource(listOf(smartCardDevice())), dir)
        assertTrue(manager.enroll(null, opened.key, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Ok)
        rearmAssertion(id) { ByteArray(32) { (it + 4).toByte() } }
        val recovered = (manager.unlockWithKey(null, HardwareKeyManager.CancelToken())
            as HardwareKeyManager.Result.Ok).value

        val session = controller.unlockWithKey(recovered)
        assertTrue(session is VaultController.Session.Loaded)
        assertEquals(0, (session as VaultController.Session.Loaded).entries.size)
    }

    @Test
    fun pinIsZeroizedOnEveryOperationPath() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        OathSandbox.codes = emptyMap()
        val ready = manager(FakeSource(listOf(smartCardDevice())), dir)
        val empty = manager(FakeSource(emptyList()), dir)

        // Successful op: the PIN buffer is wiped after the device interaction.
        val goodPin = "123456".toCharArray()
        assertTrue(ready.listOathAccounts(goodPin, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Ok)
        assertTrue(goodPin.all { it == ' ' })

        // No-key path: the PIN never reaches a device but must still be wiped.
        val noKeyPin = "999999".toCharArray()
        assertTrue(empty.listOathAccounts(noKeyPin, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.NoKey)
        assertTrue(noKeyPin.all { it == ' ' })

        // Pre-canceled path: same rule.
        val canceledPin = "424242".toCharArray()
        val token = HardwareKeyManager.CancelToken().also { it.cancel() }
        assertTrue(ready.listOathAccounts(canceledPin, token)
            is HardwareKeyManager.Result.Canceled)
        assertTrue(canceledPin.all { it == ' ' })

        // Hardware unlock with no enrollment returns Failed before device selection; wipe anyway.
        val unlockPin = "313370".toCharArray()
        assertTrue(ready.unlockWithKey(unlockPin, HardwareKeyManager.CancelToken())
            is HardwareKeyManager.Result.Failed)
        assertTrue(unlockPin.all { it == ' ' })
    }

    @Test
    fun closeForwardsToTheDeviceSource() {
        val dir = Files.createTempDirectory("offlineotp-hw-").toFile()
        val source = FakeSource(emptyList())
        manager(source, dir).close()
        assertTrue(source.closed)
    }
}
