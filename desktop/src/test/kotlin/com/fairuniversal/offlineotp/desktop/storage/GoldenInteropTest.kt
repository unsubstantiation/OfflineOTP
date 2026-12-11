/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Cross-platform interop vectors. The checked-in golden blobs were produced from the shared core
 * codecs with fixed salts/nonces/iterations (see golden/README.md); the SHA-256 pins make any
 * silent format change fail loudly. The same bytes must open through the desktop storage stack,
 * the encrypted-backup codec.
 */
package com.fairuniversal.offlineotp.desktop.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.desktop.control.BackupCoordinator
import com.fairuniversal.offlineotp.desktop.control.DesktopVaultState
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.desktop.control.VaultController
import com.fairuniversal.offlineotp.domain.EntryDocumentCodec
import com.fairuniversal.offlineotp.domain.EntryValue
import com.fairuniversal.offlineotp.domain.EntryObject
import com.fairuniversal.offlineotp.domain.EntryArray
import com.fairuniversal.offlineotp.domain.EntryBoolean
import com.fairuniversal.offlineotp.domain.EntryText
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.MessageDigest

class GoldenInteropTest {

    private val password = "golden-interop-password"

    private val expectedHashes = mapOf(
        "secrets.dat" to "f2d570403c9644864a316bff851bf578029fb1b4b834b5f6ef5eba7820fba556",
        "vault.properties" to "14f37ba98dfae0f07b8cbc317ec3d4ab4b667e5f7f43462aabc054fbd943e0ac",
        "otp_accounts.json.aes" to "a2451ff086486ff3cb0e82ae9d19d55c10de6943924ffab13143273a432d760f",
        "argon2id-secrets.dat" to "2869d0debe4f8dd686695572f6eb11bbde2e3c3cc22fc7ed564294d2e2cbd437",
        "argon2id-vault.properties" to "b93abf2e7323af5dd32cbf22936075589b58fbc76371cb28a84879c4bc8f9a39",
        "argon2id-otp_accounts.json.aes" to "834abc43d097ed344a17e572d1f3a7bb11e5e84cdf7976efa4fbcb5cc6fffd5b",
        "desktop-export.json.aes" to "44ed6234519c772056ad314fb454415cb216b03431ccea25b34a88ff2751cbc9",
        "desktop-note-export.json.aes" to "8f0491db28888e5a5f729be396db6b6e16336f24a42ba05185fe44c3d27e25cc",
        "desktop-privacy-export.json.aes" to "62505c92f5ebfff957488bdf6cb5bbbc7f1054ca90ba5229c7cd74ad95971c2b",
        "desktop-ssh-export.json.aes" to "d1255eb6552e004a4b1e0f7fa28eb38ea2e8f1450ad57614b48dd7317bdc97ee",
        "expected-vault.json" to "33cb8250edad6d9a14443b47432647c479cd693300df88143b323b210b541db3"
    )

    @Test
    fun goldenBlobsAreByteStable() {
        for ((name, expectedHash) in expectedHashes) {
            assertEquals("golden blob changed: $name", expectedHash, sha256(resource(name)))
        }
    }

    @Test
    fun desktopPrivacyExportRestoresMixedVisibilityChoices() {
        val json = EncryptedBackupCodec.open(password, resource("desktop-privacy-export.json.aes"))
        val entries = VaultJson.stringToEntries(json)
        assertEquals(listOf(true, false, false, true), entries.map { it.areDetailsVisible() })
        assertEquals(listOf(Entry.OTPType.TOTP, Entry.OTPType.HOTP, Entry.OTPType.NOTE, Entry.OTPType.SSH_KEY),
            entries.map { it.getType() })
    }

    @Test
    fun goldenVaultOpensThroughTheDesktopStorageStack() {
        val dir = Files.createTempDirectory("offlineotp-golden-").toFile()
        File(dir, Constants.FILENAME_DATABASE).writeBytes(resource("secrets.dat"))
        File(dir, DesktopStorage.SETTINGS_FILE).writeBytes(resource("vault.properties"))

        val controller = VaultController(DesktopStorage.open(dir))
        val session = controller.openVault(password)
        val loaded = session as VaultController.Session.Loaded
        assertEquals(2, loaded.entries.size)

        val first = loaded.entries[0]
        assertEquals(Entry.OTPType.TOTP, first.getType())
        assertEquals("Golden Issuer", first.getIssuer())
        assertEquals("alice@example.com", first.getLabel())
        assertEquals(6, first.getDigits())
        assertEquals(30, first.getPeriod())

        val second = loaded.entries[1]
        assertEquals(Entry.OTPType.HOTP, second.getType())
        assertEquals("Counter Service", second.getIssuer())
        assertEquals("bob@example.com", second.getLabel())
        assertEquals(8, second.getDigits())
        assertEquals(9L, second.getCounter())

        // The vault file keeps the documented nonce-prefixed GCM framing.
        val blob = resource("secrets.dat")
        for (index in 0 until Constants.ENCRYPTION_IV_LENGTH) {
            assertEquals((0x10 + index).toByte(), blob[index])
        }

        val denied = controller.openVault("$password-wrong")
        assertEquals(VaultController.Failure.AUTHENTICATION_FAILED,
            (denied as VaultController.Session.Error).failure)
    }

