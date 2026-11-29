@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, dev.whyoleg.cryptography.DelicateCryptographyApi::class)

package com.fairuniversal.offlineotp.domain

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.BinarySize.Companion.bytes
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.PBKDF2
import dev.whyoleg.cryptography.algorithms.SHA1
import dev.whyoleg.cryptography.algorithms.SHA512
import dev.whyoleg.cryptography.providers.openssl3.Openssl3
import kotlinx.cinterop.*
import platform.zlib.*

/** Uses the maintained OpenSSL provider rather than private CommonCrypto GCM entry points or Swift crypto.
 * Explicit IVs are read from the upstream file; this reader never encrypts or reuses an IV.
 */
internal class AppleFairEmailTransport : FairEmailTransport {
    private val provider get() = CryptographyProvider.Openssl3
    override fun derive(password: ByteArray, salt: ByteArray, version: Int): ByteArray =
        provider.get(PBKDF2).secretDerivation(if (version == 0) SHA1 else SHA512,
            if (version == 0) 65536 else 120000, 32.bytes, salt).deriveSecretToByteArrayBlocking(password)

    override fun decrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, version: Int): ByteArray =
        if (version == 0) provider.get(AES.CBC).keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, key)
            .cipher(padding = true).decryptWithIvBlocking(iv, ciphertext)
        else provider.get(AES.GCM).keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, key)
            .cipher().decryptWithIvBlocking(iv, ciphertext)

    override fun gunzip(input: ByteArray, limit: Int): ByteArray = memScoped {
        require(input.isNotEmpty() && limit in 1..FairEmailImport.MAX_BYTES)
        val stream = alloc<z_stream>()
        // alloc does not initialize C memory. zlib requires null allocator hooks before init.
        stream.zalloc = null; stream.zfree = null; stream.opaque = null
        stream.next_in = null; stream.avail_in = 0u; stream.next_out = null; stream.avail_out = 0u
        if (inflateInit2_(stream.ptr, 31, ZLIB_VERSION, sizeOf<z_stream>().toInt()) != Z_OK) {
            throw FairEmailTransportFailure("INVALID_BACKUP")
        }
        val output = ByteArray(limit + 1)
        try {
            input.usePinned { source -> output.usePinned { target ->
                stream.next_in = source.addressOf(0).reinterpret(); stream.avail_in = input.size.toUInt()
                stream.next_out = target.addressOf(0).reinterpret(); stream.avail_out = output.size.toUInt()
                var finished = false
                while (!finished) {
                    val priorIn = stream.avail_in; val priorOut = stream.avail_out
                    val status = inflate(stream.ptr, Z_NO_FLUSH)
                    val produced = output.size - stream.avail_out.toInt()
                    if (produced > limit) throw FairEmailTransportFailure("TOO_LARGE")
                    if (status == Z_STREAM_END) {
                        // The old Swift reader also consumed one member. Refuse unparsed tails
                        // instead of silently importing a prefix of a concatenated/trailing file.
                        if (stream.avail_in != 0u) throw FairEmailTransportFailure("INVALID_BACKUP")
                        finished = true
                    } else if (status != Z_OK || (priorIn == stream.avail_in && priorOut == stream.avail_out)) {
                        throw FairEmailTransportFailure("INVALID_BACKUP")
                    }
                }
            } }
            output.copyOf(output.size - stream.avail_out.toInt())
        } finally { output.fill(0); inflateEnd(stream.ptr) }
    }
}

class IosFairEmailImporter {
    fun needsPassword(bytes: ByteArray): Boolean = FairEmailImport.needsPassword(bytes)
    fun importFile(bytes: ByteArray, password: String?, now: Long): FairEmailImportReply =
        FairEmailImport(AppleFairEmailTransport()).importFile(bytes, password, now)
}
