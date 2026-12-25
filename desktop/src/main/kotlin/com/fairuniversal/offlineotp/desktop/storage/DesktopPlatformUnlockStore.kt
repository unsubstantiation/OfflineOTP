package com.fairuniversal.offlineotp.desktop.storage

import com.fairuniversal.offlineotp.Utilities.HardwareUnlockEnvelope
import java.io.File
import java.util.Base64

/**
 * File-backed record for platform quick unlock (Windows Hello, a fingerprint reader, …): one
 * standard-Base64 line holding `[version][kind tag][binding][envelope][wrapped secret]`.
 *
 * The envelope is the shared [HardwareUnlockEnvelope] wire format sealing the vault key under a
 * random platform secret — the same authenticated wrapper the security-key path uses, with the
 * kind tag in the credential-ID slot. The wrapped secret is that platform secret under the OS's
 * own custody (a DPAPI-NG blob on Windows; empty on Linux, where the secret lives in the user's
 * Secret Service collection instead, addressed by the random binding). Reads re-validate every
 * length before indexing, so a corrupt or oversized record is ignored rather than trusted; the
 * record is persisted through the same atomic temp-and-move path as the other desktop stores.
 */
class DesktopPlatformUnlockStore(directory: File) {

    class Record(val kindTag: String, val binding: ByteArray, val envelope: ByteArray, val wrapped: ByteArray) {
        override fun toString(): String = "PlatformUnlockRecord(redacted)"
    }

    private val file = File(directory, RECORD_FILE)

    @Synchronized
    fun read(): Record? {
        if (!file.exists()) return null
        return try {
            val encoded = file.readText(Charsets.US_ASCII).trim()
            if (encoded.isEmpty() || encoded.length > MAX_ENCODED_BYTES) return null
            parse(Base64.getDecoder().decode(encoded))
        } catch (error: RuntimeException) {
            null
        }
    }

    @Synchronized
    fun write(record: Record): Boolean {
        if (record.binding.size != BINDING_BYTES || record.wrapped.size > MAX_WRAPPED_BYTES) return false
        val tag = record.kindTag.toByteArray(Charsets.UTF_8)
        if (tag.isEmpty() || tag.size > MAX_TAG_BYTES) return false
        if (HardwareUnlockEnvelope.request(record.envelope) == null) return false
        val payload = ByteArray(1 + 1 + tag.size + BINDING_BYTES + 2 + record.envelope.size + 2 + record.wrapped.size)
        var at = 0
        payload[at++] = VERSION
        payload[at++] = tag.size.toByte()
        tag.copyInto(payload, at); at += tag.size
        record.binding.copyInto(payload, at); at += BINDING_BYTES
        payload[at++] = (record.envelope.size shr 8).toByte(); payload[at++] = record.envelope.size.toByte()
        record.envelope.copyInto(payload, at); at += record.envelope.size
        payload[at++] = (record.wrapped.size shr 8).toByte(); payload[at++] = record.wrapped.size.toByte()
        record.wrapped.copyInto(payload, at)
        if (payload.size > MAX_PAYLOAD_BYTES) return false
        return try {
            AtomicFiles.writeAtomic(file, Base64.getEncoder().encodeToString(payload).toByteArray(Charsets.US_ASCII))
            true
        } catch (error: RuntimeException) {
            false
        }
    }

    @Synchronized
    fun remove() {
        java.nio.file.Files.deleteIfExists(file.toPath())
    }

    private fun parse(payload: ByteArray): Record? {
        // Bounds precede indexing: version+taglen+tag+binding+envlen+wraplen is the smallest record.
        if (payload.size < 1 + 1 + BINDING_BYTES + 2 + 2) return null
        var at = 0
        if (payload[at++] != VERSION) return null
        val tagSize = payload[at++].toInt() and 0xFF
        if (tagSize !in 1..MAX_TAG_BYTES) return null
        if (payload.size < at + tagSize + BINDING_BYTES + 2 + 2) return null
        val tag = String(payload, at, tagSize, Charsets.UTF_8); at += tagSize
        val binding = payload.copyOfRange(at, at + BINDING_BYTES); at += BINDING_BYTES
        val envelopeSize = ((payload[at++].toInt() and 0xFF) shl 8) or (payload[at++].toInt() and 0xFF)
        if (envelopeSize <= 0 || payload.size < at + envelopeSize + 2) return null
        val envelope = payload.copyOfRange(at, at + envelopeSize); at += envelopeSize
        val wrappedSize = ((payload[at++].toInt() and 0xFF) shl 8) or (payload[at++].toInt() and 0xFF)
        if (wrappedSize < 0 || wrappedSize > MAX_WRAPPED_BYTES || payload.size != at + wrappedSize) return null
        val wrapped = payload.copyOfRange(at, at + wrappedSize)
        if (HardwareUnlockEnvelope.request(envelope) == null) return null
        return Record(tag, binding, envelope, wrapped)
    }

    companion object {
        /** The record's file name; kept beside the hardware-unlock record in the data directory. */
        const val RECORD_FILE = "platform-unlock.b64"
        const val BINDING_BYTES = 16
        private const val VERSION: Byte = 1
        private const val MAX_TAG_BYTES = 64
        private const val MAX_WRAPPED_BYTES = 4096
        private const val MAX_PAYLOAD_BYTES = 8192
        private const val MAX_ENCODED_BYTES = 12288
    }
}
