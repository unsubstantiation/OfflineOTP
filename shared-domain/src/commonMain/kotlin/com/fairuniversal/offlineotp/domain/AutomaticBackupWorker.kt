package com.fairuniversal.offlineotp.domain

/** Detached snapshot capability. materialize transfers an owned ciphertext buffer, never a key.
 * release drops remaining snapshot/credential/resource references on every path, including revoke.
 */
interface AutomaticBackupPayload {
    @Throws(Exception::class) fun materialize(): ByteArray
    fun dispose()
}
interface AutomaticBackupDestination {
    /** Borrowed ciphertext. The adapter must check admission at each mutation and verify readback
     * before retention; it must not retain the borrowed buffer beyond this synchronous call. */
    @Throws(Exception::class) fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean
}

/** Worker-executor confined orchestration, shared by all hosts. Queue delivery and lock-protected
 * handoff belong to adapters; this owner never publishes runtime/UI completion itself.
 */
class AutomaticBackupWorker {
    fun execute(payload: AutomaticBackupPayload, destination: AutomaticBackupDestination, admission: BackupWorkAdmission): Boolean {
        var encrypted: ByteArray? = null
        var saved = false
        try {
            if (admission.active()) {
                val bytes = payload.materialize()
                encrypted = bytes
                if (bytes.size in 1..VaultProtocol.MAX_DOCUMENT_BYTES && admission.active()) {
                    saved = destination.write(bytes, admission) && admission.active()
                }
            }
        } catch (_: Exception) { saved = false }
        finally {
            encrypted?.fill(0)
            try { payload.dispose() } catch (_: Exception) { saved = false }
        }
        return saved
    }

    override fun toString() = "AutomaticBackupWorker(redacted)"
}

interface AutomaticBackupExportSealer {
    @Throws(Exception::class) fun seal(password: String, document: String): ByteArray
}

/** One worker-owned snapshot. Full-copy buffers are detached at construction; no re-encryption.
 * Not thread safe: cancellation authority is supplied separately by the locked handoff adapter.
 */
class AutomaticBackupSnapshotPayload(document: String, password: String, vaultBytes: ByteArray?,
    private val sealer: AutomaticBackupExportSealer) : AutomaticBackupPayload {
    private var document: String? = document
    private var password: CharArray? = password.toCharArray()
    private var bytes: ByteArray? = vaultBytes?.copyOf()
    private val vaultCopy = vaultBytes != null
    private var consumed = false
    val fileExtension: String get() = if (vaultCopy) "offlineotp" else "aes"
    override fun materialize(): ByteArray {
        check(!consumed)
        consumed = true
        return if (vaultCopy) checkNotNull(bytes).also { bytes = null }
        else sealer.seal(checkNotNull(password).concatToString(), checkNotNull(document))
    }
    override fun dispose() {
        consumed = true; bytes?.fill(0); bytes = null; document = null; password?.fill('\u0000'); password = null
    }
    override fun toString() = "AutomaticBackupSnapshotPayload(redacted)"
}

/** Provider I/O only. readBack transfers an owned bounded buffer to the common verifier. */
interface AutomaticBackupDocument {
    @Throws(Exception::class) fun write(bytes: ByteArray, admission: BackupWorkAdmission): Boolean
    @Throws(Exception::class) fun readBack(): ByteArray
}

/** A provider's successful write is not evidence that it stored the supplied ciphertext.
 * Retention must only run after this destination and the worker both report success. */
class VerifiedAutomaticBackupDestination(private val document: AutomaticBackupDocument) : AutomaticBackupDestination {
    override fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean {
        if (!admission.active() || !document.write(encrypted, admission) || !admission.active()) return false
        val stored = document.readBack()
        return try { admission.active() && stored.contentEquals(encrypted) }
        finally { stored.fill(0) }
    }
}
