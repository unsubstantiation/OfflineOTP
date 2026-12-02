@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, dev.whyoleg.cryptography.DelicateCryptographyApi::class)

package com.fairuniversal.offlineotp.domain

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.BinarySize.Companion.bytes
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.PBKDF2
import dev.whyoleg.cryptography.algorithms.SHA1
import dev.whyoleg.cryptography.algorithms.SHA256
import dev.whyoleg.cryptography.providers.openssl3.Openssl3
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault

internal class AppleVaultCryptoPrimitives : VaultCryptoPrimitives {
    private val provider get() = CryptographyProvider.Openssl3
    override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray =
        provider.get(PBKDF2).secretDerivation(SHA1, iterations, 32.bytes, salt).deriveSecretToByteArrayBlocking(password)
    override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray =
        provider.get(AES.GCM).keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, key).cipher().encryptWithIvBlocking(nonce, plaintext, aad)
    override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
        provider.get(AES.GCM).keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, key).cipher().decryptWithIvBlocking(nonce, ciphertext, aad)
    override fun sha256(input: ByteArray): ByteArray = provider.get(SHA256).hasher().hashBlocking(input)
    override fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray = AppleOtpCrypto().hmac(EntryRecordAlgorithm.SHA256, key, input)
    override fun random(count: Int): ByteArray {
        require(count > 0)
        val output = ByteArray(count)
        try { output.usePinned { check(SecRandomCopyBytes(kSecRandomDefault, count.convert(), it.addressOf(0)) == 0) }; return output }
        catch (failure: Exception) { output.fill(0); throw failure }
    }
}

/** Explicit instance, no global provider registry or fallback. Swift callers own and clear outputs. */
class IosVaultCrypto {
    internal val engine = VaultCryptoEngine(AppleVaultCryptoPrimitives())
    private val backupWriter = EncryptedBackupWriter(VaultBackupEncryption(engine))
    fun sealFreshBackup(password: String, document: String): BackupWriteResult = backupWriter.sealResult(password, document)
    private val backupOpen = BackupPasswordOpen(engine)
    fun openPre063Backup(password: String, bytes: ByteArray): BackupPasswordOpenResult = backupOpen.openPre063(password, bytes)
    fun openBackupPassword(password: String, bytes: ByteArray): BackupPasswordOpenResult = backupOpen.open(password, bytes)
    private val containers = VaultContainerCrypto(engine)
    fun openContainer(bytes: ByteArray, key: ByteArray): VaultContainerCryptoResult = containers.open(bytes, key)
    fun sealContainer(plaintext: ByteArray, key: ByteArray, header: ByteArray): VaultContainerCryptoResult =
        containers.seal(plaintext, key, header)
    internal val passwords = VaultPasswordCredentials(object : VaultPasswordDerivation {
        override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int,
            parallelism: Int): ByteArray = engine.argon2id(password, salt, memoryKiB, iterations, parallelism, 64)
        override fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray = engine.pbkdf2(password, salt, iterations)
    })
    private val passwordOpen = VaultPasswordOpen(passwords, engine)
    fun openPassword(password: String, bytes: ByteArray, strings: Map<String, String>, integers: Map<String, Long>): VaultPasswordOpenResult {
        // Container sidecars are irrelevant, including integers outside the legacy Int domain.
        if (VaultProtocol().isVault(bytes)) return passwordOpen.open(password, bytes, emptyMap(), emptyMap())
        val checked = mutableMapOf<String, Int>()
        for ((key, value) in integers) {
            if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
                return VaultPasswordOpenResult(null, null, PersistenceReadFailure.CORRUPT)
            checked[key] = value.toInt()
        }
        return passwordOpen.open(password, bytes, strings, checked)
    }
    fun openContainerPassword(password: String, bytes: ByteArray): VaultContainerCryptoResult =
        passwordOpen.openContainer(password, bytes)
    @Throws(Exception::class)
    fun headerFromSettings(strings: Map<String, String>, integers: Map<String, Int>): ByteArray =
        VaultPasswordSettings().descriptor(strings, integers)
    private val storedPasswords = VaultStoredPasswordCredentials(passwords)
    @Throws(Exception::class)
    fun authenticateSettings(password: String, strings: Map<String, String>, integers: Map<String, Int>): VaultCredentials? =
        storedPasswords.authenticate(password, strings, integers)
    private val provisioning = VaultPasswordProvisioning(passwords, engine::random)
    @Throws(Exception::class)
    fun provisionCredentials(password: String): VaultPasswordProvision = provisioning.provision(password)
    @Throws(Exception::class)
    fun authenticateCredentials(password: String, kdf: String, salt: ByteArray, verifier: ByteArray,
        memoryKiB: Int, iterations: Int, parallelism: Int): VaultCredentials? =
        passwords.authenticate(password, kdf, salt, verifier, memoryKiB, iterations, parallelism)
    @Throws(Exception::class)
    fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int, tagLength: Int): ByteArray = engine.argon2id(password, salt, memoryKiB, iterations, parallelism, tagLength)
    @Throws(Exception::class)
    fun argon2idCredentials(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): VaultCredentials = engine.argon2idCredentials(password, salt, memoryKiB, iterations, parallelism)
    @Throws(Exception::class)
    fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray = engine.pbkdf2(password, salt, iterations)
    @Throws(Exception::class)
    fun credentials(password: String, salt: ByteArray, iterations: Int): VaultCredentials = engine.credentials(password, salt, iterations)
    @Throws(Exception::class)
    fun seal(plaintext: ByteArray, key: ByteArray, nonce: ByteArray, aad: ByteArray): ByteArray = engine.seal(plaintext, key, nonce, aad)
    @Throws(Exception::class)
    fun sealRandom(plaintext: ByteArray, key: ByteArray): ByteArray = engine.sealRandom(plaintext, key)
    @Throws(Exception::class)
    fun open(sealed: ByteArray, key: ByteArray, aad: ByteArray): ByteArray = engine.open(sealed, key, aad)
    @Throws(Exception::class)
    fun sha256(input: ByteArray): ByteArray = engine.sha256(input)
    @Throws(Exception::class)
    fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray = engine.hmacSha256(key, input)
    @Throws(Exception::class)
    fun random(count: Int): ByteArray = engine.random(count)
    fun constantTimeEquals(left: ByteArray, right: ByteArray): Boolean = engine.constantTimeEquals(left, right)
}
