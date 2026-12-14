package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryDraft
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualEntryInputTest {
    @Test fun noteEditPreloadsBodyAndOtpTypeChangeIsExplicitAndValidated() {
        val note = ManualEntryInput(type = Entry.OTPType.NOTE, secret = "hidden body", label = "Note").build()
        val otp = ManualEntryInput(secret = "JBSWY3DPEHPK3PXP", hiddenLabel = "hidden label").build()
        val ssh = ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "Key", secret = "priv-key",
            publicKey = "ssh-ed25519 AAAAC3NzaC1", sshHost = "bastion.example.com", sshPassword = "ssh-pw").build()
        try {
            val sshEdit = ManualEntryInput.forEntryEdit(ssh)
            assertEquals("ssh-ed25519 AAAAC3NzaC1", sshEdit.publicKey)
            assertEquals("", sshEdit.secret)
            assertEquals("", sshEdit.sshPassword)
            val noteEdit = ManualEntryInput.forEntryEdit(note)
            assertEquals("hidden body", noteEdit.secret)
            val changed = noteEdit.copy(secret = "edited body").build(note)
            try { assertEquals("edited body", changed.getNote()); assertEquals("hidden body", note.getNote()) }
            finally { changed.destroy() }
            val otpEdit = ManualEntryInput.forEntryEdit(otp)
            assertEquals("hidden label", otpEdit.hiddenLabel)
            val counter = otpEdit.copy(type = Entry.OTPType.HOTP, timing = "7").build(otp)
            try {
                assertEquals(Entry.OTPType.HOTP, counter.getType())
                assertEquals(7L, counter.getCounter())
                assertEquals(Entry.OTPType.TOTP, otp.getType())
                assertEquals("hidden label", counter.getHiddenLabel())
            } finally { counter.destroy() }
            for (invalid in listOf(otpEdit.copy(type = Entry.OTPType.HOTP, secret = ""),
                otpEdit.copy(type = Entry.OTPType.HOTP, timing = "-1"),
                otpEdit.copy(type = Entry.OTPType.NOTE))) {
                var rejected = false
                try { invalid.build(otp).destroy() } catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
        } finally { note.destroy(); otp.destroy(); ssh.destroy() }
    }

    @Test fun steamEditKeepsAndAllowsChangesToSupportedParameters() {
        val original = Entry(Entry.OTPType.STEAM, "JBSWY3DPEHPK3PXP", 45, 5, "Steam", "account",
            TokenCalculator.HashAlgorithm.SHA1)
        try {
            val input = ManualEntryInput.forOtpEdit(original)
            assertEquals("45", input.timing)
            val edited = input.copy(timing = "60").build(original)
            try { assertEquals(60, edited.getPeriod()); assertEquals(original.getSecretEncoded(), edited.getSecretEncoded()) }
            finally { edited.destroy() }
        } finally { original.destroy() }
    }

    @Test fun explicitOtpEditLoadsCredentialsAndPersistsChangesWithoutChangingOriginal() {
        val original = ManualEntryInput(type = Entry.OTPType.MOTP, secret = "0123456789abcdef", pin = "1234", hiddenLabel = "protected").build()
        try {
            val edit = ManualEntryInput.forOtpEdit(original)
            assertEquals(original.getSecretEncoded(), edit.secret)
            assertEquals("1234", edit.pin); assertEquals("protected", edit.hiddenLabel)
            val replacement = edit.copy(secret = "fedcba9876543210", pin = "5678", hiddenLabel = "new").build(original)
            try {
                assertEquals("fedcba9876543210", replacement.getSecretEncoded())
                assertEquals("5678", replacement.getPin())
                assertEquals("1234", original.getPin())
                assertEquals("protected", original.getHiddenLabel())
            } finally { replacement.destroy() }
            assertTrue(edit.withoutSecrets().secret.isEmpty())
            assertFalse(edit.toString().contains("0123456789abcdef"))
        } finally { original.destroy() }
    }

    @Test
    fun explicitRemovalClearsOnlySelectedOptionalSecretsWithoutMutatingOriginal() {
        val motp = ManualEntryInput(type = Entry.OTPType.MOTP, secret = "0123456789abcdef",
            pin = "1234", hiddenLabel = "protected").build()
        val ssh = ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "Server", secret = "private", publicKey = "public",
            sshHost = "host", sshPassword = "password").build()
        try {
            val cleared = ManualEntryInput.fromEntry(motp).copy(clearPin = true, clearHiddenLabel = true).build(motp)
            try {
                assertEquals("", cleared.getPin())
                assertEquals("", cleared.getHiddenLabel())
                assertEquals(motp.getSecretEncoded(), cleared.getSecretEncoded())
                assertEquals("1234", motp.getPin())
                assertEquals("protected", motp.getHiddenLabel())
            } finally { cleared.destroy() }
            val changed = ManualEntryInput.fromEntry(ssh).copy(clearSshPassword = true).build(ssh)
            try {
                assertEquals("", changed.getSshConnection()!!.password)
                assertEquals("host", changed.getSshConnection()!!.host)
                assertEquals(ssh.getSshKeys().privateKey, changed.getSshKeys().privateKey)
                assertEquals("password", ssh.getSshConnection()!!.password)
            } finally { changed.destroy() }
            val retry = ManualEntryInput.fromEntry(motp).copy(clearPin = true, clearHiddenLabel = true).withoutSecrets()
            assertFalse(retry.clearPin || retry.clearHiddenLabel || retry.clearSshPassword)
        } finally { motp.destroy(); ssh.destroy() }
    }

    @Test
    fun removalRejectsCreationWrongTypesAndConflictingReplacementText() {
        val original = ManualEntryInput(type = Entry.OTPType.MOTP, secret = "0123456789abcdef", pin = "1234").build()
        try {
            val initial = ManualEntryInput.fromEntry(original)
            for (invalid in listOf(initial.copy(clearPin = true, pin = "new"),
                initial.copy(clearHiddenLabel = true, hiddenLabel = "new"), initial.copy(clearSshPassword = true))) {
                var rejected = false
                try { invalid.build(original).destroy() } catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
            var rejected = false
            try { ManualEntryInput(secret = "JBSWY3DPEHPK3PXP", clearHiddenLabel = true).build().destroy() }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue(rejected)
        } finally { original.destroy() }
    }

    @Test
    fun artworkCanBeAutomaticExplicitOrPreservedWithoutMutatingTheOriginal() {
        val automatic = ManualEntryInput(issuer = "GitHub", secret = "JBSWY3DPEHPK3PXP").build()
        try {
            assertEquals("GitHub", automatic.getThumbnailName())
            automatic.setThumbnailName("Google")
            val initial = ManualEntryInput.fromEntry(automatic)
            assertEquals("Google", initial.thumbnailName)
            assertEquals("Google", initial.withoutSecrets().thumbnailName)
            for ((choice, expected) in listOf(null to "Google", "Default" to "Default", "GitHub" to "GitHub")) {
                val edited = initial.copy(thumbnailName = choice, issuer = "Changed").build(automatic)
                try {
                    assertEquals(expected, edited.getThumbnailName())
                    assertEquals("Google", automatic.getThumbnailName())
                    assertEquals(automatic.getSecretEncoded(), edited.getSecretEncoded())
                } finally { edited.destroy() }
            }
            val explicit = ManualEntryInput(issuer = "GitHub", secret = "JBSWY3DPEHPK3PXP", thumbnailName = "Default").build()
            try { assertEquals("Default", explicit.getThumbnailName()) } finally { explicit.destroy() }
        } finally { automatic.destroy() }
    }

    @Test
    fun thumbnailNamesMustComeFromTheBundledCatalog() {
        for (name in listOf("", "github", "../logo", "not-a-brand")) {
            var rejected = false
            try { ManualEntryInput(secret = "JBSWY3DPEHPK3PXP", thumbnailName = name).build().destroy() }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue("non-catalog choice was accepted", rejected)
        }
    }

    @Test
    fun editsKeepSecretsOutOfTheFormAndPreserveMetadata() {
        val original = ManualEntryInput(secret = "JBSWY3DPEHPK3PXP", hiddenLabel = "protected").build()
        original.setLastUsed(123L)
        original.setUsedFrequency(7L)
        original.setDetailsVisible(true)
        original.setThumbnailName("GitHub")
        val initial = ManualEntryInput.fromEntry(original)
        assertTrue(initial.secret.isEmpty() && initial.hiddenLabel.isEmpty() && initial.pin.isEmpty())
        val edited = initial.copy(label = "new label").build(original)
        try {
            assertEquals(original.getSecretEncoded(), edited.getSecretEncoded())
            assertEquals("protected", edited.getHiddenLabel())
            assertEquals("GitHub", edited.getThumbnailName())
            assertEquals(123L, edited.getLastUsed())
            assertEquals(7L, edited.getUsedFrequency())
            assertTrue(edited.areDetailsVisible())
            var rejected = false
            try { initial.copy(type = Entry.OTPType.HOTP).build(original).destroy() }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue(rejected)
        } finally { edited.destroy(); original.destroy() }
    }

    @Test
    fun blankNoteKeyPinAndPasswordFieldsRetainTheOriginalValues() {
        val note = ManualEntryInput(type = Entry.OTPType.NOTE, label = "Note", secret = "  private note\n").build()
        val ssh = ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "Server", secret = "private key", publicKey = "public key",
            sshHost = "host", sshUser = "user", sshPort = "2222", sshPassword = "password").build()
        val motp = ManualEntryInput(type = Entry.OTPType.MOTP, secret = "0123456789abcdef", pin = "1234").build()
        try {
            for (original in listOf(note, ssh, motp)) {
                val initial = ManualEntryInput.fromEntry(original)
                assertTrue(listOf(initial.secret, initial.publicKey, initial.pin, initial.sshPassword).all { it.isEmpty() })
                val replacement = initial.copy(label = "renamed").build(original)
                try {
                    when (original.getType()) {
                        Entry.OTPType.NOTE -> assertEquals(note.getNote(), replacement.getNote())
                        Entry.OTPType.SSH_KEY -> {
                            assertEquals(ssh.getSshKeys().privateKey, replacement.getSshKeys().privateKey)
                            assertEquals(ssh.getSshKeys().publicKey, replacement.getSshKeys().publicKey)
                            assertEquals("password", replacement.getSshConnection()!!.password)
                            assertEquals(2222, replacement.getSshConnection()!!.port)
                        }
                        else -> assertEquals("1234", replacement.getPin())
                    }
                } finally { replacement.destroy() }
            }
        } finally { note.destroy(); ssh.destroy(); motp.destroy() }
    }

    @Test
    fun everyOfferedTypeUsesTheSharedBuilder() {
        for (type in EntryDraft.offerableTypes()) {
            val input = ManualEntryInput(type = type, issuer = "Example", label = "alice",
                secret = when (type) {
                    Entry.OTPType.NOTE -> " note\ntext "
                    Entry.OTPType.SSH_KEY -> "private key"
                    Entry.OTPType.MOTP -> "0123456789abcdef"
                    else -> "JBSW Y3DPEHPK3PXP"
                }, publicKey = "public key", timing = "30")
            val entry = input.build()
            try {
                assertEquals(type, entry.getType())
                assertEquals(false,entry.toJSON().has("tags"))
                if (type == Entry.OTPType.NOTE) assertEquals(" note\ntext ", entry.getNote())
                assertTrue(entry.getLastUsed() > 0)
            } finally { entry.destroy() }
        }
    }

    @Test fun sharedEditorPreservesVerbatimKeyMaterialAndWhitespaceOnlyNotes() {
        val publicKey = "  ssh-ed25519 AAAA user@example\n"
        val privateKey = "-----BEGIN PRIVATE KEY-----\nbody\n-----END PRIVATE KEY-----\n"
        val ssh = ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "key", secret = privateKey,
            publicKey = publicKey).build()
        val note = ManualEntryInput(type = Entry.OTPType.NOTE, label = "note", secret = "private").build()
        try {
            assertEquals(publicKey, ssh.getSshKeys().publicKey)
            assertEquals(privateKey, ssh.getSshKeys().privateKey)
            val edited = ManualEntryInput.fromEntry(ssh).copy(label = "renamed").build(ssh)
            val blankNote = ManualEntryInput.fromEntry(note).copy(secret = "   ").build(note)
            try {
                assertEquals(publicKey, edited.getSshKeys().publicKey)
                assertEquals(privateKey, edited.getSshKeys().privateKey)
                assertEquals("   ", blankNote.getNote())
            } finally { edited.destroy(); blankNote.destroy() }
        } finally { ssh.destroy(); note.destroy() }
    }

    @Test
    fun steamParametersAreFixedAndSecretsAreRedactedAndClearable() {
        val input = ManualEntryInput(type = Entry.OTPType.STEAM, secret = "JBSWY3DPEHPK3PXP",
            pin = "1234", sshPassword = "private-password", hiddenLabel = "hidden",
            publicKey = "public", digits = "invalid", timing = "invalid", algorithm = TokenCalculator.HashAlgorithm.SHA512)
        val entry = input.build()
        try {
            assertEquals(5, entry.getDigits())
            assertEquals(30, entry.getPeriod())
            assertEquals(TokenCalculator.HashAlgorithm.SHA1, entry.getAlgorithm())
            assertFalse(input.toString().contains(input.secret))
            val cleared = input.withoutSecrets()
            assertTrue(listOf(cleared.secret, cleared.pin, cleared.publicKey, cleared.sshPassword, cleared.hiddenLabel).all { it.isEmpty() })
        } finally { entry.destroy() }
    }

    @Test
    fun addActionRespectsFrameHostTerminalGuardAndNullAvailability() {
        var calls = 0
        val host = VaultFrameHost(VaultActions(onAddEntry = { calls++ }))
        val actions = host.actions
        actions.onAddEntry?.invoke()
        assertEquals(0, calls)
        host.render(VaultUiState())
        actions.onAddEntry?.invoke()
        assertEquals(1, calls)
        host.close()
        actions.onAddEntry?.invoke()
        assertEquals(1, calls)
        assertTrue(VaultActions().guarded { true }.onAddEntry == null)
    }
}
