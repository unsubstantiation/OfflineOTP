package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.PersistenceFlag

import java.io.IOException
import java.util.ArrayList
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.domain.PersistenceWriteFailure

/**
 * Password-encrypted vault engine for the desktop client. It owns only the JVM side: the
 * [VaultJson] document model and the [AtomicByteStore] ports. Credentials, container framing,
 * verification and promotion belong to the shared `VaultPasswordOperations`, so the on-disk format
 * is identical everywhere.
 *
 * `secrets.dat` is a self-contained [VaultContainer]: the authenticated header carries the Argon2id
 * salt and parameters, and the AES-256-GCM key is the lower half of the 512-bit derivation. Nothing
 * about the credentials is stored beside the vault.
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
        data class Failed(val error: PersistenceReadFailure) : Open()
    }

    /** Outcome of [changePassword]: the preserved entries re-keyed under [key], or a failure. */
    sealed class ReKey {
        class Changed(val entries: ArrayList<Entry>, val key: SecretKey) : ReKey()
        data class Failed(val error: PersistenceWriteFailure) : ReKey()
    }

    fun isInitialized(): Boolean = vaultFile.exists()

    /**
     * The client's key/value settings beside the vault: client preferences such as the list sort
     * order. No vault credential is stored there.
     */
    val preferences: KeyValueSettings get() = settings

    /**
     * Provisions fresh credentials and writes an encrypted vault (empty unless restore entries are
     * supplied). Fails with [PersistenceWriteFailure.ALREADY_EXISTS] if a vault or backup is already present.
     */
    fun create(password: String): VaultWriteResult = create(password, ArrayList())

    /** Provisions a new vault directly from a fully decoded restore; never creates a partial empty vault. */
    @Synchronized
    fun create(password: String, initialEntries: ArrayList<Entry>): VaultWriteResult {
        return try {
            val result = operations.create(password, VaultJson.entriesToString(initialEntries), vaultStore, backupStore, publication)
            try { writeResult(result) } finally { result.destroy() }
        } catch (_: IllegalArgumentException) { VaultWriteResult.Rejected(PersistenceWriteFailure.INVALID_INPUT) }
        catch (_: Exception) { VaultWriteResult.Rejected(PersistenceWriteFailure.IO_FAILURE) }
    }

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
    private val publication = object : com.fairuniversal.offlineotp.domain.VaultSettingsPublication {
        // A fresh vault or a password change replaces the vault key, so a record beside the vault
        // that wraps the previous one (the hardware-unlock envelope) is unusable from here on.
        override fun publish() = settings.vaultKeyReplaced()
    }

    /**
     * Derives the key from the container header and decrypts the vault. A wrong password maps to
     * [PersistenceReadFailure.AUTHENTICATION_FAILED], a malformed document to
     * [PersistenceReadFailure.CORRUPT].
     */
    @Synchronized
    fun open(password: String): Open {
        val result = operations.openPassword(password, vaultStore)
        return try {
            result.readFailure?.let { return Open.Failed(it) }
            val raw = result.keyBytes() ?: return Open.Failed(PersistenceReadFailure.CORRUPT)
            try { projectOpened(checkNotNull(result.document), SecretKeySpec(raw, "AES")) }
            finally { raw.fill(0) }
        } finally { result.destroy() }
    }

    /** Common owns key-based format choice, file reads, authentication and document validation. */
    @Synchronized
    fun openWithKey(key: SecretKey): Open {
        val raw = key.encoded ?: return Open.Failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
        return try {
            val result = operations.openWithKey(raw, vaultStore)
            result.failure?.let { return Open.Failed(it) }
            projectOpened(checkNotNull(result.document), key)
        } finally { raw.fill(0) }
    }

    private fun projectOpened(document: String, key: SecretKey): Open = try {
        Open.Unlocked(VaultJson.stringToEntries(document), key)
    } catch (_: Exception) { Open.Failed(PersistenceReadFailure.CORRUPT) }

    /** Serializes [entries], encrypts them under [key] and promotes the vault atomically. */
    @Synchronized
    fun save(key: SecretKey, entries: ArrayList<Entry>?): VaultWriteResult {
        val raw = key.encoded ?: return VaultWriteResult.Rejected(PersistenceWriteFailure.INVALID_INPUT)
        return try {
            executionResult(operations.save(VaultJson.entriesToString(entries), raw, vaultStore, backupStore).failure)
        } catch (_: IllegalArgumentException) { VaultWriteResult.Rejected(PersistenceWriteFailure.INVALID_INPUT) }
        catch (_: Exception) { VaultWriteResult.Rejected(PersistenceWriteFailure.IO_FAILURE) }
        finally { raw.fill(0) }
    }

    /** Byte-for-byte, authenticated full backup. No settings file or re-encryption is needed. */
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

    /** Authenticate the exact rollback document before any persistent recovery mutation. */
    @Synchronized
    fun restoreBackup(key: SecretKey): Boolean {
        val raw = key.encoded ?: return false
        return try { commonPersistence.restore(vaultStore, backupStore, raw).saved }
        finally { raw.fill(0) }
    }

    /**
     * Verifies [currentPassword], provisions fresh Argon2id credentials for [newPassword], and
     * re-encrypts the vault atomically. An ambiguous promotion is never overwritten by an automatic
     * rollback; the prior bytes remain in `.bck` and the candidate is recoverable with the new
     * password.
     */
    @Synchronized
    fun changePassword(currentPassword: String, newPassword: String): ReKey {
        val result = operations.rekey(currentPassword, newPassword, vaultStore, backupStore, publication)
        return try {
            val outcome = writeResult(result)
            if (outcome != VaultWriteResult.Saved) return ReKey.Failed((outcome as VaultWriteResult.Rejected).error)
            val raw = result.keyBytes() ?: return ReKey.Failed(PersistenceWriteFailure.CORRUPT)
            try {
                ReKey.Changed(VaultJson.stringToEntries(checkNotNull(result.document)), SecretKeySpec(raw, "AES"))
            } finally { raw.fill(0) }
        } finally { result.destroy() }
    }

    private fun writeResult(result: com.fairuniversal.offlineotp.domain.VaultPasswordOperationResult): VaultWriteResult {
        result.readFailure?.let {
            return VaultWriteResult.Rejected(when (it) {
                PersistenceReadFailure.MISSING, PersistenceReadFailure.MISSING_KEY -> PersistenceWriteFailure.MISSING
                PersistenceReadFailure.AUTHENTICATION_FAILED -> PersistenceWriteFailure.AUTHENTICATION_FAILED
                PersistenceReadFailure.IO_FAILURE -> PersistenceWriteFailure.IO_FAILURE
                else -> PersistenceWriteFailure.CORRUPT
            })
        }
        return executionResult(result.failure)
    }
    private fun executionResult(failure: com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure?): VaultWriteResult =
        if (failure == null) VaultWriteResult.Saved else VaultWriteResult.Rejected(when (failure) {
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.CANCELED -> PersistenceWriteFailure.CANCELED
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.INVALID_INPUT -> PersistenceWriteFailure.INVALID_INPUT
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.MISSING -> PersistenceWriteFailure.MISSING
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.ALREADY_EXISTS -> PersistenceWriteFailure.ALREADY_EXISTS
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.AUTHENTICATION_FAILED -> PersistenceWriteFailure.AUTHENTICATION_FAILED
            com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.BACKUP_FAILED -> PersistenceWriteFailure.BACKUP_FAILED
            else -> PersistenceWriteFailure.IO_FAILURE
        })
}
