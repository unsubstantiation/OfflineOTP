@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.kCCHmacAlgSHA1
import platform.CoreCrypto.kCCHmacAlgSHA256
import platform.CoreCrypto.kCCHmacAlgSHA512

/** Apple primitives only. No token rules, clocks or session authority live in this adapter. */
internal class AppleOtpCrypto : OtpCrypto {
    override fun hmac(algorithm: EntryRecordAlgorithm, key: ByteArray, message: ByteArray): ByteArray {
        require(key.isNotEmpty())
        val (id, size) = when (algorithm) {
            EntryRecordAlgorithm.SHA1 -> kCCHmacAlgSHA1 to 20
            EntryRecordAlgorithm.SHA256 -> kCCHmacAlgSHA256 to 32
            EntryRecordAlgorithm.SHA512 -> kCCHmacAlgSHA512 to 64
        }
        val result = ByteArray(size)
        val storage = if (message.isEmpty()) ByteArray(1) else message
        key.usePinned { k -> storage.usePinned { m -> result.usePinned { out ->
            CCHmac(id, k.addressOf(0), key.size.convert(), m.addressOf(0), message.size.convert(), out.addressOf(0))
        } } }
        return result
    }
}

/** Swift-facing bounded document seam. Invalid/non-OTP records never fall back to Swift crypto. */
class IosOtpEngine {
    private val engine = OtpEngine(AppleOtpCrypto())
    fun code(document: String, unixTime: Long): String? {
        val decoded = EntryDocumentCodec().decode(document).document ?: return null
        return try {
            if (decoded.entries.size != 1) null else engine.code(decoded.entries.single(), unixTime)
        } catch (_: IllegalArgumentException) { null }
        finally { decoded.destroy() }
    }
}
