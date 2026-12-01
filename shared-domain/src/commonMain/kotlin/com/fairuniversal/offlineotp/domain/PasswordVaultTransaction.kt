package com.fairuniversal.offlineotp.domain

/** One serialized create/rekey operation. The capability holds native keys and model projections;
 * common code owns ordering. prepare stages credentials in memory only; promote must authenticate
 * the complete self-contained candidate before atomically replacing the vault. publish must never
 * run before promotion. No capability rolls back or deletes a file on uncertain acknowledgement.
 */
interface PasswordVaultTransactionPort {
    @Throws(Exception::class) fun canInitialize(): PersistenceFlag
    @Throws(Exception::class) fun authenticate()
    @Throws(Exception::class) fun backup(): PersistenceFlag
    @Throws(Exception::class) fun prepare()
    @Throws(Exception::class) fun promote()
    @Throws(Exception::class) fun publish()
    /** Nonthrowing cleanup. Transfer live models/key only on success; otherwise release them. */
    fun finish(transfer: Boolean)
}
class PasswordVaultTransactionException(val failure: PersistenceWriteFailure) : Exception("Vault transaction failed")
class PasswordVaultTransactionResult internal constructor(val failure: PersistenceWriteFailure?) {
    val saved: Boolean get() = failure == null
    override fun toString() = "PasswordVaultTransactionResult(redacted)"
}

/** Synchronous owner; caller holds the vault/session mutation lock for the entire transaction.
 * Sidecar settings are published only after a verified self-contained file is promoted. A failed
 * promotion/publication does not imply no mutation: preserve vault and rollback files for recovery.
 */
class PasswordVaultTransaction(private val admission: VaultMutationAdmission = VaultMutationAdmission()) {
    fun create(password: String, port: PasswordVaultTransactionPort): PasswordVaultTransactionResult =
        execute(password, port, false)
    fun rekey(password: String, port: PasswordVaultTransactionPort): PasswordVaultTransactionResult =
        execute(password, port, true)

    private fun execute(password: String, port: PasswordVaultTransactionPort, rekey: Boolean): PasswordVaultTransactionResult {
        var saved = false
        var mutating = false
        try {
            if (admission.blocked) return failed(PersistenceWriteFailure.IO_FAILURE)
            // Preserve create's existing ALREADY_EXISTS precedence without deriving credentials.
            if (!rekey && !port.canInitialize().value) return failed(PersistenceWriteFailure.ALREADY_EXISTS)
            if (!validPassword(password)) return failed(PersistenceWriteFailure.INVALID_INPUT)
            if (rekey) {
                port.authenticate()
                val backedUp = try { port.backup().value } catch (_: Exception) { false }
                if (!backedUp) return failed(PersistenceWriteFailure.BACKUP_FAILED)
            }
            port.prepare()
            mutating = true
            port.promote()
            port.publish()
            saved = true
            return PasswordVaultTransactionResult(null)
        } catch (error: PasswordVaultTransactionException) {
            if (mutating) admission.quarantine()
            return failed(if (mutating) PersistenceWriteFailure.IO_FAILURE else error.failure)
        } catch (_: IllegalArgumentException) {
            if (mutating) admission.quarantine()
            return failed(if (mutating) PersistenceWriteFailure.IO_FAILURE else PersistenceWriteFailure.INVALID_INPUT)
        } catch (_: Exception) {
            if (mutating) admission.quarantine()
            return failed(PersistenceWriteFailure.IO_FAILURE)
        }
        finally { port.finish(saved) }
    }
    private fun validPassword(password: String): Boolean {
        if (password.isEmpty() || password.length > 1024) return false
        return try { password.encodeToByteArray(throwOnInvalidSequence = true).fill(0); true }
        catch (_: Exception) { false }
    }
    private fun failed(failure: PersistenceWriteFailure) = PasswordVaultTransactionResult(failure)
    override fun toString() = "PasswordVaultTransaction(redacted)"
}
