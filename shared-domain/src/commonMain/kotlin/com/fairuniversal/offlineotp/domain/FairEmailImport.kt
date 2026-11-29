package com.fairuniversal.offlineotp.domain

class FairEmailImportReply(val json: String?, val error: String?) {
    override fun toString() = "FairEmailImportReply(redacted)"
}
internal class FairEmailTransportFailure(val code: String) : IllegalArgumentException("FairEmail transport failed")
/** Returns owned outputs, borrows inputs. Providers must wipe partial outputs on failure. */
internal interface FairEmailTransport {
    fun derive(password: ByteArray, salt: ByteArray, version: Int): ByteArray
    fun decrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, version: Int): ByteArray
    fun gunzip(input: ByteArray, limit: Int): ByteArray
}

/** Bounded format selection and secret ownership; no authentication-failure format fallback.
 * Version 0 is unauthenticated CBC for upstream read compatibility only, never a vault writer.
 */
internal class FairEmailImport(private val transport: FairEmailTransport) {
    companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
        private val MAGIC = "___FairEmail___".encodeToByteArray()
        private fun gzip(input: ByteArray) = input.size >= 2 && input[0] == 0x1f.toByte() && input[1] == 0x8b.toByte()
        private fun plain(input: ByteArray): Boolean = try {
            val text = input.decodeToString(throwOnInvalidSequence = true)
            require('\u0000' !in text)
            val root = EntryJsonText.parse(text) as? EntryObject
            root != null && (root["accounts"] != null || root["identities"] != null)
        } catch (_: Exception) { false }
        fun needsPassword(input: ByteArray): Boolean = input.isNotEmpty() && input.size <= MAX_BYTES && !gzip(input) && !plain(input)
    }
    fun importFile(input: ByteArray, password: String?, now: Long): FairEmailImportReply {
        if (input.isEmpty() || input.size > MAX_BYTES) return FairEmailImportReply(null, "TOO_LARGE")
        var decrypted: ByteArray? = null
        var inflated: ByteArray? = null
        return try {
            val contents = if (gzip(input) || plain(input)) input else {
                if (password.isNullOrEmpty()) return FairEmailImportReply(null, "PASSWORD_REQUIRED")
                decrypted = decrypt(input, password)
                decrypted
            }
            val bytes = if (gzip(contents)) {
                inflated = transport.gunzip(contents, MAX_BYTES)
                if (inflated.size > MAX_BYTES) throw FairEmailTransportFailure("TOO_LARGE")
                inflated
            } else contents
            val result = FairEmailBackupCodec().importPlain(bytes, now)
            FairEmailImportReply(result.json, if (result.error == null) null else "INVALID_BACKUP")
        } catch (failure: FairEmailTransportFailure) { FairEmailImportReply(null, failure.code) }
        catch (_: Exception) { FairEmailImportReply(null, "INVALID_BACKUP") }
        finally { decrypted?.fill(0); inflated?.fill(0) }
    }
    private fun decrypt(input: ByteArray, password: String): ByteArray {
        var offset = 0
        var version = 0
        if (input.size >= MAGIC.size && MAGIC.indices.all { input[it] == MAGIC[it] }) {
            if (input.size < 16 || input[15] != 1.toByte()) throw FairEmailTransportFailure("INVALID_BACKUP")
            offset = 16; version = 1
        }
        val ivLength = if (version == 0) 16 else 12
        if (input.size < offset + 16 + ivLength + 16) throw FairEmailTransportFailure("INVALID_BACKUP")
        if (version == 0 && (input.size - offset - 16 - ivLength) % 16 != 0) throw FairEmailTransportFailure("INVALID_BACKUP")
        val salt = input.copyOfRange(offset, offset + 16)
        val iv = input.copyOfRange(offset + 16, offset + 16 + ivLength)
        val ciphertext = input.copyOfRange(offset + 16 + ivLength, input.size)
        var encodedPassword: ByteArray? = null
        var key: ByteArray? = null
        try {
            encodedPassword = password.encodeToByteArray(throwOnInvalidSequence = true)
            key = transport.derive(encodedPassword, salt, version)
            require(key.size == 32)
            val result = transport.decrypt(key, iv, ciphertext, version)
            if (result.size > MAX_BYTES) { result.fill(0); throw FairEmailTransportFailure("TOO_LARGE") }
            return result
        } catch (failure: FairEmailTransportFailure) { throw failure }
        catch (_: Exception) { throw FairEmailTransportFailure("DECRYPTION_FAILED") }
        finally { salt.fill(0); iv.fill(0); ciphertext.fill(0); encodedPassword?.fill(0); key?.fill(0) }
    }
}
