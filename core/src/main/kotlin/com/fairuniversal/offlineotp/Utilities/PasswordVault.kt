package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.VaultContainerConversionException
import com.fairuniversal.offlineotp.domain.PersistenceFlag

import java.io.IOException
import java.util.ArrayList
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted vault engine, shared by the Android file store's password mode and the
 * desktop client. It owns only portable work — Argon2id (and legacy PBKDF2) credentials, AES-GCM
 * vault framing and the [VaultJson] document — and reaches the platform through [AtomicByteStore]
 * and [KeyValueSettings] ports, so the on-disk formats are identical everywhere.
 *
 * On-disk layout:
 *  - `secrets.dat`: nonce-prefixed AES-256-GCM over the compact `VaultJson` document, keyed by the
 *    lower 256 bits (32 bytes) of the 512-bit Argon2id output (legacy PBKDF2 vaults use the lower
 *    128 bits of the 256-bit PBKDF2 output);
 *  - settings: `auth_kdf = "argon2id"` (absent or `"pbkdf2"` on legacy vaults), a 16-byte salt,
 *    the Argon2id memory/iteration/parallelism parameters (or legacy PBKDF2 iteration count), and
 *    the Base64 URL-safe verifier (the upper 256 bits for Argon2id, upper 128 bits for legacy
 *    PBKDF2), compared in constant time.
 *
 * Android KeyStore vaults have no portable equivalent and are intentionally out of scope here.
 */
