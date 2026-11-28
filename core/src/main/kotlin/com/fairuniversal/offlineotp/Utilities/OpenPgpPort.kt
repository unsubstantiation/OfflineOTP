package com.fairuniversal.offlineotp.Utilities

import java.io.IOException
import java.security.GeneralSecurityException

/**
 * Platform port for credential, key and message OpenPGP operations. Native adapters use the
 * Rust backend; desktop also retains its embedded PGPainless fallback. Full-vault OpenPGP
 * backups are not supported.
 *
 * Key material crosses this boundary as opaque, standard-format byte blocks (an armored or binary
 * public certificate for recipients, a secret key ring for decryption), so no third-party PGP type
 * leaks into `:core`.
 */
interface OpenPgpPort {
    /**
     * Encrypts [plaintext] to every public certificate in [recipientKeyBlocks] and returns the
     * OpenPGP message bytes. Throws [GeneralSecurityException] for bad key material and
     * [IOException] for a provider/stream failure.
     */
    @Throws(GeneralSecurityException::class, IOException::class)
    fun encrypt(plaintext: ByteArray, recipientKeyBlocks: List<ByteArray>): ByteArray

    /**
     * Decrypts an OpenPGP [message] with [secretKeyBlock]; [passphrase] is used only when the
     * secret key is passphrase-protected and may be null for an unprotected key.
     */
    @Throws(GeneralSecurityException::class, IOException::class)
    fun decrypt(message: ByteArray, secretKeyBlock: ByteArray, passphrase: CharArray?): ByteArray
}

/** Optional capability. Signing failure must never fall back to unsigned encryption. */
interface OpenPgpSigningPort : OpenPgpPort {
    fun encryptSigned(plaintext: ByteArray, recipientKeyBlocks: List<ByteArray>,
                      signingKeyBlock: ByteArray, passphrase: CharArray): ByteArray
}
