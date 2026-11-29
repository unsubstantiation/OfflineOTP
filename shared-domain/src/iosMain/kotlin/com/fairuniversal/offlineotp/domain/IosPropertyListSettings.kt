@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.*

private class AppleSettingsSnapshotCodec : SettingsSnapshotCodec {
    override fun decode(bytes: ByteArray): Map<String, Any> = bytes.usePinned { pinned ->
        require(bytes.isNotEmpty())
        val data = NSData.create(bytes = pinned.addressOf(0), length = bytes.size.convert())
        val parsed = NSPropertyListSerialization.propertyListWithData(data, options = NSPropertyListImmutable,
            format = null, error = null) as? Map<*, *> ?: error("Invalid settings")
        val result = linkedMapOf<String, Any>()
        for ((key, value) in parsed) result[checkNotNull(key as? String)] = checkNotNull(value)
        result
    }
    override fun encode(values: Map<String, Any>): ByteArray {
        val data = checkNotNull(NSPropertyListSerialization.dataWithPropertyList(values,
            format = NSPropertyListXMLFormat_v1_0, options = 0uL, error = null))
        require(data.length in 1uL..VaultPersistenceExecutor.MAX_BYTES.toULong())
        return checkNotNull(data.bytes).reinterpret<ByteVar>().readBytes(data.length.toInt())
    }
}

/** Whole plist snapshots, including unknown native plist values, stay with Kotlin/Native.
 * Swift is only a KeyValueSettings compatibility port. All entry points are serialized here.
 */
class IosPropertyListSettings(path: String) {
    private val lock = NSRecursiveLock()
    private val store = VerifiedSettingsStore(IosAtomicFileStore(path), AppleSettingsSnapshotCodec())
    fun string(key: String): String? = locked { store.snapshot()[key] as? String }
    fun integer(key: String): Long? = locked {
        val value = store.snapshot()[key]
        when (value) {
            is NSNumber -> value.longLongValue.takeIf { value.doubleValue == it.toDouble() }
            is Long -> value
            is Int -> value.toLong()
            else -> null
        }
    }
    fun keys(): List<String> = locked { store.snapshot().keys.toList() }
    @Throws(Exception::class)
    fun merge(changes: Map<String, Any>) = locked { store.merge(changes) }
    @Throws(Exception::class)
    fun setString(key: String, value: String) = merge(mapOf(key to value))
    @Throws(Exception::class)
    fun setInteger(key: String, value: Long) = merge(mapOf(key to NSNumber(longLong = value)))
    @Throws(Exception::class)
    fun remove(key: String) = locked { store.remove(key) }
    private fun <T> locked(action: () -> T): T {
        lock.lock()
        return try { action() } finally { lock.unlock() }
    }
    override fun toString() = "IosPropertyListSettings(redacted)"
}
