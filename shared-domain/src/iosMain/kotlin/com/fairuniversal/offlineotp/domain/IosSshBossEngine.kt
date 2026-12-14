@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, dev.whyoleg.cryptography.DelicateCryptographyApi::class)

package com.fairuniversal.offlineotp.domain

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.providers.openssl3.Openssl3
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault

internal class AppleSshBossCrypto : SshBossCrypto, SshBossBackupCrypto {
    override fun derive(password: String, salt: ByteArray): ByteArray =
        PortableArgon2id().deriveFromPassword(password, salt, 65536, 3, 1, 32)
    override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
        CryptographyProvider.Openssl3.get(AES.GCM).keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, key)
            .cipher().decryptWithIvBlocking(nonce, ciphertext, aad)
    override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray =
        CryptographyProvider.Openssl3.get(AES.GCM).keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, key)
            .cipher().encryptWithIvBlocking(nonce, plaintext, aad)
    override fun hmac(key: ByteArray, data: ByteArray): ByteArray = AppleOtpCrypto().hmac(EntryRecordAlgorithm.SHA256, key, data)
}

class IosSshBossEngine {
    private val transport = SshBossTransport(AppleSshBossCrypto())
    fun importFile(bytes: ByteArray, password: String?, masterKey: ByteArray?): SshBossReply =
        if (masterKey != null) SshBossReply(null, "INVALID_FORMAT") else SshBossBackupReader(AppleSshBossCrypto()).open(bytes, password)
    fun exportFile(document: String, password: String?): SshBossBinaryReply {
        if (password == null) return transport.exportFile(document, null, null, null)
        val salt = ByteArray(16); val nonce = ByteArray(12)
        return try {
            for (bytes in listOf(salt, nonce)) bytes.usePinned { pinned ->
                check(SecRandomCopyBytes(kSecRandomDefault, bytes.size.convert(), pinned.addressOf(0)) == 0)
            }
            transport.exportFile(document, password, salt, nonce)
        } catch (_: Exception) { SshBossBinaryReply(null, "RANDOM_FAILED") }
        finally { salt.fill(0); nonce.fill(0) }
    }
}
