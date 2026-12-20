package com.fairuniversal.offlineotp.Utilities

import java.io.ByteArrayOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Test-only writer for the two FairEmail password-protected wire formats (v0 unauthenticated
 * AES-CBC, v1 AES-256-GCM), shared by the :jvm-adapters and :desktop unit tests through this module's
 * test fixtures. It exists solely so both suites feed the same bytes to the importer; it is never
 * on a main classpath.
 */
fun encryptedFairEmailBackup(version: Int, plain: ByteArray, password: String): ByteArray {
    val salt = ByteArray(16) { (it + 1).toByte() }
    val iv = ByteArray(if (version == 0) 16 else 12) { (it + 20).toByte() }
    val chars = password.toCharArray()
    val spec = PBEKeySpec(chars, salt, if (version == 0) 65536 else 120000, 256)
    chars.fill('\u0000')
    var digest: ByteArray? = null
    var encrypted: ByteArray? = null
    try {
        val keyBytes = SecretKeyFactory.getInstance(if (version == 0) "PBKDF2WithHmacSHA1" else "PBKDF2WithHmacSHA512")
            .generateSecret(spec).encoded
        digest = keyBytes
        val cipher = Cipher.getInstance(if (version == 0) "AES/CBC/PKCS5Padding" else "AES/GCM/NoPadding")
        val key = SecretKeySpec(keyBytes, "AES")
        if (version == 0) cipher.init(Cipher.ENCRYPT_MODE, key, IvParameterSpec(iv))
        else cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plain)
        encrypted = ciphertext
        return ByteArrayOutputStream().apply {
            if (version == 1) { write("___FairEmail___".toByteArray(Charsets.US_ASCII)); write(version) }
            write(salt); write(iv); write(ciphertext)
        }.toByteArray()
    } finally {
        spec.clearPassword()
        digest?.fill(0); encrypted?.fill(0); salt.fill(0); iv.fill(0)
    }
}
