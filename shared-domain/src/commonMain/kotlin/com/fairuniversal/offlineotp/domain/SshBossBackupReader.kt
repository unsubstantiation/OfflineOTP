package com.fairuniversal.offlineotp.domain

/** Native cryptographic primitives only. Wire framing and category interpretation are common. */
interface SshBossBackupCrypto {
    fun derive(password: String, salt: ByteArray): ByteArray
    fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray
}

/** Current SSHBoss portable category backup. No plaintext, INI, master-key or old envelope fallback. */
class SshBossBackupReader(private val crypto: SshBossBackupCrypto) {
    companion object {
        const val HEADER_BYTES = 47
        const val MAX_FILE_BYTES = 16 * 1024 * 1024 + HEADER_BYTES + 16
        fun hasHeader(bytes: ByteArray): Boolean = bytes.size >= HEADER_BYTES + 16 &&
            bytes.copyOfRange(0, 8).contentEquals("sshboss-".encodeToByteArray()) &&
            (8 until 19).all { index ->
                if (index in listOf(10, 13, 16)) bytes[index] == '-'.code.toByte()
                else bytes[index] in '0'.code.toByte()..'9'.code.toByte()
            }
    }
    fun open(bytes: ByteArray, password: String?): SshBossReply {
        var key: ByteArray? = null
        var plaintext: ByteArray? = null
        var salt: ByteArray? = null
        var nonce: ByteArray? = null
        var ciphertext: ByteArray? = null
        var header: ByteArray? = null
        return try {
            require(bytes.size <= MAX_FILE_BYTES && hasHeader(bytes))
            if (password.isNullOrEmpty() || password.length > 1024 || UnicodeSurrogates.hasUnpairedSurrogates(password))
                throw SshBossFailure("INVALID_PASSWORD")
            header = bytes.copyOfRange(0, HEADER_BYTES)
            salt = bytes.copyOfRange(19, 35); nonce = bytes.copyOfRange(35, HEADER_BYTES)
            ciphertext = bytes.copyOfRange(HEADER_BYTES, bytes.size)
            key = crypto.derive(password, salt)
            require(key.size == 32)
            plaintext = try { crypto.open(key, nonce, ciphertext, header) }
                catch (_: Exception) { throw SshBossFailure("AUTHENTICATION") }
            require(plaintext.size <= EntryDocumentCodec.MAX_BYTES)
            SshBossReply(SshBossCategoryDocument().decode(plaintext.decodeToString(throwOnInvalidSequence = true)), null)
        } catch (failure: SshBossFailure) { SshBossReply(null, failure.code) }
        catch (_: Exception) { SshBossReply(null, "INVALID_FORMAT") }
        finally {
            key?.fill(0); plaintext?.fill(0); salt?.fill(0); nonce?.fill(0); ciphertext?.fill(0); header?.fill(0)
        }
    }
}
