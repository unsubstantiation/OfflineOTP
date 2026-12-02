package com.fairuniversal.offlineotp.domain

/** Serialized by the caller across the entire recovery. Reads return owned buffers.
 * Marker equality authorizes journal publication, never authentication or session activation. */
interface JournalRecoveryPort {
    /** Sidecar-free stores return false; atomic stores must report unfinished staging/rollback. */
    fun journalHasPendingWrite(): Boolean = false
    fun journalExists(): Boolean
    /** Must bound allocation before reading untrusted files. */
    fun readJournal(): ByteArray
    fun committedId(): String
    fun writeVault(ciphertext: ByteArray)
    fun readVault(): ByteArray
    fun deleteJournal()
}

/** Android metadata journal: canonical UUID ASCII prefix followed by encrypted vault bytes.
 * Does not decrypt: startup must reconcile metadata before selecting the key. */
object JournalRecoveryExecutor {
    // Matches Android bounded private-file reads, including container/journal framing.
    const val MAX_JOURNAL_BYTES = 16 * 1024 * 1024 + 1024
    fun recover(port: JournalRecoveryPort, expectedId: String?, blocked: Boolean): Boolean {
        if (blocked) return false
        var journal: ByteArray? = null
        var payload: ByteArray? = null
        var readback: ByteArray? = null
        return try {
            if (port.journalHasPendingWrite()) return false
            if (!port.journalExists()) return expectedId == null
            val bytes = port.readJournal().also { journal = it }
            if (bytes.size !in (36 + 28)..MAX_JOURNAL_BYTES) return false
            // Validate before decoding: non-ASCII replacement must never turn into an equality token.
            for (i in 0 until 36) {
                val c = bytes[i].toInt()
                if (i == 8 || i == 13 || i == 18 || i == 23) {
                    if (c != 45) return false
                } else if (c !in 48..57 && c !in 97..102) return false
            }
            val id = bytes.decodeToString(0, 36)
            when (PersistenceRecoveryPolicy.journal(true, true, id == port.committedId(),
                expectedId != null, id == expectedId, false)) {
                JournalAction.BLOCK -> return false
                JournalAction.PROMOTE -> {
                    val candidate = bytes.copyOfRange(36, bytes.size).also { payload = it }
                    port.writeVault(candidate)
                    val actual = port.readVault().also { readback = it }
                    if (!candidate.contentEquals(actual)) return false
                }
                JournalAction.DISCARD -> Unit
                JournalAction.NONE -> return false
            }
            port.deleteJournal()
            !port.journalExists()
        } catch (_: Exception) {
            false
        } finally {
            journal?.fill(0)
            payload?.fill(0)
            readback?.fill(0)
        }
    }
}

interface JournalTransactionPort : JournalRecoveryPort {
    fun writeJournal(bytes: ByteArray)
    fun commitMetadata(transactionId: String): PersistenceCommit
}
enum class JournalTransactionResult { SAVED, CANCELED, INVALID_INPUT, RECOVERY_UNKNOWN, RECOVERY_COMMITTED }

/** Publishes an already verified candidate after the caller has preserved its backup.
 * No key/session authority is inferred here. Caller must serialize the whole preparation and
 * publication operation. This owner excludes reentrant callbacks and shares save quarantine. */
class JournalTransactionExecutor(private val admission: VaultMutationAdmission) {
    private var active = false
    val inProgress: Boolean get() = active
    val blocked: Boolean get() = active || admission.blocked

    fun publish(port: JournalTransactionPort, id: String, candidate: ByteArray): JournalTransactionResult {
        if (blocked) return JournalTransactionResult.RECOVERY_UNKNOWN
        val prefix = id.encodeToByteArray()
        if (prefix.size != 36 || candidate.size !in 28..(JournalRecoveryExecutor.MAX_JOURNAL_BYTES - 36))
            return JournalTransactionResult.INVALID_INPUT
        for (i in prefix.indices) {
            val c = prefix[i].toInt()
            if (i == 8 || i == 13 || i == 18 || i == 23) {
                if (c != 45) return JournalTransactionResult.INVALID_INPUT
            } else if (c !in 48..57 && c !in 97..102) return JournalTransactionResult.INVALID_INPUT
        }
        active = true
        var staged: ByteArray? = null
        var committed = false
        try {
            if (port.journalHasPendingWrite() || port.journalExists()) return uncertain(false)
            val bytes = (prefix + candidate).also { staged = it }
            port.writeJournal(bytes)
            if (port.journalHasPendingWrite()) return uncertain(false)
            val actual = port.readJournal()
            try { if (!bytes.contentEquals(actual)) return uncertain(false) }
            finally { actual.fill(0) }
            if (port.journalHasPendingWrite()) return uncertain(false)
            val decision = try { port.commitMetadata(id) } catch (_: Exception) { PersistenceCommit.UNKNOWN }
            val matches = id == port.committedId()
            if (decision == PersistenceCommit.CANCELED && !matches) {
                // No metadata was changed by contract. Retain the journal for startup discard.
                return JournalTransactionResult.CANCELED
            }
            if (decision != PersistenceCommit.COMMITTED || !matches) return uncertain(false)
            committed = true
            return if (JournalRecoveryExecutor.recover(port, id, false)) JournalTransactionResult.SAVED
                else uncertain(true)
        } catch (_: Exception) {
            return uncertain(committed)
        } finally {
            staged?.fill(0)
            prefix.fill(0)
            active = false
        }
    }
    private fun uncertain(committed: Boolean): JournalTransactionResult {
        admission.quarantine()
        return if (committed) JournalTransactionResult.RECOVERY_COMMITTED else JournalTransactionResult.RECOVERY_UNKNOWN
    }
}
