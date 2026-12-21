/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless end-to-end vectors for entry edits, encrypted backup round trips and QR
 * import, driven through the real java.nio vault directory with a QR decoder fake.
 */
package com.fairuniversal.offlineotp.desktop.control

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.desktop.storage.BlockedVaultDirectory
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.CryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupHeader
import com.fairuniversal.offlineotp.Utilities.SshConnection
import com.fairuniversal.offlineotp.Utilities.QrImageDecoder
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.ArrayList
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class EntryEditorAndBackupTest {

    private val password = "editor-backup-test-password"

    private fun harness(): Triple<File, VaultController, DesktopVaultState> {
        val dir = Files.createTempDirectory("offlineotp-editor-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault(password) as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        return Triple(dir, controller, state)
    }

    private fun entry(issuer: String, label: String): Entry =
        Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1)

    private class FixedQrDecoder(private val text: String?) : QrImageDecoder {
        override fun decode(imageBytes: ByteArray): String? = text
    }

    @Test
    fun desktopUriMigrationRequiresConfirmationAndRejectsReusedConfirmation() {
        val (dir, controller, state) = harness()
        val coordinator = BackupCoordinator(controller, state)
        val importer = DesktopUriImport(state, coordinator)
        try {
            importer.open()
            val request = checkNotNull(importer.pending)
            assertFalse(importer.submit(request, MigrationFixture.migrationUri(0, "first"), true) { true })
            assertTrue(state.entries().isEmpty())
            assertFalse(importer.submit(request, MigrationFixture.migrationUri(1, "second"), true) { true })
            assertTrue(state.entries().isEmpty())
            assertTrue(request.confirmation.orEmpty().contains("first"))
            assertTrue(request.confirmation.orEmpty().contains("second"))
            assertFalse(importer.confirm(request) { false })
            assertTrue(state.entries().isEmpty())
            assertTrue(importer.confirm(request) { true })
            assertEquals(2, state.entries().size)
            assertFalse(importer.confirm(request) { true })
            assertEquals(2, state.entries().size)
        } finally { importer.close(); state.lock(); dir.deleteRecursively() }
    }

    @Test
    fun desktopUriMigrationCancellationWipesPreparedBatchWithoutWriting() {
        val (dir, controller, state) = harness()
        val coordinator = BackupCoordinator(controller, state)
        val importer = DesktopUriImport(state, coordinator)
        try {
            importer.open(); val request = checkNotNull(importer.pending)
            importer.submit(request, MigrationFixture.migrationUri(0, "first"), true) { true }
            importer.submit(request, MigrationFixture.migrationUri(1, "second"), true) { true }
            assertTrue(coordinator.migrationPreview != null)
            importer.dismiss(request)
            assertTrue(coordinator.migrationPreview == null)
            assertFalse(importer.confirm(request) { true })
            assertTrue(state.entries().isEmpty())
        } finally { importer.close(); state.lock(); dir.deleteRecursively() }
    }

    @Test
    fun visibilityPersistsAcrossVaultAndEncryptedBackupAndFailsClosed() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val otp = entry("Issuer", "OTP")
        val note = Entry(Entry.OTPType.NOTE, "secret", "", "Note")
        val key = Entry.sshKey("public", "private", "", "Key")
        for (item in listOf(otp, note, key)) assertTrue(editor.add(item))
        assertEquals(EntryEditor.TokenCopyResult.Unavailable, editor.copyToken(note))
        assertEquals(EntryEditor.TokenCopyResult.Unavailable, editor.copySshKey(key, false))
        assertTrue(editor.setDetailsVisible(note, true))
        assertTrue(editor.setDetailsVisible(key, true))
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals(listOf(false, true, true), reopened.entries.map { it.areDetailsVisible() })
        val backup = BackupCoordinator(controller, state).encryptedBackup(password)
        val other = VaultController(DesktopStorage.open(Files.createTempDirectory("privacy-backup-").toFile()))
        val otherState = DesktopVaultState((other.createVault(password) as VaultController.Session.Loaded).key)
        assertEquals(3, BackupCoordinator(other, otherState).restoreEncrypted(password, backup))
        // A restore adopts its entries visible, including ones the backup persisted concealed.
        assertEquals(listOf(true, true, true), otherState.entries().map { it.areDetailsVisible() })
        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            assertFalse(editor.setDetailsVisible(otp, true))
            assertFalse(otp.areDetailsVisible())
            assertFalse(editor.setDetailsVisible(note, false))
            assertFalse(note.areDetailsVisible())
        } finally { assertTrue(BlockedVaultDirectory.restore(dir)) }
        assertTrue((controller.openVault(password) as VaultController.Session.Loaded).entries[1].areDetailsVisible())
    }

    @Test
    fun passwordImportIsAtomicAndPreservesTheOriginalFile() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val csv = "name,url,username,password,note\r\nSite,https://example.test,alice,secret,note\r\n".toByteArray()
        val individual = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(csv, "file.csv",
            com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL)
        assertEquals(1, editor.importEntries(individual))
        val duplicate = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(csv, "file.csv",
            com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL)
        assertEquals(0, editor.importEntries(duplicate))
        val archive = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(csv, "file.csv",
            com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.ARCHIVE)
        assertEquals(1, editor.importEntries(archive))
        val reopened = VaultController(DesktopStorage.open(dir)).openVault(password) as VaultController.Session.Loaded
        assertEquals("secret", reopened.entries[0].getPasswordFields().value("password"))
        assertTrue(csv.contentEquals(reopened.entries[1].exportPasswordArchive()))
        // An import arrives adopted visible, so the password is copyable without a Reveal press.
        assertEquals("secret", (editor.copyPassword(state.entries()[0]) as EntryEditor.TokenCopyResult.Copied).token)
        assertTrue(editor.setDetailsVisible(state.entries()[0], true))
        assertEquals("secret", (editor.copyPassword(state.entries()[0]) as EntryEditor.TokenCopyResult.Copied).token)
        val vaultFile = File(dir, Constants.FILENAME_DATABASE)
        assertFalse(String(vaultFile.readBytes(), Charsets.ISO_8859_1).contains("secret"))
        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            val more = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
                "name,url,username,password\nother,https://other.test,bob,newsecret\n".toByteArray(),
                "other.csv", com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL)
            assertEquals(null, editor.importEntries(more))
            assertEquals(2, state.entries().size)
        } finally { assertTrue(BlockedVaultDirectory.restore(dir)) }
    }

    @Test
    fun artworkEditsPreserveEveryKindAndArchiveBytesAcrossBackupAndRollback() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val csv = "name,url,username,password\nsite,https://example.test,alice,secret\n".toByteArray()
        val items = listOf(entry("Issuer", "OTP"),
            Entry(Entry.OTPType.NOTE, "note", "", "Note"),
            Entry.sshKey("public", "private", "", "Key"),
            com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(csv, "p.csv",
                com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL).single(),
            com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(csv, "p.csv",
                com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.ARCHIVE).single())
        fun artwork(item: Entry, name: String) = state.setThumbnail(item.getListId(), name) { proposed ->
            controller.save(state.key, proposed)
        }
        for (item in items) {
            assertTrue(editor.add(item))
            assertTrue(artwork(item, "Amazon"))
        }
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertTrue(reopened.entries.all { it.getThumbnailName() == "Amazon" })
        assertArrayEquals(csv, reopened.entries.first { it.isPasswordArchive() }.exportPasswordArchive())
        val backup = BackupCoordinator(controller, state).encryptedBackup(password)
        val restored = VaultJson.stringToEntries(EncryptedBackupCodec.open(password, backup))
        assertTrue(restored.all { it.getThumbnailName() == "Amazon" })
        assertArrayEquals(csv, restored.first { it.isPasswordArchive() }.exportPasswordArchive())
        assertEquals(5, state.entries().size)
        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            assertFalse(artwork(items[0], "GitHub"))
            assertEquals("Amazon", items[0].getThumbnailName())
            assertEquals(5, state.entries().size)
        } finally { assertTrue(BlockedVaultDirectory.restore(dir)) }
        assertEquals("Amazon",
            (controller.openVault(password) as VaultController.Session.Loaded).entries[0].getThumbnailName())
    }

    @Test
    fun editsPersistAndAreVisibleToANewController() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)

        assertTrue(editor.add(entry("Issuer A", "alice")))
        assertTrue(editor.add(entry("Issuer B", "bob")))
        assertTrue(editor.removeAt(0))
        assertEquals(1, state.entries().size)

        val reopened = VaultController(DesktopStorage.open(dir)).openVault(password)
                as VaultController.Session.Loaded
        assertEquals(1, reopened.entries.size)
        assertEquals("Issuer B", reopened.entries[0].getIssuer())
    }

    @Test
    fun editsPersistViaReplace() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val original = entry("Issuer A", "alice")
        assertTrue(editor.add(original))
        val replacement = entry("Issuer A", "alice-renamed")
        assertTrue(editor.replace(original, replacement))
        assertEquals("alice-renamed", state.entries().single().getLabel())
        val reopened = VaultController(DesktopStorage.open(dir)).openVault(password)
                as VaultController.Session.Loaded
        assertEquals("alice-renamed", reopened.entries.single().getLabel())
    }

    @Test
    fun encryptedBackupRoundTripsThroughTheSharedCodec() {
        val (_, controller, state) = harness()
        EntryEditor(controller, state).add(entry("Issuer", "label"))
        val coordinator = BackupCoordinator(controller, state)

        val blob = coordinator.encryptedBackup(password)
        // The default is a merge (Android's "Replace existing entries" switch starts off), so a
        // vault restored from its own backup gains nothing and keeps its entries.
        assertEquals(0, coordinator.restoreEncrypted(password, blob))
        assertEquals(1, state.entries().size)
        assertEquals(1, coordinator.restoreEncrypted(password, blob, replace = true))
        assertEquals(1, state.entries().size)
        assertEquals("Issuer", state.entries()[0].getIssuer())
    }

    @Test
    fun headerlessPre063BackupIsRejectedWithoutChangingTheVault() {
        val (dir, controller, state) = harness()
        assertTrue(EntryEditor(controller, state).add(entry("Existing", "alice")))
        val before = VaultJson.entriesToString(state.entries())
        val vaultFile = File(dir, Constants.FILENAME_DATABASE)
        val beforeBytes = vaultFile.readBytes()
        val document = VaultJson.entriesToString(listOf(entry("Old backup", "bob")))

        // This is a valid legacy SHA-256/AES-GCM frame, but its nonce starts with a plausible
        // current-format iteration count; rejecting it must not depend only on the header guard.
        val nonce = ByteBuffer.allocate(12).putInt(1_000).putLong(0x1020304050607080L).array()
        val key = SecretKeySpec(MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8)), "AES")
        val headerless = nonce + CryptoPrimitives.encrypt(key, IvParameterSpec(nonce),
            document.toByteArray(Charsets.UTF_8))
        assertEquals(1_000, EncryptedBackupHeader.parse(headerless).getIterations())
        try {
            BackupCoordinator(controller, state).restoreEncrypted(password, headerless)
            throw AssertionError("headerless backup accepted")
        } catch (expected: GeneralSecurityException) {
            // Authentication as a current-format backup must fail; there is no legacy fallback.
        }

        assertEquals(before, VaultJson.entriesToString(state.entries()))
        assertTrue("a failed restore rewrote the vault", beforeBytes.contentEquals(vaultFile.readBytes()))
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals(before, VaultJson.entriesToString(reopened.entries))
    }

    @Test
    fun sshKeyPairCanBeCopiedIndividuallyAndSurvivesBackup() {
        val (_, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val publicKey = "ssh-ed25519 example public\n"
        val privateKey = "-----BEGIN OPENSSH PRIVATE KEY-----\n" + "a".repeat(5000) + "\n-----END OPENSSH PRIVATE KEY-----\n"
        val entry = Entry.sshKey(publicKey, privateKey, "", "Server")
        assertTrue(editor.add(entry))
        assertTrue(editor.setDetailsVisible(entry, true))
        assertEquals(EntryEditor.TokenCopyResult.Unavailable, editor.copyToken(entry))
        assertEquals(publicKey, (editor.copySshKey(entry, false) as EntryEditor.TokenCopyResult.Copied).token)
        assertEquals(privateKey, (editor.copySshKey(entry, true) as EntryEditor.TokenCopyResult.Copied).token)
        val backup = BackupCoordinator(controller, state).encryptedBackup(password)
        val otherDir = Files.createTempDirectory("ssh-backup-").toFile()
        val other = VaultController(DesktopStorage.open(otherDir))
        val otherState = DesktopVaultState((other.createVault(password) as VaultController.Session.Loaded).key)
        assertEquals(1, BackupCoordinator(other, otherState).restoreEncrypted(password, backup))
        assertEquals(publicKey, otherState.entries().single().getSshKeys().publicKey)
        assertEquals(privateKey, otherState.entries().single().getSshKeys().privateKey)
    }

    @Test
    fun sshConnectionDetailsAreCopiedOnlyAfterARevealAndSurviveBackup() {
        val (_, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val connection = SshConnection.of("server.example", 2222, "alice", "s3cret")!!
        val entry = Entry.sshKey("ssh-ed25519 example public\n", "", "",
            "Server", connection)
        assertTrue(editor.add(entry))
        // The password is a secret: concealed cards refuse it, an explicit reveal allows it.
        assertEquals(EntryEditor.TokenCopyResult.Unavailable, editor.copySshPassword(entry))
        assertTrue(editor.setDetailsVisible(entry, true))
        assertEquals("s3cret", (editor.copySshPassword(entry) as EntryEditor.TokenCopyResult.Copied).token)
        // An entry without a stored password has nothing to copy.
        val keyOnly = Entry.sshKey("ssh-ed25519 other\n", "", "", "Other")
        assertTrue(editor.add(keyOnly))
        assertTrue(editor.setDetailsVisible(keyOnly, true))
        assertEquals(EntryEditor.TokenCopyResult.Unavailable, editor.copySshPassword(keyOnly))

        val backup = BackupCoordinator(controller, state).encryptedBackup(password)
        val otherDir = Files.createTempDirectory("ssh-connection-backup-").toFile()
        val other = VaultController(DesktopStorage.open(otherDir))
        val otherState = DesktopVaultState((other.createVault(password) as VaultController.Session.Loaded).key)
        assertEquals(2, BackupCoordinator(other, otherState).restoreEncrypted(password, backup))
        val restored = otherState.entries().first { it.getLabel() == "Server" }.getSshConnection()!!
        assertEquals("server.example", restored.host)
        assertEquals(2222, restored.port)
        assertEquals("alice", restored.username)
        assertEquals("s3cret", restored.password)
        assertEquals("alice@server.example:2222", restored.summary())
        val plain = otherState.entries().first { it.getLabel() == "Other" }
        assertEquals(null, plain.getSshConnection())
    }

    @Test
    fun sshKeyCopyRejectsMissingFieldsAndFailedPersistence() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val entry = Entry.sshKey("public", "", "", "Server")
        assertTrue(editor.add(entry))
        assertTrue(editor.setDetailsVisible(entry, true))
        assertEquals(EntryEditor.TokenCopyResult.Unavailable, editor.copySshKey(entry, true))
        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            assertEquals(EntryEditor.TokenCopyResult.PersistenceFailed, editor.copySshKey(entry, false))
        } finally {
            assertTrue(BlockedVaultDirectory.restore(dir))
        }
    }

    @Test
    fun failedNoteEditsDoNotMutateTheLiveOrSavedVault() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val original = Entry(Entry.OTPType.NOTE, "original", "", "Recovery")
        assertTrue(editor.add(original))
        val replacement = Entry(Entry.OTPType.NOTE, "replacement", "", "Recovery")
        val added = Entry(Entry.OTPType.NOTE, "another", "", "Other")
        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            assertFalse(editor.add(added))
            assertFalse(editor.replace(original, replacement))
            assertFalse(editor.removeAt(0))
            assertEquals(1, state.entries().size)
            assertEquals("original", state.entries().single().getNote())
        } finally {
            assertTrue(BlockedVaultDirectory.restore(dir))
        }
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals("original", reopened.entries.single().getNote())
    }

    @Test
    fun notePersistsCopiesAndRestoresThroughPortableBackup() {
        val (_, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val note = Entry(Entry.OTPType.NOTE, "private key\nwith spaces 🔐", "", "Recovery")
        assertTrue(editor.add(note))
        assertTrue(editor.setDetailsVisible(note, true))
        val copied = editor.copyToken(note) as EntryEditor.TokenCopyResult.Copied
        assertEquals("private key\nwith spaces 🔐", copied.token)
        val backup = BackupCoordinator(controller, state).encryptedBackup(password)
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals(note.getNote(), reopened.entries.single().getNote())
        val otherDir = Files.createTempDirectory("note-backup-").toFile()
        val other = VaultController(DesktopStorage.open(otherDir))
        val otherState = DesktopVaultState((other.createVault(password) as VaultController.Session.Loaded).key)
        assertEquals(1, BackupCoordinator(other, otherState).restoreEncrypted(password, backup))
        assertEquals(note.getNote(), otherState.entries().single().getNote())
    }

    @Test
    fun encryptedBackupPreservesAllEntryTypesAndMetadata() {
        val (_, controller, state) = harness()
        val document = """[
          {"secret":"JBSWY3DPEHPK3PXP","issuer":"Équipe","label":"alice","type":"TOTP","digits":8,"algorithm":"SHA512","period":60,"last_used":1234,"used_frequency":9,"tags":["work","東京"]},
          {"secret":"JBSWY3DPEHPK3PXP","issuer":"Counter","label":"bob","type":"HOTP","digits":6,"algorithm":"SHA256","counter":42,"tags":[]},
          {"secret":"JBSWY3DPEHPK3PXP","issuer":"Steam","label":"carol","type":"STEAM","digits":5,"period":45,"tags":[]},
          {"secret":"JBSWY3DPEHPK3PXP","issuer":"Mobile","label":"dave","type":"MOTP","digits":6,"pin":"1234","tags":["private"]}
        ]"""
        val expectedMotpSecret = VaultJson.stringToEntries(document)[3].getSecret()!!
        val coordinator = BackupCoordinator(controller, state)
        assertEquals(4, coordinator.restoreEncrypted(password, EncryptedBackupCodec.seal(password, document)))
        val exported = coordinator.encryptedBackup(password)
        val imported = VaultJson.stringToEntries(EncryptedBackupCodec.open(password, exported))
        val reopened = (controller.openVault(password) as VaultController.Session.Loaded).entries
        for (entries in listOf(imported, reopened)) {
            assertEquals(4, entries.size)
            assertEquals("Équipe", entries[0].getIssuer())
            assertEquals(60, entries[0].getPeriod())
            assertEquals(TokenCalculator.HashAlgorithm.SHA512, entries[0].getAlgorithm())
            assertEquals(1234L, entries[0].getLastUsed())
            assertEquals(9L, entries[0].getUsedFrequency())
            assertEquals(false,entries[0].toJSON().has("tags"))
            assertEquals(Entry.OTPType.HOTP, entries[1].getType())
            assertEquals(42L, entries[1].getCounter())
            assertEquals(Entry.OTPType.STEAM, entries[2].getType())
            assertEquals(45, entries[2].getPeriod())
            assertEquals(Entry.OTPType.MOTP, entries[3].getType())
            assertEquals("1234", entries[3].getPin())
            assertTrue(entries[3].getSecret()!!.contentEquals(expectedMotpSecret))
        }
    }

    @Test
    fun failedRestorePreservesTheCurrentVault() {
        val (dir, controller, state) = harness()
        assertTrue(EntryEditor(controller, state).add(entry("Existing", "alice")))
        val coordinator = BackupCoordinator(controller, state)
        val document = VaultJson.entriesToString(listOf(entry("Imported", "bob")))
        val encrypted = EncryptedBackupCodec.seal(password, document)
        val before = VaultJson.entriesToString(state.entries())

        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            for (restore in listOf<() -> Unit>(
                    { coordinator.restoreEncrypted(password, encrypted) })) {
                try {
                    restore()
                    throw AssertionError("restore unexpectedly succeeded")
                } catch (expected: IllegalStateException) {
                    assertEquals(before, VaultJson.entriesToString(state.entries()))
                }
            }
        } finally {
            assertTrue(BlockedVaultDirectory.restore(dir))
        }
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals(before, VaultJson.entriesToString(reopened.entries))
    }

    @Test
    fun emptyOrInvalidBackupDoesNotReplaceTheCurrentVault() {
        val (_, controller, state) = harness()
        assertTrue(EntryEditor(controller, state).add(entry("Existing", "alice")))
        val coordinator = BackupCoordinator(controller, state)
        val before = VaultJson.entriesToString(state.entries())
        for (document in listOf("[]", "not json")) {
            try {
                coordinator.restoreEncrypted(password, EncryptedBackupCodec.seal(password, document))
                throw AssertionError("invalid backup accepted")
            } catch (expected: RuntimeException) {
                assertEquals(before, VaultJson.entriesToString(state.entries()))
            }
        }
    }

    @Test
    fun duplicateAccountIdentitiesAreRejectedWithoutLosingEitherVault() {
        val (_, controller, state) = harness()
        assertTrue(EntryEditor(controller, state).add(entry("Existing", "alice")))
        val before = VaultJson.entriesToString(state.entries())
        val first = entry("Duplicate", "bob")
        val second = entry("Duplicate", "bob")
        first.setUsedFrequency(1)
        second.setUsedFrequency(2)
        val backup = EncryptedBackupCodec.seal(password, VaultJson.entriesToString(listOf(first, second)))
        try {
            BackupCoordinator(controller, state).restoreEncrypted(password, backup)
            throw AssertionError("duplicate accounts accepted")
        } catch (expected: IllegalArgumentException) {
            assertEquals("Backup contains duplicate accounts", expected.message)
        }
        assertEquals(before, VaultJson.entriesToString(state.entries()))
        val reopened = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals(before, VaultJson.entriesToString(reopened.entries))
    }


    @Test
    fun qrImportAddsAnOtpauthEntryAndPersistsIt() {
        val (dir, controller, state) = harness()
        val uri = "otpauth://totp/Example:carol?secret=JBSWY3DPEHPK3PXP&issuer=Example"
        val coordinator = BackupCoordinator(
            controller, state,
            qrDecoder = FixedQrDecoder(uri))

        val result = coordinator.importQrImage(ByteArray(8))
        assertTrue(result is BackupCoordinator.ImportResult.Imported)
        assertEquals(1, (result as BackupCoordinator.ImportResult.Imported).count)

        val reopened = VaultController(DesktopStorage.open(dir)).openVault(password)
                as VaultController.Session.Loaded
        assertEquals(1, reopened.entries.size)
        assertEquals("Example", reopened.entries[0].getIssuer())
    }

    @Test
    fun unreadableQrContentIsNotAnImport() {
        val (_, controller, state) = harness()
        val coordinator = BackupCoordinator(
            controller, state,
            qrDecoder = FixedQrDecoder(null))

        assertEquals(BackupCoordinator.ImportResult.NotRecognized,
            coordinator.importQrImage(ByteArray(8)))
        assertEquals(0, state.entries().size)
    }

    @Test
    fun exactDuplicateIsRejectedAndDuplicateIssuerHonorsThePolicy() {
        val (_, controller, state) = harness()
        val uri = "otpauth://totp/Example:carol?secret=JBSWY3DPEHPK3PXP&issuer=Example"
        val rejecting = BackupCoordinator(controller, state,
            qrDecoder = FixedQrDecoder(uri),
            duplicateIssuerPolicy = BackupCoordinator.DuplicateIssuerPolicy { false })

        assertTrue(rejecting.importQrImage(ByteArray(8)) is BackupCoordinator.ImportResult.Imported)
        // The issuer check runs first (Android parity): even an identical entry is an
        // unconfirmed duplicate issuer under the rejecting policy.
        assertTrue(rejecting.importQrImage(ByteArray(8))
            is BackupCoordinator.ImportResult.DuplicateIssuerRejected)

        // An allowing policy reaches the equality check, where the identical entry is a duplicate.
        val allowingSameUri = BackupCoordinator(controller, state,
            qrDecoder = FixedQrDecoder(uri),
            duplicateIssuerPolicy = BackupCoordinator.DuplicateIssuerPolicy { true })
        assertEquals(BackupCoordinator.ImportResult.DuplicateEntry,
            allowingSameUri.importQrImage(ByteArray(8)))

        // A different account under an existing issuer is blocked by the rejecting policy.
        val other = "otpauth://totp/Example:dave?secret=JBSWY3DPK5XXE3DE&issuer=Example"
        val otherCoordinator = BackupCoordinator(controller, state,
            qrDecoder = FixedQrDecoder(other),
            duplicateIssuerPolicy = BackupCoordinator.DuplicateIssuerPolicy { false })
        val blocked = otherCoordinator.importQrImage(ByteArray(8))
        assertTrue(blocked is BackupCoordinator.ImportResult.DuplicateIssuerRejected)
        assertEquals("Example",
            (blocked as BackupCoordinator.ImportResult.DuplicateIssuerRejected).issuer)
        assertEquals(1, state.entries().size)

        // The allowing policy imports the second account under the same issuer.
        val allowing = BackupCoordinator(controller, state,
            qrDecoder = FixedQrDecoder(other),
            duplicateIssuerPolicy = BackupCoordinator.DuplicateIssuerPolicy { true })
        val result = allowing.importQrImage(ByteArray(8))
        assertEquals(1, (result as BackupCoordinator.ImportResult.Imported).count)
        assertEquals(2, state.entries().size)
    }

    @Test
    fun failedVaultWriteRollsTheInMemoryImportBack() {
        val (dir, controller, state) = harness()
        val uri = "otpauth://totp/Example:carol?secret=JBSWY3DPEHPK3PXP&issuer=Example"
        val coordinator = BackupCoordinator(controller, state,
            qrDecoder = FixedQrDecoder(uri))

        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            assertEquals(BackupCoordinator.ImportResult.PersistenceFailed,
                coordinator.importQrImage(ByteArray(8)))
            // The rolled-back in-memory state must not diverge from the untouched vault.
            assertEquals(0, state.entries().size)
        } finally {
            assertTrue(BlockedVaultDirectory.restore(dir))
        }
    }

    @Test
    fun multiPartMigrationIsBufferedAndOnlyCommittedWhenComplete() {
        val (_, controller, state) = harness()
        val partZero = MigrationFixture.migrationUri(0, "first")
        val partOne = MigrationFixture.migrationUri(1, "second")
        val stray = "otpauth://totp/Example:stray?secret=JBSWY3DPEHPK3PXP&issuer=Example"
        val decoder = ScriptedQrDecoder(listOf(partZero, stray, partOne))
        val coordinator = BackupCoordinator(controller, state,
            qrDecoder = decoder,
            duplicateIssuerPolicy = BackupCoordinator.DuplicateIssuerPolicy { true })

        val first = coordinator.importQrImage(ByteArray(8))
        assertTrue(first is BackupCoordinator.ImportResult.MigrationPart)
        assertEquals(1, (first as BackupCoordinator.ImportResult.MigrationPart).received)
        assertEquals(2, first.expected)
        assertEquals(0, state.entries().size) // nothing committed for a partial batch

        // A non-migration QR cannot join an open batch (Android parity).
        assertEquals(
            BackupCoordinator.ImportResult.MigrationRejection.EXPECTED_MIGRATION,
            (coordinator.importQrImage(ByteArray(8))
                as BackupCoordinator.ImportResult.MigrationRejected).why)

        val done = coordinator.importQrImage(ByteArray(8))
        assertEquals(2, (done as BackupCoordinator.ImportResult.Imported).count)
        assertEquals(listOf("first", "second"), state.entries().map { it.getLabel() })
    }

    @Test
    fun duplicateMigrationPartIsRejectedAndCancellationCommitsNothing() {
        val (_, controller, state) = harness()
        val decoder = ScriptedQrDecoder(listOf(MigrationFixture.migrationUri(0, "first"), MigrationFixture.migrationUri(0, "again")))
        val coordinator = BackupCoordinator(controller, state,
            qrDecoder = decoder)

        assertTrue(coordinator.importQrImage(ByteArray(8)) is BackupCoordinator.ImportResult.MigrationPart)
        val rejected = coordinator.importQrImage(ByteArray(8))
        assertEquals(
            BackupCoordinator.ImportResult.MigrationRejection.DUPLICATE_PART,
            (rejected as BackupCoordinator.ImportResult.MigrationRejected).why)

        coordinator.cancelMigrationImport()
        assertFalse(coordinator.migrationInProgress())
        assertEquals(0, state.entries().size)
    }

    /** Returns fixed decoded text once per image, like scanning successive image files. */
    private class ScriptedQrDecoder(texts: List<String>) : QrImageDecoder {
        private val queue = ArrayDeque(texts)
        override fun decode(imageBytes: ByteArray): String? = queue.removeFirstOrNull()
    }

    @Test
    fun copyTokenReturnsItAndPersistsUsageMetadata() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val totp = entry("Issuer C", "carol")
        assertTrue(editor.add(totp))
        assertTrue(editor.setDetailsVisible(totp, true))
        totp.updateOTP(true)
        val token = totp.getCurrentOTP()!!

        val result = editor.copyToken(totp)
        assertTrue(result is EntryEditor.TokenCopyResult.Copied)
        assertEquals(token, (result as EntryEditor.TokenCopyResult.Copied).token)
        assertTrue(totp.getLastUsed() > 0)
        assertEquals(1L, totp.getUsedFrequency())

        val reopened = VaultController(DesktopStorage.open(dir)).openVault(password)
                as VaultController.Session.Loaded
        val stored = reopened.entries.single()
        assertEquals(1L, stored.getUsedFrequency())
        assertTrue(stored.getLastUsed() > 0)
    }

    @Test
    fun copyTokenWithoutACachedTokenIsUnavailable() {
        val (_, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val fresh = entry("Issuer D", "dave")
        assertTrue(editor.add(fresh))
        assertTrue(editor.setDetailsVisible(fresh, true))
        // Never ticked: no cached token yet, and the frequency must not be touched.
        assertEquals(null, fresh.getCurrentOTP())
        assertTrue(editor.copyToken(fresh) is EntryEditor.TokenCopyResult.Unavailable)
        assertEquals(0L, fresh.getUsedFrequency())
    }

    @Test
    fun copyTokenRejectsTheMotpNoPinPlaceholder() {
        val (_, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val motp = Entry(Entry.OTPType.MOTP, "0001020304050607", "Example", "alice")
        assertTrue(editor.add(motp))
        assertTrue(editor.setDetailsVisible(motp, true))
        motp.updateOTP(true)
        assertEquals("PINREQ", motp.getCurrentOTP())
        assertTrue(editor.copyToken(motp) is EntryEditor.TokenCopyResult.Unavailable)
    }

    @Test
    fun copyTokenReportsPersistenceFailureAndHandsBackNoToken() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val totp = entry("Issuer E", "erin")
        assertTrue(editor.add(totp))
        assertTrue(editor.setDetailsVisible(totp, true))
        totp.updateOTP(true)

        assertTrue(BlockedVaultDirectory.block(dir))
        try {
            assertTrue(editor.copyToken(totp) is EntryEditor.TokenCopyResult.PersistenceFailed)
        } finally {
            assertTrue(BlockedVaultDirectory.restore(dir))
        }
    }

    @Test
    fun hotpCounterAdvanceRecomputesAndPersists() {
        val (dir, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val hotp = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 4L, 6,
            "Issuer F", "frank", TokenCalculator.HashAlgorithm.SHA1)
        assertTrue(editor.add(hotp))
        assertTrue(editor.setDetailsVisible(hotp, true))
        hotp.updateOTP(false)
        val first = hotp.getCurrentOTP()
        assertEquals(4L, hotp.getCounter())

        assertTrue(editor.advanceHotp(hotp))
        assertEquals(5L, hotp.getCounter())
        assertTrue(first != hotp.getCurrentOTP())

        val reopened = VaultController(DesktopStorage.open(dir)).openVault(password)
                as VaultController.Session.Loaded
        assertEquals(5L, reopened.entries.single().getCounter())
    }

    @Test
    fun hotpAdvanceRejectsNonHotpEntriesAndTheCounterCeiling() {
        val (_, controller, state) = harness()
        val editor = EntryEditor(controller, state)
        val totp = entry("Issuer G", "gina")
        assertTrue(editor.add(totp))
        assertTrue(editor.setDetailsVisible(totp, true))
        assertFalse(editor.advanceHotp(totp))

        val maxed = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", Long.MAX_VALUE - 1, 6,
            "Issuer H", "hank", TokenCalculator.HashAlgorithm.SHA1)
        assertTrue(editor.add(maxed))
        assertTrue(editor.setDetailsVisible(maxed, true))
        assertFalse(editor.advanceHotp(maxed))
        assertEquals(Long.MAX_VALUE - 1, maxed.getCounter())
    }

    @Test
    fun swingCounterFailureRollsBackBeforeRetry() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            val hotp = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 4L, 6,
                "Bank", "alice", TokenCalculator.HashAlgorithm.SHA1)
            assertTrue(editor.add(hotp))
            // Swing's privacy gate is preserved, unlike the mutation handler used by Compose.
            assertFalse(editor.advanceHotp(hotp))
            assertTrue(editor.setDetailsVisible(hotp, true))
            hotp.updateOTP(false)
            val oldToken = hotp.getCurrentOTP()
            assertTrue(BlockedVaultDirectory.block(dir))
            try {
                assertFalse(editor.advanceHotp(hotp))
                assertEquals(4L, hotp.getCounter())
                assertEquals(oldToken, hotp.getCurrentOTP())
            } finally { assertTrue(BlockedVaultDirectory.restore(dir)) }
            val beforeRetry = controller.openVault(password) as VaultController.Session.Loaded
            assertEquals(4L, beforeRetry.entries.single().getCounter())
            assertTrue(editor.advanceHotp(hotp))
            val afterRetry = controller.openVault(password) as VaultController.Session.Loaded
            assertEquals(5L, afterRetry.entries.single().getCounter())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun swingDeletionPreservesTheEntryOnFailureAndResolvesTheConfirmedObject() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            val first = entry("Zebra", "alice")
            val second = entry("Alpha", "bob")
            assertTrue(editor.add(first))
            assertTrue(editor.add(second))
            assertTrue(BlockedVaultDirectory.block(dir))
            try {
                assertFalse(editor.remove(second))
                assertEquals(2, state.entries().size)
                assertEquals("Alpha", second.getIssuer())
            } finally { assertTrue(BlockedVaultDirectory.restore(dir)) }
            state.ui().search("alice")
            assertTrue(editor.remove(second))
            assertFalse(editor.remove(second))
            val reopened = controller.openVault(password) as VaultController.Session.Loaded
            assertEquals(listOf("Zebra"), reopened.entries.map { it.getIssuer() })
            assertEquals(listOf(first), state.entries())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun swingMutationsRejectDetachedObjectsEvenWithACollidingId() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            val live = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 4L, 6,
                "Bank", "alice", TokenCalculator.HashAlgorithm.SHA1)
            assertTrue(editor.add(live))
            val detached = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 4L, 6,
                "Bank", "alice", TokenCalculator.HashAlgorithm.SHA1)
            detached.setListId(live.getListId())
            detached.setDetailsVisible(true)
            assertFalse(editor.advanceHotp(detached))
            assertFalse(editor.remove(detached))
            assertEquals(4L, live.getCounter())
            assertEquals(1, state.entries().size)
            state.lock()
            assertFalse(editor.advanceHotp(live))
            assertFalse(editor.remove(live))
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun addingAndImportingStopAtTheSameEntryCeilingAsAndroid() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            // Fill the vault to the shared ceiling. Bulk-load the entries directly so the test
            // does not pay for two thousand vault writes.
            val loaded = ArrayList<Entry>()
            for (index in 0 until com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_ENTRIES) {
                loaded.add(entry("Issuer $index", "label $index"))
            }
            assertTrue(controller.save(state.key, loaded))
            state.load(loaded)
            assertEquals(com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_ENTRIES,
                state.entries().size)

            // One more manual entry is refused, and the vault keeps its size.
            val extra = entry("Overflow", "overflow")
            assertFalse(editor.add(extra))
            extra.destroy()
            assertEquals(com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_ENTRIES,
                state.entries().size)

            // An import that would exceed the ceiling is rejected as a whole, not truncated.
            val batch = arrayListOf(entry("Batch", "one"), entry("Batch", "two"))
            assertEquals(null, editor.importEntries(batch))
            assertEquals(com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_ENTRIES,
                state.entries().size)
            // Nothing from the rejected batch was published, so it owns (and wipes) its entries.
            assertEquals(0, batch.count { candidate -> state.entries().any { it === candidate } })
        } finally {
            state.entries().forEach { it.destroy() }
            dir.deleteRecursively()
        }
    }

    @Test
    fun anImportIsStampedAsJustUsedLikeAndroid() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            val before = System.currentTimeMillis()
            val incoming = arrayListOf(entry("New", "one"))
            assertEquals(1, editor.importEntries(incoming))
            val imported = state.entries().single()
            // Android sets last-used for an imported entry so a "last used" list leads with it.
            assertTrue(imported.getLastUsed() >= before)
            assertTrue(imported.getLastUsed() <= System.currentTimeMillis())
            assertEquals("one", state.ui().rows().get(0).getLabel())
        } finally {
            state.entries().forEach { it.destroy() }
            dir.deleteRecursively()
        }
    }

    @Test
    fun theManualOrderIsPersistedAndRefusedDuringSearch() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            val zeta = entry("Zeta", "charlie")
            val alpha = entry("Alpha", "bob")
            assertTrue(editor.add(zeta))
            assertTrue(editor.add(alpha))
            state.ui().category(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
            assertEquals(listOf("charlie", "bob"),
                (0 until state.ui().rows().size()).map { state.ui().rows().get(it).getLabel() })

            assertTrue(editor.move(0, 1))
            assertEquals(listOf("bob", "charlie"),
                (0 until state.ui().rows().size()).map { state.ui().rows().get(it).getLabel() })

            // The swap reached the vault, so it survives an unlock.
            val reopened = controller.openVault(password) as VaultController.Session.Loaded
            assertEquals(listOf("bob", "charlie"), reopened.entries.map { it.getLabel() })

            // A filtered view refuses the move and writes nothing. Establish the filter explicitly;
            // opening a second session does not change the active state's presentation.
            state.ui().search("bob")
            assertFalse(state.ui().rows().canDrag())
            assertFalse(editor.move(0, 1))
            val afterRejectedMove = controller.openVault(password) as VaultController.Session.Loaded
            assertEquals(listOf("bob", "charlie"), afterRejectedMove.entries.map { it.getLabel() })
            state.ui().search("")
            assertTrue(state.ui().rows().canDrag())
        } finally { state.entries().forEach { it.destroy() }; dir.deleteRecursively() }
    }

    @Test
    fun aMergeKeepsCurrentEntriesAndPutsTheBackupsEntriesFirst() {
        val (dir, controller, state) = harness()
        try {
            val editor = EntryEditor(controller, state)
            val existing = entry("Existing", "alice").apply { setLastUsed(1_234L); setUsedFrequency(9) }
            assertTrue(editor.add(existing))
            val document = VaultJson.entriesToString(listOf(
                entry("Existing", "alice"),     // already in the vault: must not duplicate
                entry("New", "bob")))
            val backup = EncryptedBackupCodec.seal(password, document)

            // Merging (the default) adds only the new entry, first, and keeps the existing one's
            // metadata, as Android's merge branch does.
            assertEquals(1, BackupCoordinator(controller, state).restoreEncrypted(password, backup))
            assertEquals(listOf("bob", "alice"), state.entries().map { it.getLabel() })
            val kept = state.entries().first { it.getLabel() == "alice" }
            assertEquals(1_234L, kept.getLastUsed())
            assertEquals(9L, kept.getUsedFrequency())
            val reopened = controller.openVault(password) as VaultController.Session.Loaded
            assertEquals(2, reopened.entries.size)

            // A replace installs the document as-is and zeroizes the entry it dropped.
            assertEquals(2, BackupCoordinator(controller, state)
                .restoreEncrypted(password, backup, replace = true))
            assertEquals(listOf("alice", "bob"), state.entries().map { it.getLabel() })
        } finally { state.entries().forEach { it.destroy() }; dir.deleteRecursively() }
    }

}
