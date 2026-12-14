package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.portable.*

/** Native coordinator/authority adapter. Common code owns admission, batch policy and feedback. */
class DesktopUriImport(private val state: DesktopVaultState, private val coordinator: BackupCoordinator) {
    class Request internal constructor(internal val generation: Long) {
        internal val flow = PortablePayloadImportController()
        var message: String? = null
            internal set
        val collecting: Boolean get() = flow.collecting
        var confirmation: String? = null
            internal set
    }
    var pending: Request? = null
        private set
    private var closed = false
    fun open() {
        if (!closed && !state.isLocked && pending == null) pending = Request(state.generation)
    }
    fun dismiss(request: Request) {
        if (pending !== request) return
        request.flow.cancel(); coordinator.cancelMigrationImport(); pending = null
    }
    fun close() { pending?.let(::dismiss); closed = true }
    private fun current(request: Request) = !closed && !state.isLocked && pending === request && state.generation == request.generation

    fun submit(request: Request, uri: String, allowDuplicateIssuers: Boolean, active: () -> Boolean): Boolean {
        if (!current(request) || request.confirmation != null) return false
        var changed = false
        val completion = request.flow.submit(object : PortablePayloadImportPort {
            override fun payloadContext() = PortablePayloadImportContext(state.generation,
                current(request) && active() && current(request))
            override fun executePayload(requestInput: PortablePayloadImportRequest): PortablePayloadImportReply {
                val payload = requestInput.takePayload() ?: return PortablePayloadImportReply("failed", null)
                if (!current(request) || !active() || state.generation != requestInput.generation) return PortablePayloadImportReply("failed", null)
                val result = coordinator.importQrPayload(payload, BackupCoordinator.DuplicateIssuerPolicy { requestInput.allowAdditional }, deferMigrationConfirmation = true)
                return when (result) {
                    is BackupCoordinator.ImportResult.Imported -> PortablePayloadImportReply("added", null).also { it.count = result.count; changed = result.count > 0 }
                    is BackupCoordinator.ImportResult.MigrationPart -> PortablePayloadImportReply(
                        if (coordinator.migrationPreview != null) "migration-ready" else "migration-progress", null).also {
                        it.received = result.received; it.expected = result.expected; it.collecting = true
                    }
                    is BackupCoordinator.ImportResult.DuplicateIssuerRejected -> PortablePayloadImportReply("duplicate-issuer", null)
                    is BackupCoordinator.ImportResult.DuplicateEntry -> PortablePayloadImportReply("duplicate-entry", null)
                    is BackupCoordinator.ImportResult.PersistenceFailed -> PortablePayloadImportReply("save-failed", null)
                    is BackupCoordinator.ImportResult.MigrationRejected -> PortablePayloadImportReply(when (result.why) {
                        BackupCoordinator.ImportResult.MigrationRejection.DUPLICATE_PART -> "duplicate-part"
                        BackupCoordinator.ImportResult.MigrationRejection.DIFFERENT_EXPORT -> "different-export"
                        BackupCoordinator.ImportResult.MigrationRejection.EXPECTED_MIGRATION -> "expected-migration"
                        else -> "failed"
                    }, null).also { it.collecting = coordinator.migrationInProgress() }
                    else -> PortablePayloadImportReply("failed", null)
                }
            }
            override fun confirmPayloadMigration(generation: Long): PortablePayloadImportReply {
                if (!current(request) || !active() || state.generation != generation) return PortablePayloadImportReply("failed", null)
                request.confirmation = coordinator.migrationPreview
                return PortablePayloadImportReply(if (request.confirmation != null) "migration-confirmation" else "failed", null)
            }
            override fun cancelPayloadMigration() {
                // Never clear a newer request's collector after reentrant replacement.
                if (pending === request) coordinator.cancelMigrationImport()
            }
        }, uri, allowDuplicateIssuers)
        if (!current(request)) return false
        if (!completion.accepted && completion.message.isEmpty()) { dismiss(request); return false }
        request.message = completion.message
        return completion.accepted && changed
    }
    fun confirm(request: Request, active: () -> Boolean): Boolean {
        if (!current(request) || request.confirmation == null || !active() || !current(request)) return false
        request.confirmation = null // revoke before the synchronous native write
        val result = try { coordinator.confirmMigrationImport() }
            catch (_: Exception) { BackupCoordinator.ImportResult.PersistenceFailed }
        if (!active() || !current(request)) { coordinator.cancelMigrationImport(); return false }
        request.message = PayloadImportPresentation.message(when (result) {
            is BackupCoordinator.ImportResult.Imported -> PortablePayloadImportReply("added", null).also { it.count = result.count }
            else -> PortablePayloadImportReply("save-failed", null)
        }, VaultSentences.controller)
        return result is BackupCoordinator.ImportResult.Imported && result.count > 0
    }

}
