package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.EntryDetailsPresentation
import com.fairuniversal.offlineotp.domain.SshBossBackupCrypto
import com.fairuniversal.offlineotp.domain.SshBossBackupReader
import com.fairuniversal.offlineotp.domain.SshBossExport
import com.fairuniversal.offlineotp.domain.SshBossExportCrypto
import com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec
import java.security.GeneralSecurityException
import javax.crypto.spec.SecretKeySpec

/**
 * Credential interchange with SSHBoss (`https://github.com/unsubstantiation/SSHBoss`): reads the
 * encrypted category backup SSHBoss writes, and writes the encrypted credential file SSHBoss
 * imports. Formats and record interpretation are shared; this adapter supplies the JVM primitives
 * and the [Entry] conversion.
 */
object SshBossCredentials {
    const val MAX_FILE_BYTES = SshBossBackupReader.MAX_FILE_BYTES

    private object Crypto : SshBossBackupCrypto, SshBossExportCrypto {
        override fun derive(password: String, salt: ByteArray): ByteArray =
            Argon2id.deriveFromPassword(password, salt, 64 * 1024, 3, 1, Constants.ARGON2_HASH_LENGTH)
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
            CryptoPrimitives.decryptWithAad(SecretKeySpec(key, "AES"), nonce, ciphertext, aad)
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray =
            CryptoPrimitives.encryptWithAad(SecretKeySpec(key, "AES"), nonce, plaintext, aad)
    }

    /** True when [bytes] starts with the header of an encrypted SSHBoss backup. */
    @JvmStatic
    fun isEncryptedVault(bytes: ByteArray?): Boolean = bytes != null && SshBossBackupReader.hasHeader(bytes)

    /** Imports the sessions and SSH keys of an encrypted SSHBoss backup. */
    @JvmStatic
    @Throws(GeneralSecurityException::class)
    fun importBytes(bytes: ByteArray, password: String?): ArrayList<Entry> =
        VaultJson.stringToEntries(openVaultToJson(bytes, password))

    /** The same backup as a serialized vault document, for [EncryptedBackupCodec.open]. */
    @JvmStatic
    @Throws(GeneralSecurityException::class)
    fun openVaultToJson(bytes: ByteArray, password: String?): String {
        val reply = SshBossBackupReader(Crypto).open(bytes, password)
        return reply.json ?: throw IllegalArgumentException("SSHBoss backup import failed: ${reply.error}")
    }

    /** Encrypts all `SSH_KEY` and `PASSWORD` entries from [entries] for SSHBoss's credential-vault import. */
    @JvmStatic
    @JvmOverloads
    @Throws(GeneralSecurityException::class)
    fun exportVault(
        entries: List<Entry>,
        password: String,
        salt: ByteArray = CryptoPrimitives.generateRandom(SshBossExport.SALT_BYTES),
        nonce: ByteArray = CryptoPrimitives.generateRandom(SshBossExport.NONCE_BYTES)
    ): ByteArray = export(entries, password, salt, nonce)

    /** Explicit unencrypted export. Callers must obtain informed opt-in; never infer from a blank password. */
    @JvmStatic
    fun exportPlain(entries: List<Entry>): ByteArray = export(entries, null, null, null)

    private fun export(entries: List<Entry>, password: String?, salt: ByteArray?, nonce: ByteArray?): ByteArray {
        // The shared writer keeps complete records and exact password payloads, so fields this
        // build does not know survive.
        val reply = SshBossExport(Crypto).exportFile(VaultJson.entriesToString(entries), password, salt, nonce)
        return reply.bytes ?: throw IllegalArgumentException("SSHBoss export failed: ${reply.error}")
    }

    /** The shared UTC timestamped filename every client writes. */
    @JvmStatic
    @JvmOverloads
    fun exportFilename(epochMillis: Long = System.currentTimeMillis(), plainText: Boolean = false): String =
        SshBossInterchangeCodec.sessionFilename(epochMillis, plainText)

    /** A `PASSWORD` entry's fields for the details dialog, with session data as readable lines. */
    @JvmStatic
    fun formatPasswordDetails(fields: PasswordMaterial.Fields): String = EntryDetailsPresentation.format(
        EntryDetailsPresentation.passwords(fields.columns(), fields.columns().map { fields.value(it) }))
}
