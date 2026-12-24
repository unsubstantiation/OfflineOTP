/*
 * Deterministic generator for the desktop golden interop fixtures under
 * corpus/golden/. It is intentionally plain Kotlin (no JUnit, no Gradle) so
 * scripts/packaging/generate-golden-fixtures.sh can compile it against the sandbox-built :jvm-adapters
 * output and the Kotlin stdlib. All salts, nonces and iteration counts are fixed vectors (see
 * golden/README.md); the only randomness in the real codecs is replaced here so regenerated
 * fixtures are byte-identical to the checked-in blobs.
 *
 * Usage: GoldenFixturesGeneratorKt <source-resources-dir> <output-dir>
 *   source-resources-dir holds the canonical expected-vault.json (the shared plaintext)
 *   output-dir receives the generator's fixture files, overwriting any previous copy
 */
package com.fairuniversal.offlineotp.packaging

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.CryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupHeader
import com.fairuniversal.offlineotp.Utilities.VaultContainer
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import javax.crypto.spec.IvParameterSpec

private const val PASSWORD = "golden-interop-password"
private const val BACKUP_ITERATIONS = 140000

fun main(args: Array<String>) {
    require(args.size == 2) { "usage: GoldenFixturesGeneratorKt <source-resources-dir> <output-dir>" }
    val source = Paths.get(args[0])
    val output = Paths.get(args[1])
    Files.createDirectories(output)

    val plaintext = Files.readAllBytes(source.resolve("expected-vault.json"))

    // Vault container: 40-byte header (salt 00..0f), GCM nonce 10..1b, header authenticated as AAD.
    // The key is the lower half of the 512-bit Argon2id derivation.
    val vaultHeader = VaultContainer.fromParameters(byteRange(0x00, Constants.ARGON2_SALT_LENGTH),
        Constants.ARGON2_MEMORY_KIB, Constants.ARGON2_ITERATIONS, Constants.ARGON2_PARALLELISM)
    val vaultKey = VaultContainer.deriveKey(PASSWORD, vaultHeader)
    val vaultNonce = byteRange(0x10, Constants.ENCRYPTION_IV_LENGTH)
    write(output.resolve("secrets.dat"), vaultHeader.bytes + vaultNonce +
        CryptoPrimitives.encryptWithAad(vaultKey, vaultNonce, plaintext, vaultHeader.bytes))

    // andOTP backup frame: 4-byte BE iterations, 12-byte salt, then nonce-prefixed AES-GCM.
    val backupSalt = byteRange(0x20, 12)
    val backupNonce = byteRange(0x30, 12)
    val backupKey = CryptoPrimitives.generateSymmetricKeyPBKDF2(PASSWORD, BACKUP_ITERATIONS, backupSalt)
    val backupCipher = CryptoPrimitives.encrypt(backupKey, IvParameterSpec(backupNonce), plaintext)
    val backup = ByteBuffer
        .allocate(4 + backupSalt.size + backupNonce.size + backupCipher.size)
        .putInt(BACKUP_ITERATIONS)
        .put(backupSalt)
        .put(backupNonce)
        .put(backupCipher)
        .array()
    write(output.resolve("otp_accounts.json.aes"), backup)

    // Argon2id backup frame: "OOTP" || 0x01 || BE32(65536) || BE32(3) || 0x04 || 16B salt || nonce-prefixed AES-GCM.
    val argonBackupSalt = byteRange(0x40, Constants.ARGON2_SALT_LENGTH)
    val argonBackupNonce = byteRange(0x50, Constants.ENCRYPTION_IV_LENGTH)
    val argonBackupKey = CryptoPrimitives.generateSymmetricKeyArgon2id(
        password = PASSWORD,
        salt = argonBackupSalt,
        memoryKiB = Constants.ARGON2_MEMORY_KIB,
        iterations = Constants.ARGON2_ITERATIONS,
        parallelism = Constants.ARGON2_PARALLELISM
    )
    val argonBackupCipher = CryptoPrimitives.encrypt(argonBackupKey, IvParameterSpec(argonBackupNonce), plaintext)
    val argonBackup = EncryptedBackupHeader.frameArgon2id(
        memoryKiB = Constants.ARGON2_MEMORY_KIB,
        iterations = Constants.ARGON2_ITERATIONS,
        parallelism = Constants.ARGON2_PARALLELISM,
        salt = argonBackupSalt,
        encrypted = argonBackupNonce + argonBackupCipher
    )
    write(output.resolve("argon2id-otp_accounts.json.aes"), argonBackup)

    // The JSON document is the source of truth for the plaintext shared by all blobs.
    write(output.resolve("expected-vault.json"), plaintext)
}

private fun byteRange(first: Int, length: Int): ByteArray =
    ByteArray(length) { (first + it).toByte() }

private fun write(target: Path, bytes: ByteArray) {
    Files.write(target, bytes)
    println("wrote $target (${bytes.size} bytes)")
}