class PasswordVault(
    private val vaultFile: AtomicByteStore,
    private val backupFile: AtomicByteStore,
    private val settings: KeyValueSettings
) {
    private val mutationAdmission = com.fairuniversal.offlineotp.domain.VaultMutationAdmission()
    val recoveryRequired: Boolean get() = synchronized(this) { mutationAdmission.blocked }

    /** Outcome of [open]: unlocked entries plus the session key, or a typed failure. */
    sealed class Open {
        class Unlocked(val entries: ArrayList<Entry>, val key: SecretKey) : Open()
        data class Failed(val error: VaultReadError) : Open()
    }

    /** Outcome of [changePassword]: the preserved entries re-keyed under [key], or a failure. */
    sealed class ReKey {
        class Changed(val entries: ArrayList<Entry>, val key: SecretKey) : ReKey()
        data class Failed(val error: VaultWriteError) : ReKey()
    }

    fun isInitialized(): Boolean = vaultFile.exists()

    /**
     * The client's key/value settings beside the vault (the same file that holds the salt and
     * verifier). Only client preferences such as the list sort order belong there; this class
     * keeps ownership of the vault's own keys.
     */
    val preferences: KeyValueSettings get() = settings

    /**
     * Provisions fresh credentials and writes an encrypted vault (empty unless restore entries are
     * supplied). Fails with [VaultWriteError.ALREADY_EXISTS] if a vault or backup is already present.
     */
    fun create(password: String): VaultWriteResult = create(password, ArrayList())

    /** Provisions a new vault directly from a fully decoded restore; never creates a partial empty vault. */
    @Synchronized
    fun create(password: String, initialEntries: ArrayList<Entry>): VaultWriteResult {
        return try {
            val result = operations.create(password, VaultJson.entriesToString(initialEntries), vaultStore, backupStore, publication)
            try { writeResult(result) } finally { result.destroy() }
        } catch (_: IllegalArgumentException) { VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT) }
        catch (_: Exception) { VaultWriteResult.Rejected(VaultWriteError.IO_FAILURE) }
    }

    /**
     * Verifies [password] against the stored verifier and decrypts the vault. A wrong password
     * maps to [VaultReadError.AUTHENTICATION_FAILED]; missing/malformed settings or documents to
     * the same error categories [com.fairuniversal.offlineotp.Utilities.DatabaseHelper] uses.
     */
    private val commonCrypto = com.fairuniversal.offlineotp.domain.VaultCryptoEngine(JvmVaultCryptoPrimitives)
    private val commonPersistence = com.fairuniversal.offlineotp.domain.VaultPersistenceExecutor(commonCrypto, mutationAdmission)
    private val operations = com.fairuniversal.offlineotp.domain.VaultPasswordOperations(commonCrypto,
        com.fairuniversal.offlineotp.domain.VaultPasswordCredentials(JvmVaultPasswordDerivation), commonPersistence)
    private fun store(file: AtomicByteStore) = object : com.fairuniversal.offlineotp.domain.PersistenceByteStore {
        override fun exists() = PersistenceFlag(file.exists())
        override fun hasPending() = PersistenceFlag(file.hasPending())
        override fun read() = file.read()
        override fun writeAtomic(bytes: ByteArray) { file.writeAtomic(bytes) }
    }
    private val vaultStore = store(vaultFile)
    private val backupStore = store(backupFile)
    private val publication = object : com.fairuniversal.offlineotp.domain.VaultCredentialPublication {
        override fun publish(strings: Map<String, String>, integers: Map<String, Int>) {
            strings.forEach { (name, value) -> settings.putString(name, value) }
            integers.forEach { (name, value) -> settings.putInt(name, value) }
        }
    }
    private val credentialSettings = object : com.fairuniversal.offlineotp.domain.VaultCredentialSettingsSource {
        override fun strings() = listOf(VaultSettingsKeys.AUTH_KDF, VaultSettingsKeys.AUTH_SALT, VaultSettingsKeys.AUTH_CREDENTIALS)
            .associateWith { settings.getString(it, "") }
        override fun integers(): Map<String, Long> {
            val kdf = settings.getString(VaultSettingsKeys.AUTH_KDF, "").trim().lowercase()
            return mapOf(
                VaultSettingsKeys.AUTH_MEMORY_KIB to settings.getInt(VaultSettingsKeys.AUTH_MEMORY_KIB, Constants.ARGON2_MEMORY_KIB).toLong(),
                VaultSettingsKeys.AUTH_ITERATIONS to settings.getInt(VaultSettingsKeys.AUTH_ITERATIONS,
                    if (kdf == Constants.KDF_ARGON2ID) Constants.ARGON2_ITERATIONS else Constants.PBKDF2_MIN_AUTH_ITERATIONS).toLong(),
                VaultSettingsKeys.AUTH_PARALLELISM to settings.getInt(VaultSettingsKeys.AUTH_PARALLELISM, Constants.ARGON2_PARALLELISM).toLong())
        }
    }

    @Synchronized
    fun open(password: String): Open {
        val result = operations.openPasswordFromSettings(password, vaultStore, credentialSettings)
        return try {
            result.readFailure?.let { return Open.Failed(it) }
            val raw = result.keyBytes() ?: return Open.Failed(VaultReadError.CORRUPT)
            try { projectOpened(checkNotNull(result.document), SecretKeySpec(raw, "AES")) }
            finally { raw.fill(0) }
        } finally { result.destroy() }
    }

    /** Common owns key-based format choice, file reads, authentication and document validation. */
    @Synchronized
    fun openWithKey(key: SecretKey): Open {
        val raw = key.encoded ?: return Open.Failed(VaultReadError.AUTHENTICATION_FAILED)
        return try {
            val result = operations.openWithKey(raw, vaultStore)
            result.failure?.let { return Open.Failed(it) }
            projectOpened(checkNotNull(result.document), key)
        } finally { raw.fill(0) }
    }

    private fun projectOpened(document: String, key: SecretKey): Open = try {
        Open.Unlocked(VaultJson.stringToEntries(document), key)
    } catch (_: Exception) { Open.Failed(VaultReadError.CORRUPT) }

    /** Serializes [entries], encrypts them under [key] and promotes the vault atomically. */
    @Synchronized
    fun save(key: SecretKey, entries: ArrayList<Entry>?): VaultWriteResult {
        val raw = key.encoded ?: return VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT)
        return try {
            executionResult(operations.save(VaultJson.entriesToString(entries), raw, vaultStore, backupStore).failure)
        } catch (_: IllegalArgumentException) { VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT) }
        catch (_: Exception) { VaultWriteResult.Rejected(VaultWriteError.IO_FAILURE) }
        finally { raw.fill(0) }
    }

    /** Byte-for-byte, authenticated full backup. No settings file or re-encryption is needed.
     * Legacy files must first be explicitly migrated with a verified recovery password.
     */
    @Synchronized
    fun snapshot(key: SecretKey): ByteArray {
        val raw = requireNotNull(key.encoded) { "Portable key required" }
        try {
            val result = operations.snapshot(raw, vaultStore)
            try {
                if (result.failure != null) throw IOException("Vault snapshot failed")
                return checkNotNull(result.bytes())
            } finally { result.destroy() }
        } finally { raw.fill(0) }
    }

    /** Explicit, atomic migration: keep the original bytes in .bck before promoting the container.
     * Opening or saving a legacy vault never silently migrates it.
     */
    @Synchronized
    @JvmOverloads
    fun migrateToContainer(password: String, permitted: () -> Boolean = { true }): VaultWriteResult {
        if (mutationAdmission.blocked) return VaultWriteResult.RecoveryRequired(VaultCommitState.UNKNOWN)
        var opened: Open.Unlocked? = null
        try {
            val failure = com.fairuniversal.offlineotp.domain.VaultContainerConversion(mutationAdmission).convert(
                object : com.fairuniversal.offlineotp.domain.VaultContainerConversionPort {
                    override fun hasPending() = PersistenceFlag(vaultFile.hasPending() || backupFile.hasPending())
                    override fun read(): ByteArray = vaultFile.read()
                    override fun prepare(source: ByteArray): ByteArray? {
                        val authenticated = when (val result = open(password)) {
                            is Open.Unlocked -> result.also { opened = it }
                            is Open.Failed -> throw VaultContainerConversionException(when (result.error) {
                                VaultReadError.AUTHENTICATION_FAILED -> VaultWriteError.AUTHENTICATION_FAILED
                                VaultReadError.IO_FAILURE -> VaultWriteError.IO_FAILURE
                                else -> VaultWriteError.CORRUPT
                            })
                        }
                        if (VaultContainer.isContainer(source)) {
                            VaultContainer.openWithKey(authenticated.key, source).fill(0)
                            return null
                        }
                        val header = VaultContainer.fromSettings(settings)
                        val plaintext = CryptoPrimitives.decrypt(authenticated.key, source)
                        val migrated = try { VaultContainer.seal(authenticated.key, header, plaintext) }
                            finally { plaintext.fill(0) }
                        try { VaultContainer.open(password, migrated).fill(0); return migrated }
                        catch (error: Exception) { migrated.fill(0); throw error }
                    }
                    override fun writeBackup(source: ByteArray) { backupFile.writeAtomic(source) }
                    override fun readBackup(): ByteArray = backupFile.read()
                    override fun promote(candidate: ByteArray) { vaultFile.writeAtomic(candidate) }
                }, permitted)
            return failure?.let { VaultWriteResult.Rejected(it) } ?: VaultWriteResult.Saved
        } finally { opened?.entries?.forEach { it.destroy() } }
    }

    /** Preserves exact ciphertext, without authenticating it or granting session authority. */
    @Synchronized
    fun backup(): Boolean = copyBytes(vaultFile, backupFile)

    /** Authenticate the exact rollback document before any persistent recovery mutation. */
    @Synchronized
    fun restoreBackup(key: SecretKey): Boolean {
        val raw = key.encoded ?: return false
        return try { commonPersistence.restore(vaultStore, backupStore, raw).saved }
        finally { raw.fill(0) }
    }

    private fun copyBytes(source: AtomicByteStore, destination: AtomicByteStore): Boolean =
        com.fairuniversal.offlineotp.domain.VaultByteCopy(mutationAdmission).copy(
            object : com.fairuniversal.offlineotp.domain.VaultByteCopyPort {
                override fun hasPending() = PersistenceFlag(source.hasPending() || destination.hasPending())
                override fun readSource(): ByteArray = source.read()
                override fun writeDestination(bytes: ByteArray) { destination.writeAtomic(bytes) }
                override fun readDestination(): ByteArray = destination.read()
            })

    /**
     * Verifies [currentPassword], provisions fresh Argon2id credentials for [newPassword], and
     * re-encrypts the vault atomically. Credential settings remain untouched until a verified,
     * self-contained replacement is promoted. An ambiguous promotion is never overwritten by
     * an automatic rollback; the prior bytes remain in `.bck` and the candidate is recoverable
     * with the new password even if publishing compatibility settings fails.
     */
    @Synchronized
    fun changePassword(currentPassword: String, newPassword: String): ReKey {
        val result = operations.rekeyFromSettings(currentPassword, newPassword, vaultStore, backupStore, credentialSettings, publication)
        return try {
            val outcome = writeResult(result)
            if (outcome != VaultWriteResult.Saved) return ReKey.Failed((outcome as VaultWriteResult.Rejected).error)
            val raw = result.keyBytes() ?: return ReKey.Failed(VaultWriteError.CORRUPT)
            try {
                ReKey.Changed(VaultJson.stringToEntries(checkNotNull(result.document)), SecretKeySpec(raw, "AES"))
            } finally { raw.fill(0) }
        } finally { result.destroy() }
    }

    private fun writeResult(result: com.fairuniversal.offlineotp.domain.VaultPasswordOperationResult): VaultWriteResult {
        result.readFailure?.let {
            return VaultWriteResult.Rejected(when (it) {
                VaultReadError.MISSING, VaultReadError.MISSING_KEY -> VaultWriteError.MISSING
                VaultReadError.AUTHENTICATION_FAILED -> VaultWriteError.AUTHENTICATION_FAILED
                VaultReadError.IO_FAILURE -> VaultWriteError.IO_FAILURE
                else -> VaultWriteError.CORRUPT
            })
        }
        return executionResult(result.failure)
    }
    private fun executionResult(failure: com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure?): VaultWriteResult =
        if (failure == null) VaultWriteResult.Saved else VaultWriteResult.Rejected(when (failure) {
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.INVALID_INPUT -> VaultWriteError.INVALID_INPUT
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.MISSING -> VaultWriteError.MISSING
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.ALREADY_EXISTS -> VaultWriteError.ALREADY_EXISTS
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.AUTHENTICATION_FAILED -> VaultWriteError.AUTHENTICATION_FAILED
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.BACKUP_FAILED -> VaultWriteError.BACKUP_FAILED
            else -> VaultWriteError.IO_FAILURE
        })
}
