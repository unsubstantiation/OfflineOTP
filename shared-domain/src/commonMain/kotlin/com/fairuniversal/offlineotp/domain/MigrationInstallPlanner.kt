package com.fairuniversal.offlineotp.domain

class MigrationInstallPlan internal constructor(val json: String?, val added: Int, val skipped: Int,
    val firstAddedIndex: Int, val error: String?) {
    override fun toString() = "MigrationInstallPlan(redacted)"
}

/** Complete candidate construction only. The caller must persist atomically before publishing.
 * Account equality is the shared model identity, not issuer-only or metadata equality.
 */
class MigrationInstallPlanner {
    fun plan(currentDocument: String, importedDocument: String, now: Long,
             allowAdditional: Boolean = false): MigrationInstallPlan {
        val codec = EntryModelCodec()
        val current = codec.decode(currentDocument).models ?: return failure()
        val imported = codec.decode(importedDocument).models ?: return failure()
        if (imported.isEmpty()) return failure()
        val issuerSelection = MigrationDuplicateIssuerPolicy().plan(
            existingIssuers = current.map { it.issuer },
            importedIssuers = imported.map { it.issuer },
            allowAdditional = allowAdditional)
        val acceptedIssuerIndices = issuerSelection.acceptedIndices.toSet()
        val distinct = current.toMutableSet()
        val records = current.map { it.recordJson }.toMutableList()
        var skipped = issuerSelection.skipped
        var added = 0
        for ((index, entry) in imported.withIndex()) {
            if (index !in acceptedIssuerIndices) continue
            if (!distinct.add(entry)) { skipped++; continue }
            if (records.size >= EntryDocumentCodec.MAX_ENTRIES) return failure()
            val stamped = EntryMutationCodec().markImported("[${entry.recordJson}]", now).json ?: return failure()
            val model = codec.decode(stamped).models?.singleOrNull() ?: return failure()
            records.add(model.recordJson)
            added++
        }
        val json = codec.encodeRecords(records) ?: return failure()
        return MigrationInstallPlan(json, added, skipped, if (added == 0) -1 else current.size, null)
    }
    private fun failure() = MigrationInstallPlan(null, 0, 0, -1, MigrationPresentation.saveFailed)
}
