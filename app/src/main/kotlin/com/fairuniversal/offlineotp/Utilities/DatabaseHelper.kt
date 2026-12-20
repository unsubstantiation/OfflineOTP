/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.fairuniversal.offlineotp.Utilities

import android.content.Context

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson

import java.io.File
import java.io.IOException
import java.util.ArrayList
import java.util.UUID
import java.util.concurrent.CancellationException
import javax.crypto.SecretKey
import com.fairuniversal.offlineotp.domain.PersistenceCommitState
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.domain.PersistenceWriteFailure
import com.fairuniversal.offlineotp.domain.SessionFailure
import com.fairuniversal.offlineotp.domain.SessionLockReason

/** Authenticated, bounded vault file I/O and atomic settings-journal recovery. */
object DatabaseHelper {
    /** The lock every vault file transaction is serialized on; `Settings`/`KeyStoreHelper` share it. */
    @JvmField
    val DatabaseFileLock: Any = VaultSession.MutationLock

    const val TRANSACTION_ID = "vault_transaction_id"
    const val PENDING_FILE = "secrets.pending"

    private var saveAdmission = com.fairuniversal.offlineotp.domain.VaultMutationAdmission()
    private var persistence = com.fairuniversal.offlineotp.domain.VaultPersistenceExecutor(
        com.fairuniversal.offlineotp.domain.VaultCryptoEngine(JvmVaultCryptoPrimitives), saveAdmission)

    private var resetExecutor = com.fairuniversal.offlineotp.domain.VaultResetExecutor(saveAdmission)

    private var journalTransactions = com.fairuniversal.offlineotp.domain.JournalTransactionExecutor(saveAdmission)

    private fun store(context: Context, name: String) = object : com.fairuniversal.offlineotp.domain.PersistenceByteStore {
        private val target = file(context, name)
        override fun exists() = com.fairuniversal.offlineotp.domain.PersistenceFlag(FileHelper.exists(target))
        override fun hasPending() = com.fairuniversal.offlineotp.domain.PersistenceFlag(
            FileHelper.exists(file(context, PENDING_FILE)) || File(target.path + ".new").exists() || File(target.path + ".bak").exists())
        override fun read() = FileHelper.readFileToBytes(target)
        override fun writeAtomic(bytes: ByteArray) { FileHelper.writeBytesToFile(target, bytes) }
    }

    enum class Status { SUCCESS, MISSING, MISSING_KEY, AUTHENTICATION_FAILED, CORRUPT, IO_FAILURE }

    /** One-use wrapper around [VaultReadResult]; entry ownership transfers on [requireEntries]. */
    class LoadResult private constructor(private val result: VaultReadResult) : AutoCloseable {
        @JvmField
        val status: Status = statusOf((result as? VaultReadResult.Unavailable)?.error)

        fun isSuccess(): Boolean = result is VaultReadResult.Loaded

        fun requireEntries(): ArrayList<Entry> {
            if (!isSuccess()) throw VaultException.create(status)
            return (result as VaultReadResult.Loaded).takeEntries()
        }

        override fun close() {
            (result as? VaultReadResult.Loaded)?.close()
        }

        companion object {
            @JvmSynthetic
            internal fun create(result: VaultReadResult): LoadResult = LoadResult(result)
        }
    }

    /** Thrown when a caller accesses entries from an unavailable vault. */
    class VaultException private constructor(@JvmField val status: Status) :
        IllegalStateException("Vault unavailable: $status") {
        companion object {
            @JvmSynthetic
            internal fun create(status: Status): VaultException = VaultException(status)
        }
    }

    /** Maps [PersistenceReadFailure] to [Status]; `RECOVERY_REQUIRED` maps to `IO_FAILURE`. */
    private fun statusOf(error: PersistenceReadFailure?): Status = when (error) {
        null -> Status.SUCCESS
        PersistenceReadFailure.MISSING -> Status.MISSING
        PersistenceReadFailure.MISSING_KEY -> Status.MISSING_KEY
        PersistenceReadFailure.AUTHENTICATION_FAILED -> Status.AUTHENTICATION_FAILED
        PersistenceReadFailure.CORRUPT -> Status.CORRUPT
        PersistenceReadFailure.IO_FAILURE -> Status.IO_FAILURE
        PersistenceReadFailure.RECOVERY_REQUIRED -> Status.IO_FAILURE
    }

