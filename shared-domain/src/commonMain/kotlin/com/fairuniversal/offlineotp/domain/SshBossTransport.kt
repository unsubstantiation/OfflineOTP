package com.fairuniversal.offlineotp.domain

class SshBossBinaryReply(val bytes: ByteArray?, val error: String?) {
    fun destroy() { bytes?.fill(0) }
    override fun toString() = "SshBossBinaryReply(redacted)"
}

/** Owned operation-local buffers; borrowed input/master-key bytes are never modified. */
internal class SshBossTransport(private val crypto: SshBossCrypto) {
    private val codec = SshBossInterchangeCodec()
    fun importFile(bytes: ByteArray, password: String?, masterKey: ByteArray?): SshBossReply {
        var key: ByteArray? = null
        var plain: ByteArray? = null
        return try {
            require(bytes.isNotEmpty() && bytes.size <= EntryDocumentCodec.MAX_BYTES)
            val json = if (codec.isEncrypted(bytes)) {
                if (password.isNullOrEmpty() || password.length > 1024) throw SshBossFailure("INVALID_PASSWORD")
                require(bytes.size >= 52)
                val salt = bytes.copyOfRange(8, 24); val nonce = bytes.copyOfRange(24, 36); val cipher = bytes.copyOfRange(36, bytes.size)
                try {
                    key = crypto.derive(password, salt)
                    require(key.size == 32)
                    plain = try { crypto.open(key, nonce, cipher, SshBossInterchangeCodec.MAGIC) }
                    catch (_: Exception) { throw SshBossFailure("AUTHENTICATION") }
                    require(plain.size <= EntryDocumentCodec.MAX_BYTES)
                    codec.importDocument(plain.decodeToString(throwOnInvalidSequence = true))
                } finally { salt.fill(0); nonce.fill(0); cipher.fill(0) }
            } else {
                key = masterKey?.let { codec.parseMasterKey(it) }
                codec.importText(bytes.decodeToString(throwOnInvalidSequence = true), key) { token, master -> decryptToken(token, master) }
            }
            SshBossReply(json, null)
        } catch (failure: SshBossFailure) { SshBossReply(null, failure.code) }
        catch (_: Exception) { SshBossReply(null, "INVALID_FORMAT") }
        finally { key?.fill(0); plain?.fill(0) }
    }
    fun exportFile(document: String, password: String?, salt: ByteArray?, nonce: ByteArray?): SshBossBinaryReply {
        var plain: ByteArray? = null; var key: ByteArray? = null
        return try {
            plain = codec.exportPlain(document) ?: throw SshBossFailure("INVALID_FORMAT")
            if (password == null) {
                val output = plain; plain = null
                SshBossBinaryReply(output, null)
            } else {
                if (password.isEmpty() || password.length > 1024) throw SshBossFailure("INVALID_PASSWORD")
                require(salt != null && salt.size == 16 && nonce != null && nonce.size == 12)
                // Refuse oversized ciphertext before expensive KDF work.
                require(plain.size <= EntryDocumentCodec.MAX_BYTES - 52)
                key = crypto.derive(password, salt); require(key.size == 32)
                val cipher = crypto.seal(key, nonce, plain, SshBossInterchangeCodec.MAGIC)
                try {
                    require(cipher.size == plain.size + 16)
                    SshBossBinaryReply(SshBossInterchangeCodec.MAGIC + salt + nonce + cipher, null)
                } finally { cipher.fill(0) }
            }
        } catch (failure: SshBossFailure) { SshBossBinaryReply(null, failure.code) }
        catch (_: Exception) { SshBossBinaryReply(null, "INVALID_FORMAT") }
        finally { key?.fill(0); plain?.fill(0) }
    }
    internal fun decryptToken(encoded: String, master: ByteArray): String {
        require(master.size == 32 && encoded.startsWith(SshBossInterchangeCodec.PREFIX))
        require(encoded.length <= SshBossInterchangeCodec.PREFIX.length + ((16 + 4096 + 32 + 2) / 3) * 4)
        val blob = InterchangeEncoding.unbase64(encoded.drop(SshBossInterchangeCodec.PREFIX.length))
        var encKey: ByteArray? = null; var macKey: ByteArray? = null; var expected: ByteArray? = null
        var message: ByteArray? = null; var streamInput: ByteArray? = null; var plaintext: ByteArray? = null
        try {
            require(blob.size in 48..4144)
            encKey = crypto.hmac(master, "SSHBoss sessions file v1 encryption key".encodeToByteArray())
            macKey = crypto.hmac(master, "SSHBoss sessions file v1 authentication key".encodeToByteArray())
            require(encKey.size == 32 && macKey.size == 32)
            val cipherEnd = blob.size - 32
            val tagLabel = "sshboss1".encodeToByteArray()
            message = ByteArray(tagLabel.size + cipherEnd)
            tagLabel.copyInto(message)
            blob.copyInto(message, tagLabel.size, 0, cipherEnd)
            expected = crypto.hmac(macKey, message)
            require(expected.size == 32)
            var different = 0
            repeat(32) { different = different or (expected[it].toInt() xor blob[cipherEnd + it].toInt()) }
            if (different != 0) throw SshBossFailure("AUTHENTICATION")
            plaintext = ByteArray(cipherEnd - 16)
            streamInput = ByteArray(20); blob.copyInto(streamInput, 0, 0, 16)
            var offset = 0; var counter = 0
            while (offset < plaintext.size) {
                for (index in 0..3) streamInput[16 + index] = (counter ushr (24 - index * 8)).toByte()
                val block = crypto.hmac(encKey, streamInput)
                try {
                    require(block.size == 32)
                    val count = minOf(32, plaintext.size - offset)
                    repeat(count) { plaintext[offset + it] = (blob[16 + offset + it].toInt() xor block[it].toInt()).toByte() }
                    offset += count; counter++
                } finally { block.fill(0) }
            }
            return plaintext.decodeToString(throwOnInvalidSequence = true)
        } finally { blob.fill(0); encKey?.fill(0); macKey?.fill(0); expected?.fill(0); message?.fill(0); streamInput?.fill(0); plaintext?.fill(0) }
    }
}
