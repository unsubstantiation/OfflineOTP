package com.fairuniversal.offlineotp.domain

class MigrationCollectionReply(val status: PortableBatchStatus?, val error: PortableMigrationError?) {
    override fun toString() = "MigrationCollectionReply(redacted)"
}

/** Main-executor confined owner of parsed seeds. No platform copies escape the collector.
 * Rejected payloads are destroyed immediately; cancel and one-shot transfer destroy all retained seeds.
 */
class MigrationAccountCollector(private val generation: Long) {
    private val policy = MigrationBatchPolicy(generation)
    private val parts = mutableMapOf<Int, List<PortableOtp>>()
    val received: Int get() = policy.received
    val expected: Int get() = policy.expected
    val isOpen: Boolean get() = !policy.closed
    fun add(input: String, currentGeneration: Long, sessionReady: Boolean): MigrationCollectionReply {
        if (!isOpen || !sessionReady || currentGeneration != generation) {
            cancel(); return MigrationCollectionReply(PortableBatchStatus.STALE, null)
        }
        val parsed = MigrationInterchangeCodec.parse(input)
        if (parsed is PortableMigrationResult.Failure) return MigrationCollectionReply(null, parsed.error)
        return accept((parsed as PortableMigrationResult.Success).payload, currentGeneration, sessionReady)
    }
    /** Takes ownership even on rejection. Internal so ownership tests can retain alias probes. */
    internal fun accept(payload: PortableMigrationPayload, currentGeneration: Long, sessionReady: Boolean): MigrationCollectionReply {
        try {
            val accounts = payload.takeAccounts()
            var retained = false
            try {
                val status = policy.add(payload.version, payload.batchSize, payload.batchIndex, payload.batchId,
                    accounts.size, currentGeneration, sessionReady)
                if (status == PortableBatchStatus.ADDED || status == PortableBatchStatus.COMPLETE) {
                    parts[payload.batchIndex] = accounts; retained = true
                } else if (status == PortableBatchStatus.STALE || status == PortableBatchStatus.TOO_MANY) cancel()
                return MigrationCollectionReply(status, null)
            } finally { if (!retained) accounts.forEach { it.destroy() } }
        } finally { payload.destroy() }
    }
    fun takeDocument(currentGeneration: Long, sessionReady: Boolean, now: Long): EntryMutationResult {
        try {
            require(policy.take(currentGeneration, sessionReady))
            val rows = parts.keys.sorted().flatMap { parts.getValue(it) }.map { account ->
                val seed = account.secretBytesSnapshot()
                try {
                    ProvisioningEntryCodec().assemble(account.kind.name, seed, account.period, account.digits,
                        account.counter, account.issuer, account.label, account.algorithm.name, account.tags,
                        "Default", true, now).json?.removePrefix("[")?.removeSuffix("]") ?: throw IllegalArgumentException()
                } finally { seed.fill(0) }
            }
            val result = rows.joinToString(",", "[", "]")
            val checked = EntryDocumentCodec().decode(result).document ?: throw IllegalArgumentException()
            checked.destroy()
            return EntryMutationResult(result, null)
        } catch (_: IllegalArgumentException) { return EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT) }
        finally { cancel() }
    }
    fun cancel() { policy.cancel(); parts.values.flatten().forEach { it.destroy() }; parts.clear() }
    override fun toString() = "MigrationAccountCollector(redacted)"
}
