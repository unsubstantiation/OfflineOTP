package com.fairuniversal.offlineotp.domain

/**
 * The Swift face of [BackupDocumentOpen], the one reader for every host. The bytes and the
 * selected format cross the framework boundary; routing, framing, the BOM strip and the
 * authenticated open stay in the shared reader Android and desktop already call.
 *
 * `null` means these bytes are an SSHBoss document: the shared reader refuses them (their
 * reader is the JVM host's), so the bridge hands them to its own host callback instead.
 */
class IosBackupDocumentOpen {
    private val reader = BackupDocumentOpen(VaultCryptoEngine(AppleVaultCryptoPrimitives()))

    fun open(password: String, bytes: ByteArray, format: String): BackupDocumentResult? =
        if (bytes.isNotEmpty() && reader.route(bytes, bytes.size, format) == BackupRoute.SSHBOSS) null
        else reader.open(password, bytes, format)
}
