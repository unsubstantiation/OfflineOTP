package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.FairEmailBackupCodec
import com.fairuniversal.offlineotp.domain.FairEmailImport
import com.fairuniversal.offlineotp.domain.FairEmailTransport
import com.fairuniversal.offlineotp.domain.FairEmailTransportFailure
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** JVM adapter for the shared [FairEmailImport] and [FairEmailBackupCodec]: FairEmail backups to and from email entries. */
object FairEmailBackup {
    /**
     * New entries for the accounts in a FairEmail backup: plain JSON, the gzip agent form or a
     * password-encrypted export. The caller owns them.
     *
     * @throws IllegalArgumentException when the file is not a FairEmail backup, is oversized, or
     *   (for an encrypted export) needs a password that is missing or wrong.
     */
    @JvmStatic
    fun prepare(backup: ByteArray, password: String?): ArrayList<Entry> {
        val document = FairEmailImport(JvmFairEmailTransport).importFile(backup, password, 0).json
            ?: throw IllegalArgumentException("Unsupported or invalid FairEmail backup")
        return VaultJson.stringToEntries(document).also { entries ->
            entries.forEach { it.setThumbnailFromIssuer(it.getIssuer()) }
        }
    }

    /** FairEmail's unencrypted JSON restore file. The caller must wipe the bytes after writing them. */
    @JvmStatic
    fun export(selected: List<Entry>): ByteArray {
        require(selected.isNotEmpty()) { "No email accounts selected" }
        require(selected.all { it.isEmail() }) { "Only email entries can be exported" }
        return requireNotNull(FairEmailBackupCodec().exportPlain(VaultJson.entriesToString(selected))) { "Invalid email entry" }
    }
}

private object JvmFairEmailTransport : FairEmailTransport {
    override fun derive(password: ByteArray, salt: ByteArray, version: Int): ByteArray {
        val chars = password.decodeToString().toCharArray()
        val spec = PBEKeySpec(chars, salt, if (version == 0) 65536 else 120000, 256)
        chars.fill('\u0000')
        return try {
            SecretKeyFactory.getInstance(if (version == 0) "PBKDF2WithHmacSHA1" else "PBKDF2WithHmacSHA512")
                .generateSecret(spec).encoded
        } finally { spec.clearPassword() }
    }

    override fun decrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, version: Int): ByteArray {
        val cipher = if (version == 0) unauthenticatedV0Cipher() else Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"),
            if (version == 0) IvParameterSpec(iv) else GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    override fun gunzip(input: ByteArray, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        try {
            GZIPInputStream(ByteArrayInputStream(input)).use { stream ->
                while (true) {
                    val count = stream.read(chunk)
                    if (count < 0) break
                    if (out.size() + count > limit) throw FairEmailTransportFailure("TOO_LARGE")
                    out.write(chunk, 0, count)
                }
            }
            return out.toByteArray()
        } finally { chunk.fill(0) }
    }

    /**
     * Read-only compatibility with FairEmail's headerless version 0 export.
     *
     * Upstream still selects this format in its password-protected writer (checked against
     * M66B/FairEmail commit 13403d91902ded9ee4c586ceb602e2332c469373). The file has no
     * authentication tag, so neither a padding check nor JSON validation makes it authenticated
     * encryption. Keep the exception local to this cipher factory; version 1 uses AES-GCM and
     * OfflineOTP's own vault/backups never use this construction.
     */
    private fun unauthenticatedV0Cipher(): Cipher {
        // codeql[java/weak-cryptographic-algorithm] -- Required by FairEmail's v0 wire format; this is a documented compatibility exception, not an approved construction for new data.
        return Cipher.getInstance("AES/CBC/PKCS5Padding")
    }
}