    @Test
    fun argon2idGoldenVaultAndBackupOpenThroughTheDesktopStack() {
        val expected = String(resource("expected-vault.json"), Charsets.UTF_8)

        val dir = Files.createTempDirectory("offlineotp-argon2id-golden-").toFile()
        File(dir, Constants.FILENAME_DATABASE).writeBytes(resource("argon2id-secrets.dat"))
        File(dir, DesktopStorage.SETTINGS_FILE).writeBytes(resource("argon2id-vault.properties"))

        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.openVault(password) as VaultController.Session.Loaded
        assertEquals(2, loaded.entries.size)
        assertDocumentEquals(expected, VaultJson.entriesToString(loaded.entries))

        val denied = controller.openVault("$password-wrong")
        assertEquals(VaultController.Failure.AUTHENTICATION_FAILED,
            (denied as VaultController.Session.Error).failure)

        val argonBackup = resource("argon2id-otp_accounts.json.aes")
        val header = com.fairuniversal.offlineotp.Utilities.EncryptedBackupHeader.parse(argonBackup)
        assertTrue(header.isArgon2id())
        assertEquals(Constants.ARGON2_MEMORY_KIB, header.getMemoryKiB())
        assertEquals(Constants.ARGON2_ITERATIONS, header.getIterations())
        assertEquals(Constants.ARGON2_PARALLELISM, header.getParallelism())
        assertEquals(expected, EncryptedBackupCodec.open(password, argonBackup))
    }

    @Test
    fun goldenBackupBlobsOpenInTheCurrentFormat() {
        val expected = String(resource("expected-vault.json"), Charsets.UTF_8)

        val current = resource("otp_accounts.json.aes")
        // Framing: 4-byte big-endian iteration count, then the 12-byte salt.
        assertEquals(Constants.PBKDF2_MIN_BACKUP_ITERATIONS, ByteBuffer.wrap(current).getInt(0))
        assertEquals(expected, EncryptedBackupCodec.open(password, current))

        try {
            EncryptedBackupCodec.open("$password-wrong", current)
            throw AssertionError("wrong backup password accepted")
        } catch (expectedError: java.security.GeneralSecurityException) {
            // GCM tag verification must fail.
        }
        assertTrue(expected.contains("Golden Issuer"))
    }

    @Test
    fun desktopRestoresSharedBackupsAndExportsTheSameDocument() {
        val expected = String(resource("expected-vault.json"), Charsets.UTF_8)
        for (name in listOf("otp_accounts.json.aes", "desktop-export.json.aes")) {
            val dir = Files.createTempDirectory("offlineotp-backup-interop-").toFile()
            val controller = VaultController(DesktopStorage.open(dir))
            val loaded = controller.createVault(password) as VaultController.Session.Loaded
            val state = DesktopVaultState(loaded.key)
            val coordinator = BackupCoordinator(controller, state)
            assertEquals(2, coordinator.restoreEncrypted(password, resource(name)))
            // Decrypting the golden blob is byte-identical to the pinned document, but the restore
            // adopts its entries visible (the shared rule for everything a restore installs), so a
            // re-serialized vault or backup carries details_visible:true for both entries.
            val adopted = adoptedVisible(expected)
            assertDocumentEquals(adopted, VaultJson.entriesToString(state.entries()))
            val reopened = controller.openVault(password) as VaultController.Session.Loaded
            assertDocumentEquals(adopted, VaultJson.entriesToString(reopened.entries))
            // Android's backup task reads the same codec and VaultJson document.
            val desktopBackup = coordinator.encryptedBackup(password)
            assertDocumentEquals(adopted, EncryptedBackupCodec.open(password, desktopBackup))
        }
    }

