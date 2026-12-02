package com.fairuniversal.offlineotp.domain

/** Operation-scoped crypto/storage capabilities. seal authenticates any existing container header
 * before preserving it. All returned buffers are fresh and owned by the common caller. */
interface VaultSavePort {
    @Throws(Exception::class) fun seal(plaintext: ByteArray): ByteArray
    @Throws(Exception::class) fun open(candidate: ByteArray): ByteArray
    @Throws(Exception::class) fun writeAtomic(candidate: ByteArray)
    @Throws(Exception::class) fun read(): ByteArray
}
/** Serialized owner-local mutation admission. Reopening means constructing a fresh owner and
 * authenticating persisted state, not clearing this flag. Reads remain available for recovery. */
class VaultMutationAdmission {
    var blocked: Boolean = false
        private set
    fun quarantine() { blocked = true }
    /** Only verified authenticated recovery may clear uncertainty on this owner. */
    internal fun recovered() { blocked = false }
    fun requireWritable() { check(!blocked) { "Vault recovery required" } }
    override fun toString() = "VaultMutationAdmission(redacted)"
}
enum class VaultSaveStage { RECOVERY_REQUIRED, INPUT, PREPARING, VERIFYING, PROMOTING, READBACK, COMPLETE }
class VaultSaveException(val stage: VaultSaveStage) : Exception("Vault save failed")

/** Shared verified-save transaction. No write occurs before exact candidate authentication; a
 * promotion/readback exception may mean persistence changed, so never delete or auto-roll back.
 * Caller holds the mutation lease and publishes live state only after successful return.
 */
class VaultSaveExecutor(private val admission: VaultMutationAdmission = VaultMutationAdmission()) {
    @Throws(Exception::class)
    fun save(document: String, port: VaultSavePort) {
        if (admission.blocked) throw VaultSaveException(VaultSaveStage.RECOVERY_REQUIRED)
        var stage = VaultSaveStage.INPUT
        var plain: ByteArray? = null
        var candidate: ByteArray? = null
        var authenticated: ByteArray? = null
        var readback: ByteArray? = null
        try {
            plain = document.encodeToByteArray(throwOnInvalidSequence = true)
            require(plain.size <= VaultPersistenceExecutor.MAX_BYTES - 64)
            val parsed = EntryDocumentCodec().decode(document).document ?: throw IllegalArgumentException()
            parsed.destroy()
            stage = VaultSaveStage.PREPARING
            candidate = port.seal(plain)
            require(candidate.size in 28..VaultPersistenceExecutor.MAX_BYTES)
            stage = VaultSaveStage.VERIFYING
            authenticated = port.open(candidate)
            check(authenticated.contentEquals(plain))
            stage = VaultSaveStage.PROMOTING
            port.writeAtomic(candidate)
            stage = VaultSaveStage.READBACK
            readback = port.read()
            check(readback.contentEquals(candidate))
        } catch (_: Exception) {
            if (stage == VaultSaveStage.PROMOTING || stage == VaultSaveStage.READBACK) admission.quarantine()
            throw VaultSaveException(stage)
        }
        finally { plain?.fill(0); candidate?.fill(0); authenticated?.fill(0); readback?.fill(0) }
    }
    override fun toString() = "VaultSaveExecutor(redacted)"
}
