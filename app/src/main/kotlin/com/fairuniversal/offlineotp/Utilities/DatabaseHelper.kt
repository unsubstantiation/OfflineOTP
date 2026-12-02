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
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Arrays
import java.util.UUID
import java.util.concurrent.CancellationException
import javax.crypto.BadPaddingException
import javax.crypto.SecretKey

/** Authenticated, bounded vault file I/O and atomic settings-journal recovery. */
object DatabaseHelper {
    /** The lock every vault file transaction is serialized on; `Settings`/`KeyStoreHelper` share it. */
    @JvmField
    val DatabaseFileLock: Any = VaultSession.MutationLock

    const val TRANSACTION_ID = "vault_transaction_id"
    const val PENDING_FILE = "secrets.pending"

    // A failed preference commit leaves process memory ambiguous. Require restart.
    private var transactionPoisoned = false

    private var saveAdmission = com.fairuniversal.offlineotp.domain.VaultMutationAdmission()
    private var persistence = com.fairuniversal.offlineotp.domain.VaultPersistenceExecutor(
        com.fairuniversal.offlineotp.domain.VaultCryptoEngine(JvmVaultCryptoPrimitives), saveAdmission)

    private fun store(context: Context, name: String) = object : com.fairuniversal.offlineotp.domain.PersistenceByteStore {
        private val target = file(context, name)
        override fun exists() = com.fairuniversal.offlineotp.domain.PersistenceFlag(FileHelper.exists(target))
        override fun hasPending() = com.fairuniversal.offlineotp.domain.PersistenceFlag(
            FileHelper.exists(file(context, PENDING_FILE)) || File(target.path + ".new").exists() || File(target.path + ".bak").exists())
        override fun read() = FileHelper.readFileToBytes(target)
        override fun writeAtomic(bytes: ByteArray) { FileHelper.writeBytesToFile(target, bytes) }
    }

    // DatabaseFileLock is reentrant. Settings construction (or a preference listener) inside a
    // metadata callback must not mistake the live journal for an abandoned startup transaction.
    // Accessed only under DatabaseFileLock; other threads already wait for the transaction.
    private var metadataCommitInProgress = false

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

    /** Maps [VaultReadError] to [Status]; `RECOVERY_REQUIRED` maps to `IO_FAILURE`. */
    private fun statusOf(error: VaultReadError?): Status = when (error) {
        null -> Status.SUCCESS
        VaultReadError.MISSING -> Status.MISSING
        VaultReadError.MISSING_KEY -> Status.MISSING_KEY
        VaultReadError.AUTHENTICATION_FAILED -> Status.AUTHENTICATION_FAILED
        VaultReadError.CORRUPT -> Status.CORRUPT
        VaultReadError.IO_FAILURE -> Status.IO_FAILURE
        VaultReadError.RECOVERY_REQUIRED -> Status.IO_FAILURE
    }

    private fun file(context: Context, name: String): File = File(context.getFilesDir(), name)

    private fun unavailable(error: VaultReadError): VaultReadResult = VaultReadResult.Unavailable(error)

    private fun rejected(error: VaultWriteError): VaultWriteResult = VaultWriteResult.Rejected(error)

    private fun recoveryRequired(state: VaultCommitState): VaultWriteResult {
        VaultSession.fail(SessionFailure.RECOVERY_REQUIRED)
        return VaultWriteResult.RecoveryRequired(state)
    }

    private fun readFailure(result: VaultReadResult.Unavailable): VaultWriteResult {
        if (result.error == VaultReadError.RECOVERY_REQUIRED) return recoveryRequired(VaultCommitState.UNKNOWN)
        return rejected(VaultWriteError.valueOf(result.error.name))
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
        if (transactionPoisoned || saveAdmission.blocked) return false
        if (metadataCommitInProgress) return false
        val pending = file(context, PENDING_FILE)
        if (!FileHelper.exists(pending)) return expectedId == null
        return try {
            val staged = FileHelper.readFileToBytes(pending)
            if (staged.size < 36 + 28) return false
            val id = String(staged, 0, 36, StandardCharsets.US_ASCII)
            val committed = AppPreferences.getDefaultSharedPreferences(context)
                .getString(TRANSACTION_ID, "") ?: ""
            val action = com.fairuniversal.offlineotp.domain.PersistenceRecoveryPolicy.journal(
                true, true, id == committed, expectedId != null, id == expectedId, false)
            if (action == com.fairuniversal.offlineotp.domain.JournalAction.BLOCK) return false
            if (action == com.fairuniversal.offlineotp.domain.JournalAction.PROMOTE) {
                // Preferences committed first. Finish promotion after a crash/write failure.
                FileHelper.writeBytesToFile(file(context, Constants.FILENAME_DATABASE),
                    Arrays.copyOfRange(staged, 36, staged.size))
            }
            // An uncommitted staged write is not authoritative; keep the old vault.
            FileHelper.delete(pending)
            true
        } catch (error: IOException) {
            false
        } catch (error: RuntimeException) {
            false
        }
    }

