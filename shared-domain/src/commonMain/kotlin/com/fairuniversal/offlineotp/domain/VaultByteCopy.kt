package com.fairuniversal.offlineotp.domain

/** Existing byte-preservation operation, not authentication or permission to unlock a vault.
 * Caller serializes the full copy with vault mutation. Returned reads are fresh owned buffers.
 */
interface VaultByteCopyPort {
    @Throws(Exception::class) fun hasPending(): PersistenceFlag = PersistenceFlag(false)
    @Throws(Exception::class) fun readSource(): ByteArray
    @Throws(Exception::class) fun writeDestination(bytes: ByteArray)
    @Throws(Exception::class) fun readDestination(): ByteArray
}

/** Preserve exact ciphertext, never claim that its GCM/document contents are valid. A failed
 * destination write/readback is uncertain and quarantines all owners sharing this admission.
 * No rollback, cleanup deletion or overwrite retry is authorized by a failure.
 */
class VaultByteCopy(private val admission: VaultMutationAdmission) {
    fun copy(port: VaultByteCopyPort): Boolean {
        if (admission.blocked) return false
        var source: ByteArray? = null
        var readback: ByteArray? = null
        var mutating = false
        return try {
            if (port.hasPending().value) { admission.quarantine(); return false }
            source = port.readSource()
            require(source.size in 28..VaultPersistenceExecutor.MAX_BYTES)
            mutating = true
            port.writeDestination(source)
            readback = port.readDestination()
            check(readback.contentEquals(source))
            true
        } catch (_: Exception) {
            if (mutating) admission.quarantine()
            false
        } finally { source?.fill(0); readback?.fill(0) }
    }
    override fun toString() = "VaultByteCopy(redacted)"
}

/** Recovery requires authenticated plaintext from the exact rollback ciphertext being promoted.
 * No credential/settings fallback. Returned plaintext is fresh and cleared by the common owner. */
interface VaultRecoveryPort : VaultByteCopyPort {
    @Throws(Exception::class) fun authenticate(ciphertext: ByteArray): ByteArray
}

class VaultAuthenticatedRestore(private val admission: VaultMutationAdmission) {
    fun restore(port: VaultRecoveryPort): Boolean = VaultByteCopy(admission).copy(object : VaultByteCopyPort {
        override fun readSource(): ByteArray {
            val source = port.readSource()
            var plain: ByteArray? = null
            try {
                require(source.size in 28..VaultPersistenceExecutor.MAX_BYTES)
                plain = port.authenticate(source)
                require(plain.size <= VaultCryptoEngine.MAX_BYTES)
                val document = plain.decodeToString(throwOnInvalidSequence = true)
                val parsed = checkNotNull(EntryDocumentCodec().decode(document).document)
                parsed.destroy()
                return source
            } catch (failure: Exception) { source.fill(0); throw failure }
            finally { plain?.fill(0) }
        }
        override fun writeDestination(bytes: ByteArray) = port.writeDestination(bytes)
        override fun readDestination(): ByteArray = port.readDestination()
    })
    override fun toString() = "VaultAuthenticatedRestore(redacted)"
}