    @Test
    fun desktopSshExportPreservesBothKeyFieldsAndOtpAccounts() {
        val document = EncryptedBackupCodec.open(password, resource("desktop-ssh-export.json.aes"))
        val entries = VaultJson.stringToEntries(document)
        assertEquals(3, entries.size)
        assertEquals(Entry.OTPType.SSH_KEY, entries[2].getType())
        assertEquals("ssh-ed25519 example test@example\n", entries[2].getSshKeys().publicKey)
        assertEquals("-----BEGIN OPENSSH PRIVATE KEY-----\n" + "X".repeat(5000) +
            "\n-----END OPENSSH PRIVATE KEY-----\n", entries[2].getSshKeys().privateKey)
    }

    @Test
    fun desktopNoteExportPreservesNotesAndOtpAccounts() {
        val document = EncryptedBackupCodec.open(password, resource("desktop-note-export.json.aes"))
        val entries = VaultJson.stringToEntries(document)
        assertEquals(3, entries.size)
        assertEquals(Entry.OTPType.TOTP, entries[0].getType())
        assertEquals(Entry.OTPType.HOTP, entries[1].getType())
        assertEquals(Entry.OTPType.NOTE, entries[2].getType())
        assertEquals("recovery key\nspaces 🔐", entries[2].getNote())
        assertEquals(listOf("private"), entries[2].getTags())
    }

    @Test
    fun documentComparisonIgnoresOnlyObjectKeyOrder() {
        val expected = resource("expected-vault.json").toString(Charsets.UTF_8)
        val document = requireNotNull(EntryDocumentCodec().decode(expected).document)
        val reordered = try {
            EntryArray(document.entries.map { EntryObject(it.fields().entries.reversed().associate { it.toPair() }) }).json()
        } finally { document.destroy() }
        assertTrue(expected != reordered)
        assertDocumentEquals(expected, reordered)
        // Fields, array order, JSON types and values must still match, including unknown fields.
        for (changed in listOf(
            expected.replace("Golden Issuer", "Different Issuer"),
            expected.replace("\"counter\":9", "\"counter\":10"),
            expected.replace("\"tags\":[]", "\"tags\":[\"changed\"]"),
            expected.replace("\"issuer\":\"Golden Issuer\",", ""),
            expected.replace("\"tags\":[]", "\"tags\":[],\"future\":true")
        )) {
            org.junit.Assert.assertThrows(AssertionError::class.java) { assertDocumentEquals(expected, changed) }
        }
        org.junit.Assert.assertThrows(AssertionError::class.java) {
            assertDocumentEquals(expected, expected.replace("\"counter\":9", "\"counter\":\"9\""))
        }
        val reversed = requireNotNull(EntryDocumentCodec().decode(expected).document)
        try {
            org.junit.Assert.assertThrows(AssertionError::class.java) {
                assertDocumentEquals(expected, EntryArray(reversed.entries.reversed().map { EntryObject(it.fields()) }).json())
            }
        } finally { reversed.destroy() }
    }

    /** Same document with every entry adopted visible — what a restore persists and re-exports. */
    private fun adoptedVisible(text: String): String {
        val document = requireNotNull(EntryDocumentCodec().decode(text).document) { "Invalid entry document" }
        return try {
            EntryArray(document.entries.map { record ->
                EntryObject(LinkedHashMap(record.fields()).apply { put("details_visible", EntryBoolean(true)) })
            }).json()
        } finally { document.destroy() }
    }

    // JSON objects are unordered (org.json uses HashMap on the JVM). Keep the golden byte hashes
    // above, but compare reserialized documents without depending on a parser's map iteration order.
    private fun assertDocumentEquals(expected: String, actual: String) {
        assertEquals(canonicalDocument(expected), canonicalDocument(actual))
    }

    private fun canonicalDocument(text: String): String {
        val document = requireNotNull(EntryDocumentCodec().decode(text).document) { "Invalid entry document" }
        return try { canonical(EntryArray(document.entries.map { EntryObject(it.fields()) })) }
        finally { document.destroy() }
    }

    private fun canonical(value: EntryValue): String = when (value) {
        is EntryObject -> value.fields.toSortedMap().entries.joinToString(",", "{", "}") {
            EntryText(it.key).json() + ":" + canonical(it.value)
        }
        is EntryArray -> value.values.joinToString(",", "[", "]") { canonical(it) }
        else -> value.json()
    }

    private fun resource(name: String): ByteArray {
        val stream = javaClass.getResourceAsStream("/golden/$name")
            ?: throw IllegalStateException("missing golden resource: $name")
        return stream.use { it.readBytes() }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { String.format("%02x", it) }
}
