/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless vectors for the portable password-vault engine, driven through in-memory storage and
 * settings ports so the same tests bind every platform adapter. They pin provisioning, verifier
 * checking, GCM failure mapping, the VaultJson document round trip and backup promotion.
 */
package com.fairuniversal.offlineotp.Utilities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.domain.PersistenceWriteFailure

class PasswordVaultTest {

    private val password = "correct horse battery staple"

    private fun entry(issuer: String, label: String): Entry =
        Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1)

    private fun newHarness(): Triple<InMemoryByteStore, InMemoryByteStore, PasswordVault> {
        val vaultFile = InMemoryByteStore()
        val backupFile = InMemoryByteStore()
        val vault = PasswordVault(vaultFile, backupFile, InMemorySettings())
        return Triple(vaultFile, backupFile, vault)
    }

    @Test
    fun publishingNewCredentialsInvalidatesWrappersHoldingThePreviousKey() {
        // A hardware-unlock envelope (or biometric wrapper) beside the vault wraps the old key;
        // the shared publication path is the one place that knows the key just changed.
        val settings = RekeyRecordingSettings()
        val vault = PasswordVault(InMemoryByteStore(), InMemoryByteStore(), settings)
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val afterCreate = settings.replacements
        assertTrue("creating a vault publishes its credentials", afterCreate >= 1)

        assertTrue(vault.open(password) is PasswordVault.Open.Unlocked)
        assertEquals("opening must not invalidate wrappers", afterCreate, settings.replacements)

        assertTrue(vault.changePassword("wrong password", "next password") is PasswordVault.ReKey.Failed)
        assertEquals("a refused rekey changes nothing", afterCreate, settings.replacements)

        assertTrue(vault.changePassword(password, "next password") is PasswordVault.ReKey.Changed)
        assertTrue("a completed rekey invalidates wrappers", settings.replacements > afterCreate)
        assertTrue(vault.open("next password") is PasswordVault.Open.Unlocked)
    }

    @Test
    fun createProvisionsAnEmptyVaultAndOpensIt() {
        val (vaultFile, _, vault) = newHarness()
        assertFalse(vault.isInitialized())

        assertEquals(VaultWriteResult.Saved, vault.create(password))
        assertTrue(vault.isInitialized())
        assertTrue(vaultFile.bytes!!.size >= Constants.ENCRYPTION_IV_LENGTH + 16)

        val opened = vault.open(password)
        assertTrue(opened is PasswordVault.Open.Unlocked)
        val unlocked = opened as PasswordVault.Open.Unlocked
        assertEquals(0, unlocked.entries.size)
        assertEquals(32, unlocked.key.encoded.size)
    }

    @Test
    fun createCanProvisionACompleteVaultFromRestoredEntriesInOneWrite() {
        val (_, _, vault) = newHarness()
        val imported = arrayListOf(entry("Test issuer", "restored"))
        assertEquals(VaultWriteResult.Saved, vault.create(password, imported))
        val opened = vault.open(password) as PasswordVault.Open.Unlocked
        assertEquals(listOf("restored"), opened.entries.map { it.getLabel() })
        assertEquals(listOf("restored"), imported.map { it.getLabel() })
        opened.entries.forEach { it.destroy() }
        imported.forEach { it.destroy() }
    }

    @Test
    fun createRejectsEmptyPasswordAndAnExistingVault() {
        val (_, _, vault) = newHarness()
        assertTrue(vault.create("") is VaultWriteResult.Rejected)
        assertEquals(VaultWriteResult.Saved, vault.create(password))

        val second = vault.create(password)
        assertEquals(PersistenceWriteFailure.ALREADY_EXISTS, (second as VaultWriteResult.Rejected).error)
    }

    @Test
    fun openAMissingVaultReportsMissing() {
        val (_, _, vault) = newHarness()
        assertEquals(PersistenceReadFailure.MISSING, (vault.open(password) as PasswordVault.Open.Failed).error)
    }

    @Test
    fun commonOpenPreservesMissingPrecedenceAndMapsStorageFailures() {
        val (_, _, missing) = newHarness()
        assertEquals(PersistenceReadFailure.MISSING, (missing.open("") as PasswordVault.Open.Failed).error)
        val broken = object : AtomicByteStore {
            override fun exists(): Boolean = throw IOException("private path")
            override fun read(): ByteArray = error("unreachable")
            override fun writeAtomic(data: ByteArray) = error("unreachable")
            override fun delete() = error("unreachable")
        }
        val vault = PasswordVault(broken, InMemoryByteStore(), InMemorySettings())
        assertEquals(PersistenceReadFailure.IO_FAILURE, (vault.open(password) as PasswordVault.Open.Failed).error)
        val key = javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES")
        assertEquals(PersistenceReadFailure.IO_FAILURE, (vault.openWithKey(key) as PasswordVault.Open.Failed).error)
    }

    @Test
    fun wrongAndMissingCredentialsMapToTheirDocumentedErrors() {
        val (vaultFile, _, vault) = newHarness()
        vault.create(password)

        val wrong = vault.open("${password}-wrong")
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED,
            (wrong as PasswordVault.Open.Failed).error)

        // New containers carry their own recovery metadata: copying ONLY the vault works.
        val orphan = PasswordVault(vaultFile, InMemoryByteStore(), InMemorySettings())
        val recovered = orphan.open(password) as PasswordVault.Open.Unlocked
        assertEquals(0, recovered.entries.size)
        assertTrue(VaultContainer.isContainer(vaultFile.bytes!!))
    }

    @Test
    fun fullSnapshotIsExactBytesAndWorksWithoutOriginalSettings() {
        val (file, _, vault) = newHarness()
        assertEquals(VaultWriteResult.Saved, vault.create(password, arrayListOf(entry("example", "alice"))))
        val unlocked = vault.open(password) as PasswordVault.Open.Unlocked
        try {
            val copy = vault.snapshot(unlocked.key)
            assertTrue(copy.contentEquals(file.bytes!!))
            val target = InMemoryByteStore().apply { writeAtomic(copy) }
            val recovered = PasswordVault(target, InMemoryByteStore(), InMemorySettings())
            val restored = recovered.open(password) as PasswordVault.Open.Unlocked
            try {
                assertEquals("alice", restored.entries.single().getLabel())
                assertEquals(VaultWriteResult.Saved, recovered.save(restored.key, restored.entries))
                assertTrue(recovered.open(password) is PasswordVault.Open.Unlocked)
            } finally { restored.entries.forEach { it.destroy() } }
        } finally { unlocked.entries.forEach { it.destroy() } }
    }

    @Test
    fun savedEntriesSurviveReopeningInOrder() {
        val (_, _, vault) = newHarness()
        vault.create(password)
        val key = (vault.open(password) as PasswordVault.Open.Unlocked).key
        val entries = arrayListOf(entry("GitHub", "alice"), entry("Amazon", "orders"), entry("", "token"))

        assertEquals(VaultWriteResult.Saved, vault.save(key, entries))

        val reopened = vault.open(password) as PasswordVault.Open.Unlocked
        assertEquals(entries.size, reopened.entries.size)
        for (index in entries.indices) {
            assertEquals(entries[index].getIssuer(), reopened.entries[index].getIssuer())
            assertEquals(entries[index].getLabel(), reopened.entries[index].getLabel())
        }
    }

    @Test
    fun savingNullEntriesIsRejectedAsInvalidInput() {
        val (_, _, vault) = newHarness()
        vault.create(password)
        val key = (vault.open(password) as PasswordVault.Open.Unlocked).key

        val result = vault.save(key, null)
        assertEquals(PersistenceWriteFailure.INVALID_INPUT, (result as VaultWriteResult.Rejected).error)
    }

    @Test
    fun tamperedVaultBytesFailAuthentication() {
        val (vaultFile, _, vault) = newHarness()
        vault.create(password)

        val damaged = vaultFile.bytes!!.copyOf()
        damaged[damaged.lastIndex] = (damaged[damaged.lastIndex].toInt() xor 1).toByte()
        vaultFile.bytes = damaged

        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED,
            (vault.open(password) as PasswordVault.Open.Failed).error)
    }

    @Test
    fun authenticatedButMalformedJsonIsCorrupt() {
        val (vaultFile, _, vault) = newHarness()
        vault.create(password)
        val unlocked = vault.open(password) as PasswordVault.Open.Unlocked

        // Valid GCM under the real key, but a document the JSON codec must reject.
        vaultFile.bytes = CryptoPrimitives.encrypt(
            unlocked.key, "not-a-vault-array".toByteArray(StandardCharsets.UTF_8))

        assertEquals(PersistenceReadFailure.CORRUPT,
            (vault.open(password) as PasswordVault.Open.Failed).error)
    }

    @Test
    fun backupAndRestorePromoteTheSameBytes() {
        val (vaultFile, backupFile, vault) = newHarness()
        vault.create(password)
        val key = (vault.open(password) as PasswordVault.Open.Unlocked).key
        vault.save(key, arrayListOf(entry("Issuer", "label")))

        assertTrue(vault.backup())
        assertTrue(backupFile.bytes!!.contentEquals(vaultFile.bytes!!))

        vaultFile.bytes = ByteArray(0)
        assertTrue(vault.restoreBackup(key))
        val restored = vault.open(password) as PasswordVault.Open.Unlocked
        assertEquals(1, restored.entries.size)
        assertEquals("Issuer", restored.entries[0].getIssuer())
    }

    @Test
    fun provisionedSettingsUseTheSharedKeysAndUrlSafeBase64() {
        val settings = InMemorySettings()
        PasswordVault(InMemoryByteStore(), InMemoryByteStore(), settings).create(password)

        assertEquals("password", settings.strings[VaultSettingsKeys.AUTH_METHOD])
        assertEquals("password", settings.strings[VaultSettingsKeys.ENCRYPTION])
        assertEquals(Constants.KDF_ARGON2ID, settings.strings[VaultSettingsKeys.AUTH_KDF])
        val verifier = settings.strings[VaultSettingsKeys.AUTH_CREDENTIALS]!!
        val salt = settings.strings[VaultSettingsKeys.AUTH_SALT]!!
        assertTrue(verifier.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '=' })
        assertTrue(salt.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '=' })
        assertEquals(Constants.ARGON2_MEMORY_KIB,
            settings.ints[VaultSettingsKeys.AUTH_MEMORY_KIB])
        assertEquals(Constants.ARGON2_ITERATIONS,
            settings.ints[VaultSettingsKeys.AUTH_ITERATIONS])
        assertEquals(Constants.ARGON2_PARALLELISM,
            settings.ints[VaultSettingsKeys.AUTH_PARALLELISM])
    }

    @Test
    fun legacyPbkdf2VaultStillOpensWithoutAuthKdfKey() {
        val vaultFile = InMemoryByteStore()
        val settings = InMemorySettings()
        val salt = ByteArray(16) { (it + 1).toByte() }
        val derived = CryptoPrimitives.generatePBKDF2Credentials(password, salt, 4096)
        settings.putString(VaultSettingsKeys.AUTH_METHOD, "password")
        settings.putString(VaultSettingsKeys.ENCRYPTION, "password")
        settings.putString(VaultSettingsKeys.AUTH_CREDENTIALS,
            java.util.Base64.getUrlEncoder().encodeToString(derived.password))
        settings.putString(VaultSettingsKeys.AUTH_SALT,
            java.util.Base64.getUrlEncoder().encodeToString(salt))
        settings.putInt(VaultSettingsKeys.AUTH_ITERATIONS, 4096)
        vaultFile.writeAtomic(CryptoPrimitives.encrypt(
            javax.crypto.spec.SecretKeySpec(derived.key, "AES"),
            com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(
                arrayListOf(entry("Legacy", "pbkdf2"))
            ).toByteArray(StandardCharsets.UTF_8)
        ))

        val vault = PasswordVault(vaultFile, InMemoryByteStore(), settings)
        val opened = vault.open(password) as PasswordVault.Open.Unlocked
        assertEquals(1, opened.entries.size)
        assertEquals("Legacy", opened.entries[0].getIssuer())
    }

    @Test
    fun changePasswordReKeysVaultAndUpgradesLegacyPbkdf2ToArgon2id() {
        val vaultFile = InMemoryByteStore()
        val backupFile = InMemoryByteStore()
        val settings = InMemorySettings()
        val salt = ByteArray(16) { (it + 1).toByte() }
        val derived = CryptoPrimitives.generatePBKDF2Credentials(password, salt, 4096)
        settings.putString(VaultSettingsKeys.AUTH_METHOD, "password")
        settings.putString(VaultSettingsKeys.ENCRYPTION, "password")
        settings.putString(VaultSettingsKeys.AUTH_CREDENTIALS,
            java.util.Base64.getUrlEncoder().encodeToString(derived.password))
        settings.putString(VaultSettingsKeys.AUTH_SALT,
            java.util.Base64.getUrlEncoder().encodeToString(salt))
        settings.putInt(VaultSettingsKeys.AUTH_ITERATIONS, 4096)
        vaultFile.writeAtomic(CryptoPrimitives.encrypt(
            javax.crypto.spec.SecretKeySpec(derived.key, "AES"),
            com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(
                arrayListOf(entry("GitHub", "alice"), entry("GitLab", "bob"))
            ).toByteArray(StandardCharsets.UTF_8)
        ))

        val vault = PasswordVault(vaultFile, backupFile, settings)
        val wrongCurrent = vault.changePassword("wrong-password", "new-strong-password")
        assertEquals(PersistenceWriteFailure.AUTHENTICATION_FAILED,
            (wrongCurrent as PasswordVault.ReKey.Failed).error)
        assertTrue(vault.open(password) is PasswordVault.Open.Unlocked)

        val nextPassword = "new-argon2id-master-password"
        val changed = vault.changePassword(password, nextPassword)
        assertTrue(changed is PasswordVault.ReKey.Changed)
        val reKeyed = changed as PasswordVault.ReKey.Changed
        assertEquals(32, reKeyed.key.encoded.size)
        assertEquals(Constants.KDF_ARGON2ID, settings.strings[VaultSettingsKeys.AUTH_KDF])

        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED,
            (vault.open(password) as PasswordVault.Open.Failed).error)
        val reopened = vault.open(nextPassword) as PasswordVault.Open.Unlocked
        assertEquals(2, reopened.entries.size)
        assertEquals("GitHub", reopened.entries[0].getIssuer())
        assertEquals("GitLab", reopened.entries[1].getIssuer())
    }

    @Test
    fun explicitMigrationPreservesLegacyUntilBackupAndPromotionSucceed() {
        val settings = InMemorySettings()
        val salt = ByteArray(16) { it.toByte() }
        val derived = CryptoPrimitives.generatePBKDF2Credentials(password, salt, 4096)
        val key = javax.crypto.spec.SecretKeySpec(derived.key, "AES")
        settings.putString(VaultSettingsKeys.AUTH_CREDENTIALS, java.util.Base64.getUrlEncoder().encodeToString(derived.password))
        settings.putString(VaultSettingsKeys.AUTH_SALT, java.util.Base64.getUrlEncoder().encodeToString(salt))
        settings.putInt(VaultSettingsKeys.AUTH_ITERATIONS, 4096)
        derived.key.fill(0); derived.password.fill(0)
        val file = InMemoryByteStore(); val backup = InMemoryByteStore()
        val original = CryptoPrimitives.encrypt(key, "[]".toByteArray())
        file.writeAtomic(original)
        val vault = PasswordVault(file, backup, settings)
        assertTrue(vault.open(password) is PasswordVault.Open.Unlocked)
        assertTrue(original.contentEquals(file.bytes!!)); assertTrue(backup.bytes == null)
        assertEquals(VaultWriteResult.Saved, vault.save(key, arrayListOf()))
        assertFalse(VaultContainer.isContainer(file.bytes!!)) // ordinary save does not migrate
        val prior = file.bytes!!.copyOf()
        assertTrue(vault.migrateToContainer("wrong") is VaultWriteResult.Rejected)
        var permissionChecks = 0
        assertEquals(PersistenceWriteFailure.CANCELED, (vault.migrateToContainer(password) { ++permissionChecks < 2 } as VaultWriteResult.Rejected).error)
        assertTrue(prior.contentEquals(file.bytes!!)); assertTrue(backup.bytes == null)
        permissionChecks = 0
        assertEquals(PersistenceWriteFailure.CANCELED, (vault.migrateToContainer(password) { ++permissionChecks < 3 } as VaultWriteResult.Rejected).error)
        assertTrue(prior.contentEquals(file.bytes!!)); assertTrue(prior.contentEquals(backup.bytes!!))
        backup.bytes = null
        assertTrue(prior.contentEquals(file.bytes!!)); assertTrue(backup.bytes == null)
        backup.failWrites = true
        assertEquals(PersistenceWriteFailure.BACKUP_FAILED, (vault.migrateToContainer(password) as VaultWriteResult.Rejected).error)
        assertTrue(prior.contentEquals(file.bytes!!))
        assertTrue(vault.recoveryRequired)
        val promotionAttempt = PasswordVault(file, backup, settings)
        backup.failWrites = false; file.failWrites = true
        assertTrue(promotionAttempt.migrateToContainer(password) is VaultWriteResult.Rejected)
        assertTrue(prior.contentEquals(file.bytes!!)); assertTrue(prior.contentEquals(backup.bytes!!))
        assertTrue(promotionAttempt.recoveryRequired)
        file.failWrites = false
        val reopened = PasswordVault(file, backup, settings)
        assertEquals(VaultWriteResult.Saved, reopened.migrateToContainer(password))
        assertTrue(prior.contentEquals(backup.bytes!!))
        val recovered = PasswordVault(file, InMemoryByteStore(), InMemorySettings())
        assertTrue(recovered.open(password) is PasswordVault.Open.Unlocked)
        assertTrue(vault.snapshot(key).contentEquals(file.bytes!!))
        assertEquals("[]", EncryptedBackupCodec.open(password, file.bytes!!))
    }

    /** Android stores these with `android.util.Base64`'s default flags, which end each value with a newline. */
    @Test fun legacyVaultWithAndroidEncodedCredentialsMigrates() {
        val settings = InMemorySettings()
        val salt = ByteArray(16) { it.toByte() }
        val derived = CryptoPrimitives.generatePBKDF2Credentials(password, salt, 4096)
        fun androidEncoded(bytes: ByteArray) = java.util.Base64.getUrlEncoder().encodeToString(bytes) + "\n"
        settings.putString(VaultSettingsKeys.AUTH_CREDENTIALS, androidEncoded(derived.password))
        settings.putString(VaultSettingsKeys.AUTH_SALT, androidEncoded(salt))
        settings.putInt(VaultSettingsKeys.AUTH_ITERATIONS, 4096)
        val file = InMemoryByteStore()
        file.writeAtomic(CryptoPrimitives.encrypt(
            javax.crypto.spec.SecretKeySpec(derived.key, "AES"), "[]".toByteArray()))
        derived.key.fill(0); derived.password.fill(0)
        val vault = PasswordVault(file, InMemoryByteStore(), settings)
        assertEquals(VaultWriteResult.Saved, vault.migrateToContainer(password))
        assertTrue(VaultContainer.isContainer(file.bytes!!))
    }

    @Test fun failedCreatePublishesNoCredentialSettings() {
        val file = InMemoryByteStore(); file.failWrites = true
        val settings = InMemorySettings()
        val vault = PasswordVault(file, InMemoryByteStore(), settings)
        assertTrue(vault.create(password) is VaultWriteResult.Rejected)
        assertTrue(settings.strings.isEmpty()); assertTrue(settings.ints.isEmpty())
        assertFalse(file.exists())
    }

    @Test fun failedRekeyDoesNotChangeCredentialsOrOverwriteRollback() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore(); val settings = InMemorySettings()
        val vault = PasswordVault(file, backup, settings)
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val key = (vault.open(password) as PasswordVault.Open.Unlocked).key
        // Model a legacy Argon2 raw vault: these bytes still depend on adjacent settings.
        file.bytes = CryptoPrimitives.encrypt(key, "[]".toByteArray(StandardCharsets.UTF_8))
        val prior = file.read(); val strings = HashMap(settings.strings); val ints = HashMap(settings.ints)
        file.failWrites = true
        assertTrue(vault.changePassword(password, "replacement-password") is PasswordVault.ReKey.Failed)
        assertEquals(strings, settings.strings); assertEquals(ints, settings.ints)
        assertTrue(prior.contentEquals(file.read())); assertTrue(prior.contentEquals(backup.read()))
        assertTrue(vault.open(password) is PasswordVault.Open.Unlocked)
    }

    @Test fun rekeyCrashAfterPromotionBeforeSettingsLeavesSelfContainedRecoveryAndOldBackup() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore(); val settings = InMemorySettings()
        val vault = PasswordVault(file, backup, settings)
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val prior = file.read(); val strings = HashMap(settings.strings); val ints = HashMap(settings.ints)
        file.afterWrite = { throw IOException("crash after promotion before acknowledgment") }
        assertTrue(vault.changePassword(password, "replacement-password") is PasswordVault.ReKey.Failed)
        assertEquals(strings, settings.strings); assertEquals(ints, settings.ints)
        assertTrue(prior.contentEquals(backup.read()))
        val recovered = PasswordVault(file, InMemoryByteStore(), InMemorySettings())
        assertTrue(recovered.open("replacement-password") is PasswordVault.Open.Unlocked)
        assertTrue(PasswordVault(backup, InMemoryByteStore(), InMemorySettings()).open(password) is PasswordVault.Open.Unlocked)
    }

    @Test fun rekeySettingsFailureCannotRollBackAnAlreadyPromotedPortableFile() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore(); val settings = InMemorySettings()
        val vault = PasswordVault(file, backup, settings)
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val prior = file.read(); settings.failWrites = true
        assertTrue(vault.changePassword(password, "replacement-password") is PasswordVault.ReKey.Failed)
        assertTrue(vault.recoveryRequired)
        val promoted = file.read()
        settings.failWrites = false
        assertTrue(vault.changePassword("replacement-password", "another-password") is PasswordVault.ReKey.Failed)
        assertTrue(vault.save(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES"), arrayListOf()) is VaultWriteResult.Rejected)
        assertFalse(vault.backup())
        assertFalse(vault.restoreBackup(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES")))
        assertTrue(vault.migrateToContainer("replacement-password") is VaultWriteResult.RecoveryRequired)
        assertTrue(promoted.contentEquals(file.read()))
        assertTrue(prior.contentEquals(backup.read()))
        assertTrue(PasswordVault(file, InMemoryByteStore(), InMemorySettings()).open("replacement-password") is PasswordVault.Open.Unlocked)
    }

    @Test fun corruptedPromotionReadbackCannotPublishCreateSettings() {
        val file = InMemoryByteStore()
        val settings = InMemorySettings()
        file.afterWrite = { file.bytes = byteArrayOf(1, 2, 3) }
        val vault = PasswordVault(file, InMemoryByteStore(), settings)
        val result = vault.create(password) as VaultWriteResult.Rejected
        assertEquals(PersistenceWriteFailure.IO_FAILURE, result.error)
        assertTrue(settings.strings.isEmpty())
        assertTrue(settings.ints.isEmpty())
        assertTrue(file.exists()) // Uncertain output is preserved, not silently deleted.
    }

    @Test fun corruptedRekeyReadbackPreservesRollbackAndOldSettings() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore(); val settings = InMemorySettings()
        val vault = PasswordVault(file, backup, settings)
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val prior = file.read(); val strings = HashMap(settings.strings); val ints = HashMap(settings.ints)
        file.afterWrite = { file.bytes = byteArrayOf(1, 2, 3) }
        val result = vault.changePassword(password, "replacement-password") as PasswordVault.ReKey.Failed
        assertEquals(PersistenceWriteFailure.IO_FAILURE, result.error)
        assertTrue(prior.contentEquals(backup.read()))
        assertEquals(strings, settings.strings)
        assertEquals(ints, settings.ints)
        assertTrue(PasswordVault(backup, InMemoryByteStore(), InMemorySettings()).open(password) is PasswordVault.Open.Unlocked)
    }

    @Test fun backupReadbackCorruptionQuarantinesWithoutChangingVault() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore(); val settings = InMemorySettings()
        val vault = PasswordVault(file, backup, settings)
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val prior = file.read()
        backup.afterWrite = { backup.bytes = byteArrayOf(1) }
        assertFalse(vault.backup())
        assertTrue(vault.recoveryRequired)
        backup.afterWrite = null
        assertFalse(vault.backup())
        assertFalse(vault.restoreBackup(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES")))
        assertTrue(prior.contentEquals(file.read()))
        assertTrue(vault.open(password) is PasswordVault.Open.Unlocked)
        assertTrue(vault.recoveryRequired) // Authentication does not clear mutation uncertainty.
    }

    @Test fun recoveryRejectsWrongKeyAndAuthenticatedMalformedDocumentWithoutMutation() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore()
        val vault = PasswordVault(file, backup, InMemorySettings())
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val unlocked = vault.open(password) as PasswordVault.Open.Unlocked
        assertTrue(vault.backup())
        val prior = file.read()
        assertFalse(vault.restoreBackup(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES")))
        assertTrue(prior.contentEquals(file.read()))
        assertFalse(vault.recoveryRequired)
        backup.bytes = CryptoPrimitives.encrypt(unlocked.key, "{}".toByteArray(StandardCharsets.UTF_8))
        assertFalse(vault.restoreBackup(unlocked.key))
        assertTrue(prior.contentEquals(file.read()))
        assertFalse(vault.recoveryRequired)
    }

    @Test fun commonFileOpenAndSnapshotDoNotConsultBrokenContainerSidecars() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore()
        val original = PasswordVault(file, backup, InMemorySettings())
        assertEquals(VaultWriteResult.Saved, original.create(password))
        val inaccessible = object : KeyValueSettings {
            override fun getString(key: String, default: String): String = error("Sidecar unavailable")
            override fun getInt(key: String, default: Int): Int = error("Sidecar unavailable")
            override fun putString(key: String, value: String) { error("Unexpected write") }
            override fun putInt(key: String, value: Int) { error("Unexpected write") }
            override fun remove(key: String) { error("Unexpected removal") }
        }
        val vault = PasswordVault(file, backup, inaccessible)
        val opened = vault.open(password) as PasswordVault.Open.Unlocked
        val prior = file.read()
        assertTrue(prior.contentEquals(vault.snapshot(opened.key)))
        assertTrue(vault.openWithKey(opened.key) is PasswordVault.Open.Unlocked)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, (vault.open("wrong") as PasswordVault.Open.Failed).error)
        assertEquals(PersistenceReadFailure.MISSING,
            (PasswordVault(InMemoryByteStore(), backup, inaccessible).open(password) as PasswordVault.Open.Failed).error)
        file.bytes = CryptoPrimitives.encrypt(opened.key, "[]".toByteArray())
        assertEquals(PersistenceReadFailure.IO_FAILURE, (vault.open(password) as PasswordVault.Open.Failed).error)
        assertTrue(vault.openWithKey(opened.key) is PasswordVault.Open.Unlocked)
        file.bytes = CryptoPrimitives.encrypt(opened.key, "not JSON".toByteArray())
        assertEquals(PersistenceReadFailure.CORRUPT, (vault.openWithKey(opened.key) as PasswordVault.Open.Failed).error)
        assertTrue(backup.bytes == null)
    }

    @Test fun pendingFilesBlockAllMutationRoutesAndVerifiedRecoveryClearsSharedQuarantine() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore(); val settings = InMemorySettings()
        val vault = PasswordVault(file, backup, settings)
        backup.pending = true
        assertTrue(vault.create(password) is VaultWriteResult.Rejected)
        assertTrue(file.bytes == null)
        backup.pending = false
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val opened = vault.open(password) as PasswordVault.Open.Unlocked
        assertTrue(vault.backup())
        val prior = file.read(); val rollback = backup.read()
        file.pending = true
        assertTrue(vault.save(opened.key, opened.entries) is VaultWriteResult.Rejected)
        assertTrue(vault.recoveryRequired)
        assertTrue(vault.changePassword(password, "replacement-password") is PasswordVault.ReKey.Failed)
        assertFalse(vault.backup())
        assertTrue(vault.migrateToContainer(password) is VaultWriteResult.RecoveryRequired)
        assertFalse(vault.restoreBackup(opened.key))
        assertTrue(prior.contentEquals(file.read())); assertTrue(rollback.contentEquals(backup.read()))
        file.pending = false // Test models explicit external resolution of staged state, never automatic deletion.
        assertFalse(vault.restoreBackup(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES")))
        assertTrue(vault.recoveryRequired)
        assertTrue(vault.restoreBackup(opened.key))
        assertFalse(vault.recoveryRequired)
        assertEquals(VaultWriteResult.Saved, vault.save(opened.key, opened.entries))
        // Raw copy and conversion must not bypass pending state before another writer sees it.
        val saved = file.read()
        backup.pending = true
        assertFalse(vault.backup()); assertTrue(vault.recoveryRequired)
        assertTrue(saved.contentEquals(file.read()))
    }

    @Test fun saveAuthenticatesCurrentBytesAndDetectsConflictsBeforePromotion() {
        val file = InMemoryByteStore(); val backup = InMemoryByteStore()
        val vault = PasswordVault(file, backup, InMemorySettings())
        assertEquals(VaultWriteResult.Saved, vault.create(password))
        val opened = vault.open(password) as PasswordVault.Open.Unlocked
        val prior = file.read()
        assertTrue(vault.save(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES"), arrayListOf()) is VaultWriteResult.Rejected)
        assertTrue(prior.contentEquals(file.read()))
        val replacement = CryptoPrimitives.encrypt(opened.key, "[]".toByteArray())
        var reads = 0
        file.onRead = { if (++reads == 2) file.bytes = replacement.copyOf() }
        assertTrue(vault.save(opened.key, arrayListOf()) is VaultWriteResult.Rejected)
        file.onRead = null
        assertTrue(replacement.contentEquals(file.read()))
        assertFalse(vault.recoveryRequired)
        assertTrue(backup.bytes == null)
    }

    private class InMemoryByteStore : AtomicByteStore {
        var bytes: ByteArray? = null
        var failWrites = false
        var pending = false
        var onRead: (() -> Unit)? = null
        override fun hasPending() = pending
        var afterWrite: (() -> Unit)? = null

        override fun exists(): Boolean = bytes != null

        override fun read(): ByteArray {
            onRead?.invoke()
            return bytes?.clone() ?: throw IOException("no such in-memory file")
        }

        override fun writeAtomic(data: ByteArray) {
            if (failWrites) throw IOException("injected write failure")
            // Model the adapter contract: a promoted file always reads back exactly what was written.
            bytes = data.clone()
            afterWrite?.invoke()
        }

        override fun delete() {
            bytes = null
        }
    }

    /** Settings that record the rekey hook, so the publication path is observable. */
    private class RekeyRecordingSettings : KeyValueSettings {
        private val delegate = InMemorySettings()
        var replacements = 0
        override fun getString(key: String, default: String) = delegate.getString(key, default)
        override fun putString(key: String, value: String) = delegate.putString(key, value)
        override fun getInt(key: String, default: Int) = delegate.getInt(key, default)
        override fun putInt(key: String, value: Int) = delegate.putInt(key, value)
        override fun remove(key: String) = delegate.remove(key)
        override fun vaultKeyReplaced() { replacements++ }
    }

    private class InMemorySettings : KeyValueSettings {
        var failWrites = false
        val strings = HashMap<String, String>()
        val ints = HashMap<String, Int>()

        override fun getString(key: String, default: String): String = strings[key] ?: default
        override fun putString(key: String, value: String) {
            if (failWrites) throw IOException("settings write failed")
            strings[key] = value
        }

        override fun getInt(key: String, default: Int): Int = ints[key] ?: default
        override fun putInt(key: String, value: Int) {
            ints[key] = value
        }

        override fun remove(key: String) {
            strings.remove(key)
            ints.remove(key)
        }
    }
}
