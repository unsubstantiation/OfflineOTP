package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.ui.vault.EmailEntryInput
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopEntryCreationTest {
    private val input = ManualEntryInput(secret = "JBSWY3DPEHPK3PXP", issuer = "Example", label = "alice")
    private fun state() = DesktopVaultState(SecretKeySpec(ByteArray(32) { 1 }, "AES"))

    private val email = EmailEntryInput(address = "alice@example.com", incomingHost = "imap.example.com",
        outgoingHost = "smtp.example.com", incomingPassword = "incoming", outgoingPassword = "outgoing")

    @Test fun preparedEmailHandsOffOnceAndPersistsThroughBackgroundTransaction() {
        val dir = Files.createTempDirectory("prepared-email-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key); val worker = ArrayList<Runnable>(); val ui = ArrayList<Runnable>()
        val creation = DesktopEntryCreation(state)
        val transaction = DesktopEntryTransaction(state, controller.detachedSave(java.util.concurrent.Executor { worker.add(it) }, { ui.add(it) }), state::lock)
        var borrowed: Entry? = null
        try {
            creation.open(); val request = creation.pending!!
            assertTrue(creation.prepareEmail(request, email, { true }) { draft ->
                borrowed = draft
                assertFalse(creation.prepareEmail(request, email, { true }) { error("duplicate") })
                creation.close()
                assertTrue(transaction.submitNew(draft, { true }) {})
            })
            assertEquals(0, borrowed!!.getSecretSize()); assertTrue(state.entries().isEmpty())
            worker.removeAt(0).run(); ui.removeAt(0).run()
            val reopened = controller.openVault("password") as VaultController.Session.Loaded
            try {
                val account = reopened.entries.single().getEmailAccount()
                assertEquals("incoming", account.account.getString("password"))
                assertEquals("outgoing", account.identity.getString("password"))
            } finally { DesktopUnlockOperation.discard(reopened) }
        } finally { transaction.close(); creation.close(); state.lock(); dir.deleteRecursively() }
    }
    @Test fun prepareRejectsInvalidDuplicateExpiredAndStaleDraftsAndCleansThrowingHandoff() {
        val state = state(); val creation = DesktopEntryCreation(state)
        try {
            creation.open(); val request = creation.pending!!
            assertFalse(creation.prepare(request, input.copy(secret = "!"), { true }) { error("invalid") })
            assertEquals(DesktopEntryCreation.Failure.INVALID_INPUT, request.failure)
            assertFalse(creation.prepare(request, input, { false }) { error("expired") })
            val existing = input.build(); state.add(existing)
            assertFalse(creation.prepare(request, input, { true }) { error("duplicate") })
            assertEquals(DesktopEntryCreation.Failure.SAVE_FAILED, request.failure)
            creation.open(); val fresh = creation.pending!!
            assertFalse(creation.prepare(request, input, { true }) { error("stale") })
            var borrowed: Entry? = null
            try { creation.prepare(fresh, input.copy(label = "new"), { true }) { borrowed = it; error("handoff") } }
            catch (_: IllegalStateException) {}
            assertEquals(0, borrowed!!.getSecretSize()); assertTrue(creation.pending == null)
            assertTrue(state.entries().single() === existing)
        } finally { creation.close(); state.lock() }
    }

    @Test
    fun dismissReplacementAndLockRejectLateHandoffs() {
        val state = state()
        var handoffs = 0
        val creation = DesktopEntryCreation(state)
        creation.open()
        val first = creation.pending!!
        creation.open()
        val second = creation.pending!!
        assertFalse(creation.prepare(first, input, { true }) { handoffs++ })
        creation.dismiss(first)
        assertTrue(creation.pending === second)
        creation.dismiss(second)
        assertFalse(creation.prepare(second, input, { true }) { handoffs++ })
        creation.open()
        val third = creation.pending!!
        state.lock() // Even if the UI hasn't disposed its dialog yet.
        assertFalse(creation.prepare(third, input, { true }) { handoffs++ })
        creation.close()
        creation.open()
        assertTrue(creation.pending == null)
        assertEquals(0, handoffs)
    }

    @Test
    fun passwordCreationPreservesInitialCategoryClearsFailureAndHandsOffOnce() {
        val dir = Files.createTempDirectory("prepared-password-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        val creation = DesktopEntryCreation(state)
        try {
            creation.open(EntryListPresentation.Category.PASSWORDS)
            val request = creation.pending!!
            assertEquals(EntryListPresentation.Category.PASSWORDS, request.initialCategory)
            assertFalse(creation.preparePassword(request, PasswordEntryInput(issuer = "GitHub", password = ""), { true }) { })
            assertEquals(DesktopEntryCreation.Failure.INVALID_INPUT, request.failure)
            creation.clearFailure(request)
            assertEquals(null, request.failure)

            var handedOff: Entry? = null
            val valid = PasswordEntryInput(
                issuer = "GitHub",
                url = "https://github.com/login",
                username = "octocat",
                password = "secret-password",
                note = "ssh fallback"
            )
            assertTrue(creation.preparePassword(request, valid, { true }) { draft ->
                handedOff = Entry(draft.toJSON())
            })
            assertEquals(null, creation.pending)
            assertFalse(creation.preparePassword(request, valid, { true }) { })
            val copy = handedOff!!
            try {
                assertTrue(copy.isPassword())
                assertEquals("GitHub", copy.getIssuer())
                assertEquals("octocat", copy.getLabel())
                assertEquals("secret-password", copy.getPasswordFields().value("password"))
                assertEquals("ssh fallback", copy.getPasswordFields().value("note"))
            } finally {
                copy.destroy()
            }
        } finally {
            creation.close()
            state.lock()
            dir.deleteRecursively()
        }
    }
}
