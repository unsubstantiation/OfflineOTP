package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.ExpiringClipboard
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.ScreenTimerController
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import com.fairuniversal.offlineotp.ui.vault.VaultCards
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.desktop.storage.BlockedVaultDirectory

class DesktopEntryCopyTest {
    private class Harness : AutoCloseable {
        val dir = Files.createTempDirectory("compose-copy-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        val editor = EntryEditor(controller, state)
        var clipboardValue = ""
        var clipboardFails = false
        var now = 1_000L
        val clipboard = ExpiringClipboard(object : ScreenTimerController.Scheduler {
            override fun elapsedRealtime() = now
            override fun postDelayed(runnable: Runnable, delayMillis: Long) {}
            override fun remove(runnable: Runnable) {}
        }, object : ExpiringClipboard.Port {
            override fun read() = clipboardValue
            override fun write(text: String) { check(!clipboardFails); clipboardValue = text }
        })
        val copier = DesktopEntryCopy(state, editor, clipboard) { now }
        val entry = ManualEntryInput(issuer = "Example", label = "alice", secret = "JBSWY3DPEHPK3PXP").build()
        init { check(state.addSaved(controller, entry)); entry.setDetailsVisible(true) }
        override fun close() { BlockedVaultDirectory.restore(dir); clipboardFails = false; copier.close(); state.lock(); dir.deleteRecursively() }
    }

