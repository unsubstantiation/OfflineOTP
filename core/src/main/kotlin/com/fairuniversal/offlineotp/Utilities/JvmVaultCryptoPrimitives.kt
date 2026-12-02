package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.VaultCryptoPrimitives
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Primitive execution only. Framing, format selection and authentication policy live in common. */
internal object JvmVaultCryptoPrimitives : VaultCryptoPrimitives {
    override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val chars = password.decodeToString(throwOnInvalidSequence = true).toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded }
        finally { chars.fill('\u0000'); spec.clearPassword() }
    }
    override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray =
        CryptoPrimitives.encryptWithAad(SecretKeySpec(key, "AES"), nonce, plaintext, aad)
    override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
        CryptoPrimitives.decryptWithAad(SecretKeySpec(key, "AES"), nonce, ciphertext, aad)
    override fun sha256(input: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(input)
    override fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256")); doFinal(input)
    }
    override fun random(count: Int): ByteArray = CryptoPrimitives.generateRandom(count)
}

/** Retains the platform key handle. Raw/device vault reads never call getEncoded. */
internal class JvmVaultKeyDecryption(private val key: javax.crypto.SecretKey) : com.fairuniversal.offlineotp.domain.VaultKeyDecryption {
    override fun portableKeySize(): Int {
        val raw = key.encoded ?: return -1
        return try { raw.size } finally { raw.fill(0) }
    }
    override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
        CryptoPrimitives.decryptWithAad(key, nonce, ciphertext, aad)
}
