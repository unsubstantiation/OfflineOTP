package com.fairuniversal.offlineotp.Utilities

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The LinSCP `lscp1$` saved-session password blob and its `sessions.key` master key.
 *
 * `lscp1$<base64>` carries `<16-byte nonce><XOR-stream ciphertext><32-byte HMAC-SHA-256 tag>`,
 * both keys derived from the 32-byte master key through HMAC-SHA-256 with fixed ASCII labels. The
 * tag covers label + nonce + ciphertext and is verified before any plaintext byte is produced.
 */
internal object LinScp1Codec {

    private const val LSCP1_NONCE_BYTES = 16
    private const val LSCP1_TAG_BYTES = 32
    private const val LSCP1_MAX_PASSWORD_BYTES = 4096

    private val LSCP1_TAG_LABEL = "lscp1".toByteArray(StandardCharsets.US_ASCII)
    private val LSCP1_ENC_KEY_LABEL =
        "LinSCP sessions file v1 encryption key".toByteArray(StandardCharsets.US_ASCII)
    private val LSCP1_MAC_KEY_LABEL =
        "LinSCP sessions file v1 authentication key".toByteArray(StandardCharsets.US_ASCII)

    /**
     * Parses a 32-byte LinSCP `sessions.key` (raw 32 bytes or standard Base64 with optional
     * surrounding ASCII whitespace).
     */
    fun parseMasterKey(content: ByteArray): ByteArray {
        if (content.size == LinScpCredentials.MASTER_KEY_BYTES) return content.copyOf()
        var start = 0
        var end = content.size
        while (start < end && LinScpText.isAsciiWhitespace(content[start])) start++
        while (end > start && LinScpText.isAsciiWhitespace(content[end - 1])) end--
        val trimmedLen = end - start
        if (trimmedLen == LinScpCredentials.MASTER_KEY_BYTES) {
            return content.copyOfRange(start, end)
        }
        val ascii = String(content, start, trimmedLen, StandardCharsets.US_ASCII)
        val decoded = try {
            Base64.getDecoder().decode(ascii)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Malformed LinSCP sessions.key", error)
        }
        if (decoded.size != LinScpCredentials.MASTER_KEY_BYTES) {
            decoded.fill(0)
            throw IllegalArgumentException("LinSCP sessions.key must decode to 32 bytes")
        }
        return decoded
    }

    /**
     * Decrypts and authenticates a LinSCP `lscp1$` saved-session password token using the 32-byte
     * `sessions.key` master key.
     */
    fun decryptLscp1Password(encoded: String, masterKey: ByteArray): String {
        require(masterKey.size == LinScpCredentials.MASTER_KEY_BYTES) { "The LinSCP encryption key must be 32 bytes" }
        require(encoded.startsWith(LinScpCredentials.LSCP1_PREFIX)) { "Unknown LinSCP password format" }
        val b64 = encoded.substring(LinScpCredentials.LSCP1_PREFIX.length)
        val blob = try {
            Base64.getDecoder().decode(b64)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Corrupted lscp1 ciphertext", error)
        }
        require(blob.size >= LSCP1_NONCE_BYTES + LSCP1_TAG_BYTES &&
                blob.size - LSCP1_NONCE_BYTES - LSCP1_TAG_BYTES <= LSCP1_MAX_PASSWORD_BYTES) {
            "Corrupted lscp1 ciphertext length"
        }

        val nonce = blob.copyOfRange(0, LSCP1_NONCE_BYTES)
        val cipher = blob.copyOfRange(LSCP1_NONCE_BYTES, blob.size - LSCP1_TAG_BYTES)
        val tag = blob.copyOfRange(blob.size - LSCP1_TAG_BYTES, blob.size)

        val encKey = hmacSha256(masterKey, LSCP1_ENC_KEY_LABEL)
        val macKey = hmacSha256(masterKey, LSCP1_MAC_KEY_LABEL)
        var plainBytes: ByteArray? = null
        try {
            val expectedTag = hmacSha256(macKey, LSCP1_TAG_LABEL, nonce, cipher)
            val tagValid = MessageDigest.isEqual(expectedTag, tag)
            expectedTag.fill(0)
            require(tagValid) { "LinSCP session password authentication failed" }

            plainBytes = xorKeystream(encKey, nonce, cipher)
            return LinScpText.decodeUtf8Strict(plainBytes, "Decrypted LinSCP password is not valid UTF-8")
        } finally {
            encKey.fill(0)
            macKey.fill(0)
            plainBytes?.fill(0)
        }
    }

    private fun hmacSha256(key: ByteArray, vararg parts: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        for (part in parts) mac.update(part)
        return mac.doFinal()
    }

    private fun xorKeystream(encKey: ByteArray, nonce: ByteArray, input: ByteArray): ByteArray {
        val out = ByteArray(input.size)
        var counter = 0
        var offset = 0
        val counterBytes = ByteArray(4)
        while (offset < input.size) {
            ByteBuffer.wrap(counterBytes).putInt(counter)
            val block = hmacSha256(encKey, nonce, counterBytes)
            try {
                val take = minOf(input.size - offset, block.size)
                for (i in 0 until take) {
                    out[offset + i] = (input[offset + i].toInt() xor block[i].toInt()).toByte()
                }
                offset += take
                counter++
            } finally {
                block.fill(0)
            }
        }
        return out
    }
}
