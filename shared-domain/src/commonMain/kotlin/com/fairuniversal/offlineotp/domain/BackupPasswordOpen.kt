package com.fairuniversal.offlineotp.domain

enum class BackupPasswordOpenFailure { PASSWORD, TOO_LARGE, TRUNCATED, VERSION, ITERATIONS, PARAMETERS, AUTHENTICATION }
class BackupPasswordOpenResult internal constructor(private var output: ByteArray?, val failure: BackupPasswordOpenFailure?) {
    /** VERSION's exported enum name can collide with NSObject.version in Swift. */
    val unsupportedVersion: Boolean get() = failure == BackupPasswordOpenFailure.VERSION
    fun bytes(): ByteArray? = output?.copyOf()
    fun destroy() { output?.fill(0); output = null }
    override fun toString() = "BackupPasswordOpenResult(redacted)"
}

/** Authenticated bytes for current OOTP and historical PBKDF2 backups. No dispatch fallback,
 * document parsing, files or settings. Header fields select the KDF, never an authentication retry.
 */
class BackupPasswordOpen(private val crypto: VaultCryptoEngine) {
    private val protocol = VaultProtocol()
    fun open(password: String, bytes: ByteArray): BackupPasswordOpenResult {
        if (password.length !in 1..EntryMetadata.MAX_TEXT_CHARS) return failed(BackupPasswordOpenFailure.PASSWORD)
        if (bytes.size > VaultProtocol.MAX_DOCUMENT_BYTES) return failed(BackupPasswordOpenFailure.TOO_LARGE)
        if (protocol.isVault(bytes) || protocol.isLinScp(bytes)) return failed(BackupPasswordOpenFailure.PARAMETERS)
        val parsed = protocol.backupHeader(bytes, bytes.size)
        val header = parsed.header ?: return failed(when (parsed.failure) {
            ProtocolFailure.SIZE -> BackupPasswordOpenFailure.TRUNCATED
            ProtocolFailure.VERSION -> BackupPasswordOpenFailure.VERSION
            ProtocolFailure.PARAMETERS -> if (protocol.isBackup(bytes)) BackupPasswordOpenFailure.PARAMETERS else BackupPasswordOpenFailure.ITERATIONS
            else -> BackupPasswordOpenFailure.PARAMETERS
        })
        val salt = header.salt()
        var key: ByteArray? = null
        var encrypted: ByteArray? = null
        return try {
            key = if (header.kdf == ProtocolKdf.ARGON2ID)
                crypto.argon2id(password, salt, header.memoryKiB, header.iterations, header.parallelism, 32)
            else crypto.pbkdf2(password, salt, header.iterations)
            encrypted = bytes.copyOfRange(header.encryptedOffset, bytes.size)
            BackupPasswordOpenResult(crypto.open(encrypted, key, byteArrayOf()), null)
        } catch (_: Exception) { failed(BackupPasswordOpenFailure.AUTHENTICATION) }
        finally { salt.fill(0); key?.fill(0); encrypted?.fill(0) }
    }
    /** Historical andOTP format is opt-in only; never called by open or auto detection. */
    fun openPre063(password: String, bytes: ByteArray): BackupPasswordOpenResult {
        if (password.length !in 1..EntryMetadata.MAX_TEXT_CHARS) return failed(BackupPasswordOpenFailure.PASSWORD)
        if (bytes.size > VaultProtocol.MAX_DOCUMENT_BYTES) return failed(BackupPasswordOpenFailure.TOO_LARGE)
        if (protocol.select(bytes, bytes.size, "andotp", "pre063").route != BackupRoute.ANDOTP_PRE063)
            return failed(BackupPasswordOpenFailure.PARAMETERS)
        val passwordBytes = try { password.encodeToByteArray(throwOnInvalidSequence = true) }
            catch (_: Exception) { return failed(BackupPasswordOpenFailure.PASSWORD) }
        var key: ByteArray? = null
        return try {
            key = crypto.sha256(passwordBytes)
            BackupPasswordOpenResult(crypto.open(bytes, key, byteArrayOf()), null)
        } catch (_: Exception) { failed(BackupPasswordOpenFailure.AUTHENTICATION) }
        finally { passwordBytes.fill(0); key?.fill(0) }
    }
    private fun failed(failure: BackupPasswordOpenFailure) = BackupPasswordOpenResult(null, failure)
    override fun toString() = "BackupPasswordOpen(redacted)"
}
