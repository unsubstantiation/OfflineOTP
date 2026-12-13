package com.fairuniversal.offlineotp.Utilities

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The SSHBoss `sshboss1$` saved-session password blob and its `sessions.key` master key.
 *
 * `sshboss1$<base64>` carries `<16-byte nonce><XOR-stream ciphertext><32-byte HMAC-SHA-256 tag>`,
 * both keys derived from the 32-byte master key through HMAC-SHA-256 with fixed ASCII labels. The
 * tag covers label + nonce + ciphertext and is verified before any plaintext byte is produced.
 */
internal object SshBoss1Codec {

    private const val SSHBOSS1_NONCE_BYTES = 16
    private const val SSHBOSS1_TAG_BYTES = 32
    private const val SSHBOSS1_MAX_PASSWORD_BYTES = 4096

    private val SSHBOSS1_TAG_LABEL = "sshboss1".toByteArray(StandardCharsets.US_ASCII)
    private val SSHBOSS1_ENC_KEY_LABEL =
        "SSHBoss sessions file v1 encryption key".toByteArray(StandardCharsets.US_ASCII)
    private val SSHBOSS1_MAC_KEY_LABEL =
        "SSHBoss sessions file v1 authentication key".toByteArray(StandardCharsets.US_ASCII)

    /**
     * Parses a 32-byte SSHBoss `sessions.key` (raw 32 bytes or standard Base64 with optional
     * surrounding ASCII whitespace).
     */
    fun parseMasterKey(content: ByteArray): ByteArray {
        if (content.size == SshBossCredentials.MASTER_KEY_BYTES) return content.copyOf()
        var start = 0
        var end = content.size
        while (start < end && SshBossText.isAsciiWhitespace(content[start])) start++
        while (end > start && SshBossText.isAsciiWhitespace(content[end - 1])) end--
        val trimmedLen = end - start
        if (trimmedLen == SshBossCredentials.MASTER_KEY_BYTES) {
            return content.copyOfRange(start, end)
        }
        val ascii = String(content, start, trimmedLen, StandardCharsets.US_ASCII)
        val decoded = try {
            Base64.getDecoder().decode(ascii)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Malformed SSHBoss sessions.key", error)
        }
        if (decoded.size != SshBossCredentials.MASTER_KEY_BYTES) {
            decoded.fill(0)
            throw IllegalArgumentException("SSHBoss sessions.key must decode to 32 bytes")
        }
        return decoded
    }

    /**
     * Decrypts and authenticates a SSHBoss `sshboss1$` saved-session password token using the 32-byte
     * `sessions.key` master key.
     */
    fun decryptSshBoss1Password(encoded: String, masterKey: ByteArray): String {
        require(masterKey.size == SshBossCredentials.MASTER_KEY_BYTES) { "The SSHBoss encryption key must be 32 bytes" }
        require(encoded.startsWith(SshBossCredentials.SSHBOSS1_PREFIX)) { "Unknown SSHBoss password format" }
        val b64 = encoded.substring(SshBossCredentials.SSHBOSS1_PREFIX.length)
        val blob = try {
            Base64.getDecoder().decode(b64)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Corrupted sshboss1 ciphertext", error)
        }
        require(blob.size >= SSHBOSS1_NONCE_BYTES + SSHBOSS1_TAG_BYTES &&
                blob.size - SSHBOSS1_NONCE_BYTES - SSHBOSS1_TAG_BYTES <= SSHBOSS1_MAX_PASSWORD_BYTES) {
            "Corrupted sshboss1 ciphertext length"
        }

        val nonce = blob.copyOfRange(0, SSHBOSS1_NONCE_BYTES)
        val cipher = blob.copyOfRange(SSHBOSS1_NONCE_BYTES, blob.size - SSHBOSS1_TAG_BYTES)
        val tag = blob.copyOfRange(blob.size - SSHBOSS1_TAG_BYTES, blob.size)

        val encKey = hmacSha256(masterKey, SSHBOSS1_ENC_KEY_LABEL)
        val macKey = hmacSha256(masterKey, SSHBOSS1_MAC_KEY_LABEL)
        var plainBytes: ByteArray? = null
        try {
            val expectedTag = hmacSha256(macKey, SSHBOSS1_TAG_LABEL, nonce, cipher)
            val tagValid = MessageDigest.isEqual(expectedTag, tag)
            expectedTag.fill(0)
            require(tagValid) { "SSHBoss session password authentication failed" }

            plainBytes = xorKeystream(encKey, nonce, cipher)
            return SshBossText.decodeUtf8Strict(plainBytes, "Decrypted SSHBoss password is not valid UTF-8")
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
