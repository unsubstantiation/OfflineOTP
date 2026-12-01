package com.fairuniversal.offlineotp.domain

/** Maps each persisted candidate to its previous session-presentation state. Minus one means
 * new/default state. Plans contain indices only, never seed material or entry JSON. They are
 * prepared before persistence and applied ONLY after a successful admitted commit by the host.
 */
class EntryPublicationPolicy {
    fun previousIndices(currentDocument: String, proposedDocument: String): List<Int>? {
        val codec = EntryModelCodec()
        val current = codec.decode(currentDocument).models ?: return null
        val proposed = codec.decode(proposedDocument).models ?: return null
        val currentIndices = HashMap<EntryModelSnapshot, Int>()
        // First occurrence preserves the native first-match semantics for existing duplicates.
        current.forEachIndexed { index, entry -> if (entry !in currentIndices) currentIndices[entry] = index }
        val proposedAccounts = proposed.toHashSet()
        return proposed.mapIndexed { index, entry ->
            currentIndices[entry] ?: if (proposed.size == current.size && current[index] !in proposedAccounts) index else -1
        }
    }
    override fun toString() = "EntryPublicationPolicy(redacted)"
}
