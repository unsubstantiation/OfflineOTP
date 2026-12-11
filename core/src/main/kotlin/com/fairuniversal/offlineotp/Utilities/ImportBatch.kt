package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry

/**
 * Owned-entry accumulation with the shared batch payload bound: every import adds its entries to
 * one batch and must fail whole when the serialized size would expand a tiny CSV into a vault the
 * 16 MiB document limit cannot hold. On any failure the partially built batch is destroyed, so an
 * import either lands complete or leaves nothing behind.
 */
internal object ImportBatch {
    /** Bound on the summed in-memory secret sizes a single import batch may carry. */
    const val MAX_BATCH_PAYLOAD_BYTES = 8 * 1024 * 1024

    /** Builds entries for [items] (already present in memory) or destroys the batch and rethrows. */
    fun <T> build(items: List<T>, create: (T) -> Entry): ArrayList<Entry> {
        val result = ArrayList<Entry>(items.size)
        try {
            var total = 0L
            for (item in items) {
                val entry = create(item)
                result.add(entry) // Kept so a later failure can wipe a partial batch.
                total += entry.getSecretSize()
                require(total <= MAX_BATCH_PAYLOAD_BYTES) { "Import is too large" }
            }
            return result
        } catch (error: Exception) {
            result.forEach { it.destroy() }
            throw error
        }
    }
}
