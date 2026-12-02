package com.fairuniversal.offlineotp.domain

class VaultContainerConversionException(val failure: PersistenceWriteFailure) : Exception("Vault conversion failed")

/** Borrowed source; returned candidate is fresh, authenticated and owned by the caller.
 * Null means the authenticated source is already a self-contained container. */
interface VaultContainerConversionPort {
    @Throws(Exception::class) fun hasPending(): PersistenceFlag = PersistenceFlag(false)
    @Throws(Exception::class) fun read(): ByteArray
    @Throws(Exception::class) fun prepare(source: ByteArray): ByteArray?
    @Throws(Exception::class) fun writeBackup(source: ByteArray)
    @Throws(Exception::class) fun readBackup(): ByteArray
    @Throws(Exception::class) fun promote(candidate: ByteArray)
}

/** Explicit user-requested format conversion, never an unlock/save fallback. Caller serializes
 * the complete operation. Preserve both files on uncertain writes; cancellation after a verified
 * backup leaves that backup intact. No settings mutation or automatic rollback occurs here. */
class VaultContainerConversion(private val admission: VaultMutationAdmission) {
    fun convert(port: VaultContainerConversionPort, permitted: () -> Boolean): PersistenceWriteFailure? {
        if (admission.blocked) return PersistenceWriteFailure.IO_FAILURE
        var original: ByteArray? = null
        var candidate: ByteArray? = null
        var mutating = false
        var backingUp = false
        try {
            if (port.hasPending().value) { admission.quarantine(); return PersistenceWriteFailure.IO_FAILURE }
            if (!permitted()) return PersistenceWriteFailure.CANCELED
            original = port.read()
            require(original.size in 28..VaultPersistenceExecutor.MAX_BYTES)
            candidate = port.prepare(original) ?: return null
            require(candidate.size in 28..VaultPersistenceExecutor.MAX_BYTES)
            if (!permitted()) return PersistenceWriteFailure.CANCELED
            backingUp = true
            mutating = true
            port.writeBackup(original)
            val rollback = port.readBackup()
            try { check(rollback.contentEquals(original)) } finally { rollback.fill(0) }
            mutating = false
            backingUp = false
            if (!permitted()) return PersistenceWriteFailure.CANCELED
            mutating = true
            port.promote(candidate)
            val promoted = port.read()
            try { check(promoted.contentEquals(candidate)) } finally { promoted.fill(0) }
            return null
        } catch (error: VaultContainerConversionException) {
            if (mutating) admission.quarantine()
            return if (backingUp) PersistenceWriteFailure.BACKUP_FAILED
                else if (mutating) PersistenceWriteFailure.IO_FAILURE else error.failure
        } catch (_: IllegalArgumentException) {
            if (mutating) admission.quarantine()
            return if (backingUp) PersistenceWriteFailure.BACKUP_FAILED
                else if (mutating) PersistenceWriteFailure.IO_FAILURE else PersistenceWriteFailure.INVALID_INPUT
        } catch (_: Exception) {
            if (mutating) admission.quarantine()
            return if (backingUp) PersistenceWriteFailure.BACKUP_FAILED else PersistenceWriteFailure.IO_FAILURE
        } finally { original?.fill(0); candidate?.fill(0) }
    }
    override fun toString() = "VaultContainerConversion(redacted)"
}