    @Test fun copyUsesTheLiveCodeAndRefusesAnEntryConcealedSinceTheFrame() {
        val h = Harness()
        try {
            val card = VaultCards.of(h.entry, h.now).copy(token = "stale")
            val request = h.copier.open(h.copier.bind(listOf(card)), card)!!
            h.now += 60_000
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE))
            assertEquals(h.entry.getCurrentOTP(), h.clipboardValue)
            h.clipboardValue = "untouched"
            val note = ManualEntryInput(type = Entry.OTPType.NOTE, label = "note", secret = "private").build()
            assertTrue(h.state.addSaved(h.controller, note))
            note.setDetailsVisible(true)
            val shown = VaultCards.of(note, h.now)
            val frame = h.copier.bind(listOf(shown))
            val open = h.copier.open(frame, shown)!!
            note.setDetailsVisible(false)
            assertFalse(h.copier.copy(open, EntryEditor.CopyField.TOKEN_OR_NOTE) == com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED)
            assertTrue(h.copier.open(frame, shown) == null)
            assertEquals("untouched", h.clipboardValue)
            note.setDetailsVisible(true)
            val again = h.copier.open(frame, shown)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(again, EntryEditor.CopyField.TOKEN_OR_NOTE))
            assertEquals("private", h.clipboardValue)
        } finally { h.close() }
    }

    @Test fun expiryAfterPersistenceLocksWithoutPublishingCapturedSecret() {
        val h = Harness()
        val lifetime = DesktopSessionLifetime(object : ScreenTimerController.Scheduler {
            override fun elapsedRealtime() = h.now
            override fun postDelayed(runnable: Runnable, delayMillis: Long) {}
            override fun remove(runnable: Runnable) {}
        }, 30) { h.copier.close(); h.state.lock() }
        try {
            val before = h.entry.getUsedFrequency()
            val card = VaultCards.of(h.entry, h.now)
            val request = h.copier.open(h.copier.bind(listOf(card)), card)!!
            var checks = 0
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.UNAVAILABLE, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE) {
                if (++checks == 2) h.now += 30_000 // Simulate the synchronous write crossing its deadline.
                lifetime.checkActive()
            })
            assertTrue(h.state.isLocked); assertEquals("", h.clipboardValue)
            val reopened = h.controller.openVault("test-password") as VaultController.Session.Loaded
            try { assertEquals(before + 1, reopened.entries.single().getUsedFrequency()) }
            finally { DesktopUnlockOperation.discard(reopened) }
        } finally { lifetime.close(); h.close() }
    }

    @Test fun failedPersistenceStillChecksDeadlineAndReentrantGuardCannotStealCopyAuthority() {
        val h = Harness()
        try {
            val card = VaultCards.of(h.entry, h.now)
            val frame = h.copier.bind(listOf(card)); val request = h.copier.open(frame, card)!!
            var replacement: DesktopEntryCopy.Request? = null
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.UNAVAILABLE, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE) {
                replacement = h.copier.open(frame, card); true
            })
            assertTrue(h.copier.pending === replacement); assertEquals("", h.clipboardValue)
            assertTrue(BlockedVaultDirectory.block(h.dir)); var checks = 0
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.UNAVAILABLE, h.copier.copy(replacement!!, EntryEditor.CopyField.TOKEN_OR_NOTE) {
                if (++checks == 2) { h.copier.close(); h.state.lock(); false } else true
            })
            assertEquals(2, checks); assertTrue(h.state.isLocked); assertEquals("", h.clipboardValue)
        } finally { h.close() }
    }

    @Test
    fun noteCopyPreservesWhitespaceAndRejectsUnsupportedFields() {
        val h = Harness()
        try {
            val note = ManualEntryInput(type = Entry.OTPType.NOTE, label = "Recovery", secret = "  line one\nline two  ").build()
            h.state.addSaved(h.controller, note)
            note.setDetailsVisible(true)
            val card = VaultCards.of(note, 0L)
            val frame = h.copier.bind(listOf(card))
            val request = h.copier.open(frame, card)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.UNAVAILABLE, h.copier.copy(request, EntryEditor.CopyField.PASSWORD))
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE))
            assertEquals("  line one\nline two  ", h.clipboardValue)
            h.copier.close()
            assertEquals("", h.clipboardValue)
            assertTrue(h.copier.open(frame, card) == null)
        } finally { h.close() }
    }

    @Test
    fun copiesLiveCodeNotFrameTextAndPersistsUsage() {
        val h = Harness()
        try {
            val card = VaultCards.of(h.entry, 1_000L).copy(token = "not-the-token")
            val frame = h.copier.bind(listOf(card))
            val request = h.copier.open(frame, card)!!
            h.now = 61_000L
            val frequency = h.entry.getUsedFrequency()
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE))
            assertEquals(h.entry.getCurrentOTP(), h.clipboardValue)
            assertEquals(frequency + 1, h.entry.getUsedFrequency())
            assertTrue(h.entry.areDetailsVisible())
            val reopened = h.controller.openVault("test-password") as VaultController.Session.Loaded
            val persisted = DesktopVaultState(reopened.key)
            persisted.load(reopened.entries)
            try { assertEquals(frequency + 1, persisted.entries().single().getUsedFrequency()) }
            finally { persisted.lock() }
        } finally { h.close() }
    }

    @Test
    fun failedPersistenceRollsBackUsageAndDoesNotTouchClipboard() {
        val h = Harness()
        try {
            val card = VaultCards.of(h.entry, 1_000L)
            val request = h.copier.open(h.copier.bind(listOf(card)), card)!!
            val before = h.entry.getLastUsed() to h.entry.getUsedFrequency()
            assertTrue(BlockedVaultDirectory.block(h.dir))
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.SAVE_FAILED, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE))
            assertEquals("", h.clipboardValue)
            assertEquals(before, h.entry.getLastUsed() to h.entry.getUsedFrequency())
        } finally { h.close() }
    }

    @Test
    fun replacedDismissedAndLockedTargetsCannotCopy() {
        val h = Harness()
        try {
            val card = VaultCards.of(h.entry, 1_000L)
            val frame = h.copier.bind(listOf(card))
            assertTrue(h.copier.open(frame, card.copy()) == null) // Same value is not frame authority.
            val request = h.copier.open(frame, card)!!
            h.copier.dismiss(request)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.UNAVAILABLE, h.copier.copy(request, EntryEditor.CopyField.TOKEN_OR_NOTE))
            val replacement = ManualEntryInput.fromEntry(h.entry).build(h.entry)
            h.state.replace(h.entry, replacement)
            assertTrue(h.copier.open(frame, card) == null)
            val newCard = VaultCards.of(replacement, 1_000L)
            val newRequest = h.copier.open(h.copier.bind(listOf(newCard)), newCard)!!
            h.state.lock()
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.UNAVAILABLE, h.copier.copy(newRequest, EntryEditor.CopyField.TOKEN_OR_NOTE))
            assertEquals("", h.clipboardValue)
        } finally { h.close() }
    }

    @Test
    fun sshCopiesOnlyTheExplicitlySelectedFieldAndReportsClipboardFailure() {
        val h = Harness()
        try {
            val ssh = ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "server", secret = "private-key",
                publicKey = "public-key", sshPassword = "connection-password").build()
            h.state.addSaved(h.controller, ssh)
            ssh.setDetailsVisible(true)
            val card = VaultCards.of(ssh, 0L)
            val frame = h.copier.bind(listOf(card))
            for ((field, expected) in listOf(EntryEditor.CopyField.SSH_PUBLIC_KEY to "public-key",
                    EntryEditor.CopyField.SSH_PRIVATE_KEY to "private-key", EntryEditor.CopyField.SSH_PASSWORD to "connection-password")) {
                val request = h.copier.open(frame, card)!!
                assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(request, field))
                assertEquals(expected, h.clipboardValue)
            }
            val request = h.copier.open(frame, card)!!
            h.clipboardFails = true
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.CLIPBOARD_FAILED, h.copier.copy(request, EntryEditor.CopyField.SSH_PUBLIC_KEY))
            assertEquals("connection-password", h.clipboardValue)
        } finally { h.close() }
    }

    @Test
    fun everyKindCopiesItsAccountAndPassword() {
        val h = Harness()
        try {
            val otpWithPw = ManualEntryInput(
                issuer = "GitHub",
                label = "alice@example.com",
                hiddenLabel = "otp-pw-secret",
                secret = "JBSWY3DPEHPK3PXP"
            ).build()
            assertTrue(h.state.addSaved(h.controller, otpWithPw))
            otpWithPw.setDetailsVisible(true)
            val otpCard = VaultCards.of(otpWithPw, 0L)
            assertTrue(otpCard.canCopyAccount)
            assertTrue(otpCard.canCopyPassword)
            val otpFrame = h.copier.bind(listOf(otpCard))
            val otpAccReq = h.copier.openAccount(otpFrame, otpCard)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(otpAccReq, EntryEditor.CopyField.ACCOUNT))
            assertEquals("alice@example.com", h.clipboardValue)
            val otpPwReq = h.copier.openPassword(otpFrame, otpCard)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(otpPwReq, EntryEditor.CopyField.ENTRY_PASSWORD))
            assertEquals("otp-pw-secret", h.clipboardValue)

            val emailAccount = com.fairuniversal.offlineotp.Utilities.EmailMaterial.create(
                name = "Ops Mail",
                address = "ops@example.com",
                incomingHost = "imap.example.com",
                incomingPort = 993,
                incomingEncryption = 0,
                incomingProtocol = 0,
                incomingUser = "ops@example.com",
                incomingPassword = "in-secret",
                incomingAuth = 1,
                outgoingHost = "smtp.example.com",
                outgoingPort = 465,
                outgoingEncryption = 0,
                outgoingUser = "ops@example.com",
                outgoingPassword = "out-secret",
                outgoingAuth = 1
            )
            val email = Entry.email(emailAccount.account, emailAccount.identity, emailAccount.identities)
            assertTrue(h.state.addSaved(h.controller, email))
            email.setDetailsVisible(true)
            val emailCard = VaultCards.of(email, 0L)
            assertTrue(emailCard.canCopyAccount)
            assertTrue(emailCard.canCopyPassword)
            val emailFrame = h.copier.bind(listOf(emailCard))

            val emailAccReq = h.copier.openAccount(emailFrame, emailCard)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(emailAccReq, EntryEditor.CopyField.ACCOUNT))
            assertEquals("ops@example.com", h.clipboardValue)

            val emailPwReq = h.copier.openPassword(emailFrame, emailCard)!!
            assertEquals(listOf("Incoming password", "Outgoing password"), emailPwReq.passwordChoiceLabels)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copyPasswordChoice(emailPwReq, 0))
            assertEquals("in-secret", h.clipboardValue)
            val emailPwReq2 = h.copier.openPassword(emailFrame, emailCard)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copyPasswordChoice(emailPwReq2, 1))
            assertEquals("out-secret", h.clipboardValue)

            val emailReq1 = h.copier.open(emailFrame, emailCard)!!
            assertEquals(listOf("Incoming password", "Outgoing password"), emailReq1.passwordChoiceLabels)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copyPasswordChoice(emailReq1, 0))
            assertEquals("in-secret", h.clipboardValue)

            val passwordCsv = "name,url,username,password\r\nGitLab,gitlab.example.com,alice,pw-secret\r\n".toByteArray()
            val pw = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
                passwordCsv,
                "logins.csv",
                com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL
            ).single()
            assertTrue(h.state.addSaved(h.controller, pw))
            pw.setDetailsVisible(true)
            val pwCard = VaultCards.of(pw, 0L)
            assertTrue(pwCard.canCopyAccount)
            assertTrue(pwCard.canCopyPassword)
            val pwFrame = h.copier.bind(listOf(pwCard))
            val pwAccReq = h.copier.openAccount(pwFrame, pwCard)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(pwAccReq, EntryEditor.CopyField.ACCOUNT))
            assertEquals("alice", h.clipboardValue)
            val pwDirectReq = h.copier.openPassword(pwFrame, pwCard)!!
            assertEquals(com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome.COPIED, h.copier.copy(pwDirectReq, EntryEditor.CopyField.ENTRY_PASSWORD))
            assertEquals("pw-secret", h.clipboardValue)
        } finally { h.close() }
    }
}
