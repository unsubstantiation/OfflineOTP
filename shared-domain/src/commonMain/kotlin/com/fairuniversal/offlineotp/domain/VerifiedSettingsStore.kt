package com.fairuniversal.offlineotp.domain

/** Native codecs preserve opaque plist values; common code never interprets platform objects. */
interface SettingsSnapshotCodec {
    fun decode(bytes: ByteArray): Map<String, Any>
    fun encode(values: Map<String, Any>): ByteArray
}

/** Owner must serialize access. Cache publication follows exact readback, never a failed write.
 * Unreadable existing files and ambiguous writes quarantine this owner until explicit reopen/recovery.
 */
class VerifiedSettingsStore(private val file: PersistenceByteStore, private val codec: SettingsSnapshotCodec) {
    private var values: Map<String, Any> = emptyMap()
    var blocked = false
        private set
    init {
        try {
            if (file.hasPending().value) blocked = true
            if (file.exists().value) {
                val bytes = file.read()
                try { require(bytes.size <= VaultPersistenceExecutor.MAX_BYTES); values = codec.decode(bytes).toMap() }
                finally { bytes.fill(0) }
            }
        } catch (_: Exception) { blocked = true }
    }
    fun snapshot(): Map<String, Any> = values.toMap()
    fun merge(changes: Map<String, Any>) {
        if (changes.isEmpty()) return
        publish(values + changes)
    }
    fun remove(key: String) {
        if (key !in values) return
        publish(values - key)
    }
    private fun publish(next: Map<String, Any>) {
        check(!blocked)
        val pending = try { file.hasPending().value } catch (failure: Exception) { blocked = true; throw failure }
        if (pending) { blocked = true; error("Settings recovery required") }
        val bytes = codec.encode(next)
        try {
            require(bytes.size in 1..VaultPersistenceExecutor.MAX_BYTES)
            // Ensure the actual serialized candidate remains a valid complete snapshot.
            val canonical = codec.decode(bytes)
            try {
                file.writeAtomic(bytes)
                val readback = file.read()
                try { check(readback.contentEquals(bytes)) } finally { readback.fill(0) }
            } catch (failure: Exception) { blocked = true; throw failure }
            values = canonical.toMap()
        } finally { bytes.fill(0) }
    }
    override fun toString() = "VerifiedSettingsStore(redacted)"
}
