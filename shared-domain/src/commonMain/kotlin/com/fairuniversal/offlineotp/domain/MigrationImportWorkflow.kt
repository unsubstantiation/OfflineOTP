package com.fairuniversal.offlineotp.domain

/** Seed-free status. The completed document stays in its common owner until one-use confirmation. */
class MigrationImportCollectionStep(val received: Int, val expected: Int, val ready: Boolean, val message: String?)

/** Main-executor confined orchestration over the shared collector and confirmation ticket.
 * Native adapters may project a preview but never own a second pending collection or ticket.
 * JSON/String handoff drops references on cleanup; it cannot physically wipe immutable copies.
 */
class MigrationImportWorkflow(private val generation: Long) {
    private var collector: MigrationAccountCollector? = null
    private var confirmation: InterchangeWorkflow? = null
    private var pending: EntryDocument? = null
    private var canceled = false
    private var completedReceived = 0
    private var completedExpected = 0
    val collecting: Boolean get() = collector?.let { it.isOpen && it.received > 0 } == true
    val received: Int get() = collector?.received ?: if (pending != null) completedReceived else 0
    val expected: Int get() = collector?.expected ?: if (pending != null) completedExpected else 0

    fun add(input: String, currentGeneration: Long, sessionReady: Boolean, now: Long): MigrationImportCollectionStep {
        if (canceled || !sessionReady || currentGeneration != generation) {
            cancel()
            return step(null)
        }
        clearPreview()
        val current = collector ?: MigrationAccountCollector(generation).also { collector = it }
        val reply = current.add(input, currentGeneration, sessionReady)
        reply.error?.let { return step(MigrationPresentation.error(it)) }
        return when (reply.status) {
            PortableBatchStatus.ADDED -> step(MigrationPresentation.progress(received, expected))
            PortableBatchStatus.COMPLETE -> {
                completedReceived = current.received
                completedExpected = current.expected
                val result = current.takeDocument(currentGeneration, sessionReady, now)
                collector = null
                val prepared = result.json?.let { prepare(it) }
                val ticket = InterchangeWorkflow(generation)
                if (prepared == null || !ticket.preview(prepared.entries.size)) {
                    prepared?.destroy(); ticket.cancel()
                    step(MigrationPresentation.invalid)
                } else {
                    pending = prepared
                    confirmation = ticket
                    step(null)
                }
            }
            PortableBatchStatus.DUPLICATE, PortableBatchStatus.DIFFERENT_EXPORT ->
                step(MigrationPresentation.message(checkNotNull(reply.status)).ifEmpty { null })
            PortableBatchStatus.TOO_MANY, PortableBatchStatus.STALE -> {
                current.cancel(); collector = null
                step(MigrationPresentation.message(checkNotNull(reply.status)).ifEmpty { null })
            }
            else -> {
                current.cancel(); collector = null
                step(MigrationPresentation.invalid)
            }
        }
    }

    /** Preview projection only; not an authorization to persist it. */
    fun previewDocument(): String? = pending?.json()

    /** Null expectedDocument is used by the common payload coordinator's stored-preview capability.
     * Explicit previews must match the same ordered account identities as the pending document.
     * Every attempt consumes the ticket and destroys the pending document, including rejection.
     */
    fun consume(expectedDocument: String?, currentGeneration: Long, sessionReady: Boolean): EntryMutationResult {
        val document = pending ?: run {
            cancel()
            return EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT)
        }
        return try {
            if (canceled || confirmation?.consume(currentGeneration, sessionReady) != true)
                return EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT)
            val json = document.json() ?: return EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT)
            if (expectedDocument != null) {
                val codec = EntryModelCodec()
                val expectedModels = codec.decode(expectedDocument).models
                val pendingModels = codec.decode(json).models
                if (expectedModels == null || pendingModels == null || expectedModels != pendingModels)
                    return EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT)
            }
            EntryMutationResult(json, null)
        } finally { clearPreview() }
    }

    fun cancel() {
        canceled = true
        collector?.cancel(); collector = null
        clearPreview()
    }
    private fun clearPreview() {
        confirmation?.cancel(); confirmation = null
        pending?.destroy(); pending = null
    }
    private fun step(message: String?) = MigrationImportCollectionStep(received, expected, pending != null, message)
    private fun prepare(json: String): EntryDocument? {
        val codec = EntryDocumentCodec()
        val source = codec.decode(json).document ?: return null
        return try {
            val records = source.entries.map { record ->
                val single = record.json() ?: return null
                EntryMutationCodec().setThumbnail("[$single]", "").json?.removePrefix("[")?.removeSuffix("]") ?: return null
            }
            codec.decode(records.joinToString(",", "[", "]")).document
        } finally { source.destroy() }
    }
    override fun toString() = "MigrationImportWorkflow(redacted)"
}