    @JvmStatic
    fun readVault(context: Context, key: SecretKey?): VaultReadResult {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) return unavailable(VaultReadError.RECOVERY_REQUIRED)
            val database = file(context, Constants.FILENAME_DATABASE)
            val store = object : com.fairuniversal.offlineotp.domain.PersistenceByteStore {
                override fun exists() = com.fairuniversal.offlineotp.domain.PersistenceFlag(FileHelper.exists(database))
                override fun read() = FileHelper.readFileToBytes(database)
                override fun writeAtomic(bytes: ByteArray) { FileHelper.writeBytesToFile(database, bytes) }
            }
            val opened = com.fairuniversal.offlineotp.domain.VaultOpenExecutor().openWithKey(store, key?.let(::JvmVaultKeyDecryption))
            opened.failure?.let { return unavailable(it) }
            return try { VaultReadResult.Loaded(stringToEntries(checkNotNull(opened.document))) }
                catch (_: Exception) { unavailable(VaultReadError.CORRUPT) }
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
            if (!recoverPendingDatabase(context)) return recoveryRequired(VaultCommitState.UNKNOWN)
            if (key == null) return rejected(if (FileHelper.exists(file(context, Constants.FILENAME_DATABASE)))
                VaultWriteError.MISSING_KEY else VaultWriteError.MISSING)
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
            val bytes = FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE))
            require(VaultContainer.isContainer(bytes)) { "Legacy vault requires password migration" }
            VaultContainer.openWithKey(requireNotNull(key), bytes).fill(0)
            return bytes
        }
    }

    /** Explicit password-vault migration; never runs on open/save or on a device-only key. */
    @JvmStatic
    fun migrateToContainer(context: Context, password: String, key: SecretKey?, permitted: () -> Boolean): VaultWriteResult {
        if (password.isEmpty() || password.length > InputPolicy.MAX_TEXT_CHARS) return rejected(VaultWriteError.INVALID_INPUT)
        synchronized(DatabaseFileLock) {
            if (!permitted()) return rejected(VaultWriteError.CANCELED)
            if (!recoverPendingDatabase(context)) return recoveryRequired(VaultCommitState.UNKNOWN)
            if (key == null) return rejected(VaultWriteError.MISSING_KEY)
            var plaintext: ByteArray? = null
            var derived: EncryptionHelper.PBKDF2Credentials? = null
            try {
                val settings = Settings(context)
                if (settings.getEncryption() != Constants.EncryptionType.PASSWORD || settings.getAuthMethod() != Constants.AuthMethod.PASSWORD)
                    return rejected(VaultWriteError.INVALID_INPUT)
                val original = FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE))
                if (VaultContainer.isContainer(original)) {
                    plaintext = VaultContainer.open(password, original)
                    VaultContainer.openWithKey(key, original).fill(0)
                    return VaultWriteResult.Saved
                }
                val credentials = settings.deriveVaultCredentials(password); derived = credentials
                val header = VaultContainer.fromParameters(settings.getAuthKdf(), settings.getSalt(), settings.getAuthMemoryKiB(),
                    settings.getIterations(), settings.getAuthParallelism())
                val current = requireNotNull(key.encoded)
                try { if (!java.security.MessageDigest.isEqual(current, credentials.key)) return rejected(VaultWriteError.AUTHENTICATION_FAILED) }
                finally { current.fill(0) }
                plaintext = EncryptionHelper.decrypt(key, original)
                val migrated = VaultContainer.seal(key, header, plaintext)
                VaultContainer.open(password, migrated).fill(0)
                val workflow = com.fairuniversal.offlineotp.domain.PersistenceWorkflow(true, false)
                if (!workflow.verified(permitted())) return rejected(VaultWriteError.CANCELED)
                try { FileHelper.writeBytesToFile(file(context, Constants.FILENAME_DATABASE_BACKUP), original) }
                catch (_: Exception) { return rejected(VaultWriteError.BACKUP_FAILED) }
                check(workflow.backedUp())
                if (!workflow.beginPromotion(permitted())) return rejected(VaultWriteError.CANCELED)
                FileHelper.writeBytesToFile(file(context, Constants.FILENAME_DATABASE), migrated)
                check(workflow.promoted())
                return VaultWriteResult.Saved
            } catch (_: BadPaddingException) { return rejected(VaultWriteError.AUTHENTICATION_FAILED) }
            catch (_: IllegalArgumentException) { return rejected(VaultWriteError.INVALID_INPUT) }
            catch (_: Exception) { return rejected(VaultWriteError.IO_FAILURE) }
            finally { plaintext?.fill(0); derived?.key?.fill(0); derived?.password?.fill(0) }
        }
    }

    /** Legacy boolean adapter: only fully acknowledged writes count as success. */
    @JvmStatic
    fun saveDatabase(context: Context, entries: ArrayList<Entry>?, key: SecretKey?): Boolean =
        saveVault(context, entries, key) is VaultWriteResult.Saved

    // Null entries are rejected inside entriesToString after the existing vault is verified.
    private fun encryptedEntries(entries: ArrayList<Entry>?, key: SecretKey?, header: VaultContainer.Header? = null): ByteArray {
        if (key == null) throw IllegalArgumentException("Missing vault key")
        val plain = entriesToString(entries).toByteArray(StandardCharsets.UTF_8)
        try {
            // Leave room for nonce/tag plus the 36-byte staged transaction UUID.
            if (plain.size > BoundedInputReader.MAX_DOCUMENT_BYTES - 64)
                throw IllegalArgumentException("Vault too large")
            return if (header != null) VaultContainer.seal(key, header, plain) else EncryptionHelper.encrypt(key, plain)
        } finally {
            Arrays.fill(plain, 0.toByte())
        }
    }

    private fun writeEntries(context: Context, entries: ArrayList<Entry>?, key: SecretKey?): VaultWriteResult {
        if (key == null) return rejected(VaultWriteError.MISSING_KEY)
        return try {
            val result = persistence.saveWithKey(entriesToString(entries), JvmVaultKeyEncryption(key),
                store(context, Constants.FILENAME_DATABASE), store(context, Constants.FILENAME_DATABASE_BACKUP))
            when (result.failure) {
                null -> VaultWriteResult.Saved
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.RECOVERY_REQUIRED -> recoveryRequired(VaultCommitState.UNKNOWN)
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.INVALID_INPUT -> rejected(VaultWriteError.INVALID_INPUT)
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.AUTHENTICATION_FAILED -> rejected(VaultWriteError.AUTHENTICATION_FAILED)
                com.fairuniversal.offlineotp.domain.PersistenceExecutionFailure.MISSING -> rejected(VaultWriteError.MISSING)
                else -> rejected(VaultWriteError.IO_FAILURE)
            }
        } catch (_: VaultException) { rejected(VaultWriteError.INVALID_INPUT) }
        catch (_: IllegalArgumentException) { rejected(VaultWriteError.INVALID_INPUT) }
        catch (_: Exception) { rejected(VaultWriteError.IO_FAILURE) }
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
            if (!recoverPendingDatabase(context)) return recoveryRequired(VaultCommitState.UNKNOWN)
            if (newKey == null) return rejected(VaultWriteError.MISSING_KEY)
            var entries: ArrayList<Entry>
            if (initialize) {
                if (FileHelper.exists(file(context, Constants.FILENAME_DATABASE))
                    || FileHelper.exists(file(context, Constants.FILENAME_DATABASE_BACKUP)))
                    return rejected(VaultWriteError.ALREADY_EXISTS)
                entries = initialEntries?.let { source -> ArrayList(source.map { it.detachedCopy() }) }
                    ?: ArrayList()
            } else {
                val read = readVault(context, oldKey)
                if (read is VaultReadResult.Unavailable) return readFailure(read)
                entries = (read as VaultReadResult.Loaded).takeEntries()
                if (!backupDatabase(context)) {
                    for (entry in entries) entry.destroy()
                    return rejected(VaultWriteError.BACKUP_FAILED)
                }
            }
            try {
                // An existing container may never silently downgrade to a device-only/raw file.
                if (!initialize && header == null && VaultContainer.isContainer(
                        FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE))))
                    return rejected(VaultWriteError.INVALID_INPUT)
                val encrypted = encryptedEntries(entries, newKey, header)
                (if (header != null) VaultContainer.openWithKey(newKey, encrypted)
                    else EncryptionHelper.decrypt(newKey, encrypted)).fill(0)
                val workflow = com.fairuniversal.offlineotp.domain.PersistenceWorkflow(!initialize, true)
                check(workflow.verified(true))
                if (!initialize) check(workflow.backedUp())
                val id = UUID.randomUUID().toString()
                val staged = ByteArray(36 + encrypted.size)
                System.arraycopy(id.toByteArray(StandardCharsets.US_ASCII), 0, staged, 0, 36)
                System.arraycopy(encrypted, 0, staged, 36, encrypted.size)
                FileHelper.writeBytesToFile(file(context, PENDING_FILE), staged)
                check(workflow.staged())
                val decision = try {
                    metadataCommitInProgress = true
                    commit.commit(id)
                } catch (unknown: Exception) {
                    VaultCommitDecision.UNKNOWN
                } finally {
                    metadataCommitInProgress = false
                }
                val marker = try {
                    AppPreferences.getDefaultSharedPreferences(context).getString(TRANSACTION_ID, "")
                } catch (unknown: RuntimeException) {
                    transactionPoisoned = true
                    return recoveryRequired(VaultCommitState.UNKNOWN)
                }
                val promote = workflow.metadataCommitted(decision.portable(), id == marker)
                if (workflow.phase == com.fairuniversal.offlineotp.domain.PersistencePhase.CANCELED) {
                    // Contract: CANCELED must be returned before any metadata mutation.
                    return rejected(VaultWriteError.CANCELED)
                }
                if (!promote) {
                    transactionPoisoned = true
                    return recoveryRequired(VaultCommitState.UNKNOWN)
                }
                return if (recoverPendingDatabaseLocked(context, id)) {
                    check(workflow.promoted()); VaultWriteResult.Saved
                } else {
                    workflow.promotionFailed(); recoveryRequired(VaultCommitState.COMMITTED)
                }
            } catch (error: IllegalArgumentException) {
                return rejected(VaultWriteError.INVALID_INPUT)
            } catch (error: VaultException) {
                return rejected(VaultWriteError.INVALID_INPUT)
            } catch (error: Exception) {
                return rejected(VaultWriteError.IO_FAILURE)
            } finally {
                for (entry in entries) entry.destroy()
            }
        }
    }

    @JvmStatic
    fun canInitialize(context: Context): Boolean {
        synchronized(DatabaseFileLock) {
            return recoverPendingDatabase(context)
                && com.fairuniversal.offlineotp.domain.PersistenceRecoveryPolicy.canInitialize(
                    FileHelper.exists(file(context, Constants.FILENAME_DATABASE)),
                    FileHelper.exists(file(context, Constants.FILENAME_DATABASE_BACKUP)),
                    FileHelper.exists(file(context, PENDING_FILE)))
        }
    }

    @JvmStatic
    fun backupDatabase(context: Context): Boolean {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) return false
            return try {
                FileHelper.writeBytesToFile(file(context, Constants.FILENAME_DATABASE_BACKUP),
                    FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE)))
                true
            } catch (error: IOException) {
                false
            } catch (error: RuntimeException) {
                false
            }
        }
    }

    @JvmStatic
    fun restoreDatabaseBackup(context: Context): Boolean {
        synchronized(DatabaseFileLock) {
            if (!recoverPendingDatabase(context)) return false
            return try {
                FileHelper.writeBytesToFile(file(context, Constants.FILENAME_DATABASE),
                    FileHelper.readFileToBytes(file(context, Constants.FILENAME_DATABASE_BACKUP)))
                true
            } catch (error: IOException) {
                false
            } catch (error: RuntimeException) {
                false
            }
        }
    }

    /** Explicit destructive operation, serialized with migration and backup operations. */
    @JvmStatic
    fun wipeDatabase(context: Context) {
        VaultSession.lock(SessionLockReason.RESET)
        synchronized(DatabaseFileLock) {
            // Invalidate shortcuts even if a subsequent file deletion fails partway through.
            HardwareUnlockStore.clearAfterReset(context)
            BiometricKeyStore.clearAfterReset(context)
            for (name in arrayOf(Constants.FILENAME_DATABASE, Constants.FILENAME_DATABASE_BACKUP, PENDING_FILE)) {
                FileHelper.delete(file(context, name))
            }
            try { PendingAutomaticBackup.clear(context) } catch (_: RuntimeException) { }
            transactionPoisoned = false
            saveAdmission = com.fairuniversal.offlineotp.domain.VaultMutationAdmission()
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