    private fun file(context: Context, name: String): File = File(context.getFilesDir(), name)

    private fun unavailable(error: PersistenceReadFailure): VaultReadResult = VaultReadResult.Unavailable(error)

    private fun rejected(error: PersistenceWriteFailure): VaultWriteResult = VaultWriteResult.Rejected(error)

    private fun recoveryRequired(state: PersistenceCommitState): VaultWriteResult {
        VaultSession.fail(SessionFailure.RECOVERY_REQUIRED)
        return VaultWriteResult.RecoveryRequired(state)
    }

    private fun readFailure(result: VaultReadResult.Unavailable): VaultWriteResult {
        if (result.error == PersistenceReadFailure.RECOVERY_REQUIRED) return recoveryRequired(PersistenceCommitState.UNKNOWN)
        return rejected(PersistenceWriteFailure.valueOf(result.error.name))
    }

    /** Used before key selection at startup. Journal contains ciphertext and a UUID, never raw keys. */
    @JvmStatic
    fun recoverPendingDatabase(context: Context): Boolean {
        synchronized(DatabaseFileLock) {
            return recoverPendingDatabaseLocked(context, null)
        }
    }

    /** Caller holds DatabaseFileLock. A live commit must promote its own journal, not just find no work. */
    private fun recoverPendingDatabaseLocked(context: Context, expectedId: String?): Boolean {
        return com.fairuniversal.offlineotp.domain.JournalRecoveryExecutor.recover(
            journalPort(context), expectedId, journalTransactions.blocked)
    }

    private fun journalPort(context: Context) = object : com.fairuniversal.offlineotp.domain.JournalRecoveryPort {
        private val pending = file(context, PENDING_FILE)
        private val database = file(context, Constants.FILENAME_DATABASE)
        override fun journalHasPendingWrite() = File(pending.path + ".new").exists() || File(pending.path + ".bak").exists()
        override fun journalExists() = FileHelper.exists(pending) || File(pending.path + ".new").exists()
        override fun readJournal() = FileHelper.readFileToBytes(pending)
        override fun committedId() = AppPreferences.getDefaultSharedPreferences(context)
            .getString(TRANSACTION_ID, "") ?: ""
        override fun writeVault(ciphertext: ByteArray) = FileHelper.writeBytesToFile(database, ciphertext)
        override fun readVault() = FileHelper.readFileToBytes(database)
        override fun deleteJournal() = FileHelper.delete(pending)
    }

    @JvmStatic
    fun readVault(context: Context, key: SecretKey?): VaultReadResult {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) return unavailable(PersistenceReadFailure.RECOVERY_REQUIRED)
            val database = file(context, Constants.FILENAME_DATABASE)
            val store = object : com.fairuniversal.offlineotp.domain.PersistenceByteStore {
                override fun exists() = com.fairuniversal.offlineotp.domain.PersistenceFlag(FileHelper.exists(database))
                override fun read() = FileHelper.readFileToBytes(database)
                override fun writeAtomic(bytes: ByteArray) { FileHelper.writeBytesToFile(database, bytes) }
            }
            val opened = com.fairuniversal.offlineotp.domain.VaultOpenExecutor().openWithKey(store, key?.let(::JvmVaultKeyDecryption))
            opened.failure?.let { return unavailable(it) }
            return try { VaultReadResult.Loaded(stringToEntries(checkNotNull(opened.document))) }
                catch (_: Exception) { unavailable(PersistenceReadFailure.CORRUPT) }
        }
    }

    @JvmStatic
    fun loadDatabaseResult(context: Context, key: SecretKey?): LoadResult =
        LoadResult.create(readVault(context, key))

    @JvmStatic
    fun loadDatabase(context: Context, key: SecretKey?): ArrayList<Entry> =
        loadDatabaseResult(context, key).requireEntries()

    @JvmStatic
    fun saveVault(context: Context, entries: ArrayList<Entry>?, key: SecretKey?): VaultWriteResult {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) return recoveryRequired(PersistenceCommitState.UNKNOWN)
            if (key == null) return rejected(if (FileHelper.exists(file(context, Constants.FILENAME_DATABASE)))
                PersistenceWriteFailure.MISSING_KEY else PersistenceWriteFailure.MISSING)
            return writeEntries(context, entries, key)
        }
    }

    /** Recognize the family even for unsupported headers: never send a copied vault to setup. */
    @JvmStatic
    fun hasPortableVault(context: Context): Boolean = synchronized(DatabaseFileLock) {
        try {
            android.util.AtomicFile(file(context, Constants.FILENAME_DATABASE)).openRead().use { input ->
                val prefix = ByteArray(8)
                var count = 0
                while (count < prefix.size) {
                    val read = input.read(prefix, count, prefix.size - count)
                    if (read <= 0) break
                    count += read
                }
                count == prefix.size && VaultContainer.isContainer(prefix)
            }
        } catch (_: Exception) { false }
    }

    /** Authenticate copied bytes without relying on another device's credential preferences. */
    @JvmStatic
    fun portableRecoveryKey(context: Context, password: String): SecretKey = synchronized(DatabaseFileLock) {
        if (!recoverPendingDatabase(context)) throw IOException("Vault recovery required")
        val bytes = FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE))
        try {
            val key = VaultContainer.deriveKey(password, VaultContainer.header(bytes))
            val plain = VaultContainer.openWithKey(key, bytes)
            plain.fill(0)
            key
        } finally { bytes.fill(0) }
    }

    /** Non-secret format capability for UI admission; writes still authenticate/recheck independently. */
    @JvmStatic
    fun isPortableVault(context: Context): Boolean = synchronized(DatabaseFileLock) {
        try {
            val bytes = FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE))
            if (!VaultContainer.isContainer(bytes)) false else { VaultContainer.header(bytes); true }
        } catch (_: Exception) { false }
    }

    /** Ciphertext-only full backup. Legacy/Keystore vaults must explicitly migrate first. */
    @JvmStatic
    fun vaultSnapshot(context: Context, key: SecretKey?): ByteArray {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) throw IOException("Vault recovery required")
            return com.fairuniversal.offlineotp.domain.VaultSnapshotExecutor().snapshotWithKey(
                store(context, Constants.FILENAME_DATABASE), JvmVaultKeyDecryption(requireNotNull(key)))
        }
    }

    /** Explicit password-vault migration; never runs on open/save or on a device-only key. */
    @JvmStatic
    fun migrateToContainer(context: Context, password: String, key: SecretKey?, permitted: () -> Boolean): VaultWriteResult {
        if (password.isEmpty() || password.length > InputPolicy.MAX_TEXT_CHARS) return rejected(PersistenceWriteFailure.INVALID_INPUT)
        synchronized(DatabaseFileLock) {
            if (!permitted()) return rejected(PersistenceWriteFailure.CANCELED)
            if (!recoverPendingDatabase(context)) return recoveryRequired(PersistenceCommitState.UNKNOWN)
            if (key == null) return rejected(PersistenceWriteFailure.MISSING_KEY)
            try {
                val settings = Settings(context)
                val source = object : com.fairuniversal.offlineotp.domain.VaultCredentialSettingsSource {
                    override fun strings(): Map<String, String> {
                        val salt = settings.getSalt()
                        return try { mapOf("auth_kdf" to settings.getAuthKdf(),
                            "auth_salt" to java.util.Base64.getUrlEncoder().encodeToString(salt),
                            "auth_credentials" to settings.getAuthCredentials()) }
                        finally { salt.fill(0) }
                    }
                    override fun integers() = mapOf("auth_memory_kib" to settings.getAuthMemoryKiB().toLong(),
                        "auth_iterations" to settings.getIterations().toLong(),
                        "auth_parallelism" to settings.getAuthParallelism().toLong())
                }
                val operations = com.fairuniversal.offlineotp.domain.VaultPasswordOperations(
                    com.fairuniversal.offlineotp.domain.VaultCryptoEngine(JvmVaultCryptoPrimitives),
                    com.fairuniversal.offlineotp.domain.VaultPasswordCredentials(JvmVaultPasswordDerivation), persistence)
                val result = operations.convertWithSessionKey(password,
                    store(context, Constants.FILENAME_DATABASE), store(context, Constants.FILENAME_DATABASE_BACKUP),
                    source, JvmVaultKeyDecryption(key),
                    settings.getEncryption() == Constants.EncryptionType.PASSWORD && settings.getAuthMethod() == Constants.AuthMethod.PASSWORD,
                    permitted)
                try {
                    result.readFailure?.let { return rejected(PersistenceWriteFailure.valueOf(it.name)) }
                    return when (result.failure) {
                        null -> VaultWriteResult.Saved
                        com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.RECOVERY_REQUIRED -> recoveryRequired(PersistenceCommitState.UNKNOWN)
                        com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.CANCELED -> rejected(PersistenceWriteFailure.CANCELED)
                        com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.BACKUP_FAILED -> rejected(PersistenceWriteFailure.BACKUP_FAILED)
                        com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.AUTHENTICATION_FAILED -> rejected(PersistenceWriteFailure.AUTHENTICATION_FAILED)
                        com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.INVALID_INPUT -> rejected(PersistenceWriteFailure.INVALID_INPUT)
                        else -> rejected(PersistenceWriteFailure.IO_FAILURE)
                    }
                } finally { result.destroy() }
            } catch (_: IllegalArgumentException) { return rejected(PersistenceWriteFailure.INVALID_INPUT) }
            catch (_: Exception) { return rejected(PersistenceWriteFailure.IO_FAILURE) }
        }
    }

    /** Legacy boolean adapter: only fully acknowledged writes count as success. */
    @JvmStatic
    fun saveDatabase(context: Context, entries: ArrayList<Entry>?, key: SecretKey?): Boolean =
        saveVault(context, entries, key) is VaultWriteResult.Saved

    private fun writeEntries(context: Context, entries: ArrayList<Entry>?, key: SecretKey?): VaultWriteResult {
        if (key == null) return rejected(PersistenceWriteFailure.MISSING_KEY)
        return try {
            val result = persistence.saveWithKey(entriesToString(entries), JvmVaultKeyEncryption(key),
                store(context, Constants.FILENAME_DATABASE), store(context, Constants.FILENAME_DATABASE_BACKUP))
            when (result.failure) {
                null -> VaultWriteResult.Saved
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.RECOVERY_REQUIRED -> recoveryRequired(PersistenceCommitState.UNKNOWN)
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.INVALID_INPUT -> rejected(PersistenceWriteFailure.INVALID_INPUT)
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.AUTHENTICATION_FAILED -> rejected(PersistenceWriteFailure.AUTHENTICATION_FAILED)
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.MISSING -> rejected(PersistenceWriteFailure.MISSING)
                else -> rejected(PersistenceWriteFailure.IO_FAILURE)
            }
        } catch (_: VaultException) { rejected(PersistenceWriteFailure.INVALID_INPUT) }
        catch (_: IllegalArgumentException) { rejected(PersistenceWriteFailure.INVALID_INPUT) }
        catch (_: Exception) { rejected(PersistenceWriteFailure.IO_FAILURE) }
    }

    /** Legacy metadata callback: false means UNKNOWN, not guaranteed rollback. */
    fun interface SettingsCommit {
        fun commit(transactionId: String): Boolean
    }

    fun interface VaultSettingsCommit {
        fun commit(transactionId: String): VaultCommitDecision
    }

    @JvmStatic
    fun changeEncryption(context: Context, oldKey: SecretKey?, newKey: SecretKey?, initialize: Boolean,
                         commit: SettingsCommit): Boolean {
        return changeVaultEncryption(context, oldKey, newKey, initialize) { id ->
            try {
                VaultCommitDecision.fromCommit(commit.commit(id))
            } catch (canceled: CancellationException) {
                VaultCommitDecision.CANCELED
            }
        } is VaultWriteResult.Saved
    }

    /** Ciphertext -> explicit metadata decision/UUID -> promotion; ambiguous commits quarantine writes. */
    @JvmStatic
    fun changeVaultEncryption(context: Context, oldKey: SecretKey?, newKey: SecretKey?, initialize: Boolean,
                              commit: VaultSettingsCommit): VaultWriteResult =
        changeVaultEncryptionWithEntries(context, oldKey, newKey, initialize, null, commit)

    /** Creates or rekeys a vault, optionally using decoded entries for first-run restore. */
    @JvmStatic
    fun changeVaultEncryptionWithEntries(context: Context, oldKey: SecretKey?, newKey: SecretKey?,
                                         initialize: Boolean, initialEntries: ArrayList<Entry>?,
                                         commit: VaultSettingsCommit): VaultWriteResult {
        return changeVaultEncryptionWithContainer(context, oldKey, newKey, initialize, initialEntries, null, commit)
    }

    /** Header and encrypted payload are staged together before any metadata change. */
    @JvmStatic
    fun changeVaultEncryptionWithContainer(context: Context, oldKey: SecretKey?, newKey: SecretKey?,
                                           initialize: Boolean, initialEntries: ArrayList<Entry>?,
                                           header: VaultContainer.Header?, commit: VaultSettingsCommit): VaultWriteResult {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) return recoveryRequired(PersistenceCommitState.UNKNOWN)
            if (newKey == null) return rejected(PersistenceWriteFailure.MISSING_KEY)
            val headerBytes = header?.bytes
            try {
                val port = object : com.fairuniversal.offlineotp.domain.JournalTransactionPort,
                    com.fairuniversal.offlineotp.domain.JournalRecoveryPort by journalPort(context) {
                    override fun writeJournal(bytes: ByteArray) = FileHelper.writeBytesToFile(file(context, PENDING_FILE), bytes)
                    override fun commitMetadata(transactionId: String) = commit.commit(transactionId).portable()
                }
                val result = persistence.changeKeyWithJournal(initialize,
                    if (initialize) entriesToString(initialEntries ?: ArrayList()) else null,
                    oldKey?.let { JvmVaultKeyDecryption(it) }, JvmVaultKeyEncryption(newKey), headerBytes,
                    store(context, Constants.FILENAME_DATABASE), store(context, Constants.FILENAME_DATABASE_BACKUP),
                    journalTransactions, port, UUID.randomUUID().toString())
                result.readFailure?.let { return rejected(PersistenceWriteFailure.valueOf(it.name)) }
                return when (result.failure) {
                    null -> VaultWriteResult.Saved
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.RECOVERY_REQUIRED ->
                        recoveryRequired(if (result.metadataCommitted) PersistenceCommitState.COMMITTED else PersistenceCommitState.UNKNOWN)
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.ALREADY_EXISTS -> rejected(PersistenceWriteFailure.ALREADY_EXISTS)
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.MISSING -> rejected(PersistenceWriteFailure.MISSING)
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.AUTHENTICATION_FAILED ->
                        rejected(if (oldKey == null && !initialize) PersistenceWriteFailure.MISSING_KEY else PersistenceWriteFailure.AUTHENTICATION_FAILED)
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.BACKUP_FAILED -> rejected(PersistenceWriteFailure.BACKUP_FAILED)
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.CANCELED -> rejected(PersistenceWriteFailure.CANCELED)
                    com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.INVALID_INPUT -> rejected(PersistenceWriteFailure.INVALID_INPUT)
                    else -> rejected(PersistenceWriteFailure.IO_FAILURE)
                }
            } catch (_: IllegalArgumentException) { return rejected(PersistenceWriteFailure.INVALID_INPUT) }
            catch (_: VaultException) { return rejected(PersistenceWriteFailure.INVALID_INPUT) }
            catch (_: Exception) { return rejected(PersistenceWriteFailure.IO_FAILURE) }
            finally { headerBytes?.fill(0) }
        }
    }

    @JvmStatic
    fun canInitialize(context: Context): Boolean {
        synchronized(DatabaseFileLock) {
            return recoverPendingDatabase(context) && persistence.canInitialize(
                store(context, Constants.FILENAME_DATABASE), store(context, Constants.FILENAME_DATABASE_BACKUP))
        }
    }

    /** Explicit destructive operation, serialized with migration and backup operations. */
    @JvmStatic
    fun wipeDatabase(context: Context) {
        VaultSession.lock(SessionLockReason.RESET)
        synchronized(DatabaseFileLock) {
            if (journalTransactions.inProgress) throw IOException("Vault transaction in progress")
            val complete = resetExecutor.reset(object : com.fairuniversal.offlineotp.domain.VaultResetPort {
                private fun target(kind: com.fairuniversal.offlineotp.domain.VaultResetFile) = file(context, when (kind) {
                    com.fairuniversal.offlineotp.domain.VaultResetFile.VAULT -> Constants.FILENAME_DATABASE
                    com.fairuniversal.offlineotp.domain.VaultResetFile.BACKUP -> Constants.FILENAME_DATABASE_BACKUP
                    com.fairuniversal.offlineotp.domain.VaultResetFile.JOURNAL -> PENDING_FILE
                })
                override fun invalidateHardware() = HardwareUnlockStore.clearAfterReset(context)
                override fun invalidateBiometric() = BiometricKeyStore.clearAfterReset(context)
                override fun delete(file: com.fairuniversal.offlineotp.domain.VaultResetFile) = FileHelper.delete(target(file))
                override fun exists(file: com.fairuniversal.offlineotp.domain.VaultResetFile): Boolean {
                    val path = target(file)
                    return FileHelper.exists(path) || File(path.path + ".new").exists()
                }
                override fun clearPendingBackup() {
                    check(PendingAutomaticBackup.clear(context)) { "Pending backup reset not acknowledged" }
                    check(PendingAutomaticBackup.read(context) == null) { "Pending backup survived reset" }
                }
            })
            if (!complete) throw IOException("Vault reset incomplete; recovery required")
            saveAdmission = com.fairuniversal.offlineotp.domain.VaultMutationAdmission()
            resetExecutor = com.fairuniversal.offlineotp.domain.VaultResetExecutor(saveAdmission)
            journalTransactions = com.fairuniversal.offlineotp.domain.JournalTransactionExecutor(saveAdmission)
            persistence = com.fairuniversal.offlineotp.domain.VaultPersistenceExecutor(
                com.fairuniversal.offlineotp.domain.VaultCryptoEngine(JvmVaultCryptoPrimitives), saveAdmission)
        }
    }

    /** Bounded all-or-nothing writer: any per-entry failure becomes a corrupt-vault result. The
     *  portable encoding lives in core [VaultJson]; only the legacy exception translation stays here. */
    @JvmStatic
    fun entriesToString(entries: ArrayList<Entry>?): String =
        try {
            VaultJson.entriesToString(entries)
        } catch (error: VaultJson.MalformedVaultException) {
            throw VaultException.create(Status.CORRUPT)
        }

    /** All-or-nothing parser. Never return a prefix of a malformed backup. Delegates to core [VaultJson]. */
    @JvmStatic
    fun stringToEntries(data: String?): ArrayList<Entry> =
        try {
            VaultJson.stringToEntries(data)
        } catch (error: VaultJson.MalformedVaultException) {
            throw VaultException.create(Status.CORRUPT)
        }
}
