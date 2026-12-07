package com.fairuniversal.offlineotp.domain

/** Why a password-encrypted backup produced no document. */
enum class BackupDocumentFailure {
    /** Empty, or larger than [VaultProtocol.MAX_DOCUMENT_BYTES]. */
    SIZE,
    /** The bytes are no family this app reads, or not the family [BackupDocumentOpen.open] was asked for. */
    FORMAT,
    /** A header parsed but its framing could not be opened: truncated, unsupported version or KDF. */
    FRAMING,
    /** The authentication tag did not match, so the password or the bytes are wrong. */
    PASSWORD,
    /** The password is empty or too long for the format that was selected. */
    PARAMETERS,
    /** Authenticated plaintext that is not valid UTF-8. */
    TEXT
}

class BackupDocumentResult internal constructor(private var document: String?, val failure: BackupDocumentFailure?) {
    /** Takes the document, once. Entries are decoded by the caller, which owns what it builds. */
    fun take(): String? = document.also { document = null }
    override fun toString() = "BackupDocumentResult(redacted)"
}

/**
 * The one reader for the two backup families every host restores.
 *
 * Android, the desktop and the iPhone all restore the same bytes: a vault container this app copied,
 * its `OOTP` export, or an andOTP 0.6.3+ backup. The routing (magic bytes, then the KDF a header
 * names) lives in [VaultProtocol], and the two openers in [BackupPasswordOpen] and [VaultPasswordOpen];
 * this class is the selection between them, so no host repeats it. Format selection is explicit —
 * [BackupDocumentOpen.open] never retries another reader after an authentication failure, because a
 * second attempt would turn one wrong password into two key derivations and say nothing more.
 *
 * `auto` picks the reader from the framing, and is what a first-run restore uses: the user holds a
 * file, not a family name, and naming the wrong family refuses a good backup before its password is
 * ever used. `vault-copy` and `andotp` are the explicit overrides.
 *
 * What is not here: file IO, the entry document codec, duplicate detection and vault creation. The
 * caller owns those, because they differ per host (a first run installs a vault; a restore merges or
 * replaces entries).
 */
class BackupDocumentOpen(engine: VaultCryptoEngine) {
    private val protocol = VaultProtocol()
    private val passwords = BackupPasswordOpen(engine)
    private val containers = VaultPasswordOpen(
        VaultPasswordCredentials(object : VaultPasswordDerivation {
            override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int,
                parallelism: Int): ByteArray = engine.argon2id(password, salt, memoryKiB, iterations, parallelism, 64)
            override fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray =
                engine.pbkdf2(password, salt, iterations)
        }), engine)

    /** The reader [format] selects for these bytes, or null when no reader claims them. */
    fun route(prefix: ByteArray, totalBytes: Int, format: String): BackupRoute? =
        protocol.select(prefix, totalBytes, format).route

    fun open(password: String, bytes: ByteArray, format: String): BackupDocumentResult {
        if (bytes.isEmpty() || bytes.size > VaultProtocol.MAX_DOCUMENT_BYTES) return failed(BackupDocumentFailure.SIZE)
        val route = protocol.select(bytes, bytes.size, format).route ?: return failed(BackupDocumentFailure.FORMAT)
        var plain: ByteArray? = null
        return try {
            when (route) {
                BackupRoute.VAULT_COPY -> {
                    val opened = containers.openContainer(password, bytes)
                    try {
                        if (opened.failure != null) return failed(when (opened.failure) {
                            VaultContainerCryptoFailure.KEY -> BackupDocumentFailure.PASSWORD
                            VaultContainerCryptoFailure.INPUT -> BackupDocumentFailure.PARAMETERS
                            else -> BackupDocumentFailure.FRAMING
                        })
                        plain = opened.bytes() ?: return failed(BackupDocumentFailure.FRAMING)
                    } finally { opened.destroy() }
                }
                BackupRoute.PORTABLE, BackupRoute.ANDOTP_PBKDF2 -> {
                    val opened = passwords.open(password, bytes)
                    try {
                        if (opened.failure != null) return failed(when (opened.failure) {
                            BackupPasswordOpenFailure.PASSWORD -> BackupDocumentFailure.PARAMETERS
                            BackupPasswordOpenFailure.AUTHENTICATION -> BackupDocumentFailure.PASSWORD
                            BackupPasswordOpenFailure.TOO_LARGE -> BackupDocumentFailure.SIZE
                            BackupPasswordOpenFailure.TRUNCATED -> BackupDocumentFailure.FRAMING
                            BackupPasswordOpenFailure.VERSION -> BackupDocumentFailure.FRAMING
                            BackupPasswordOpenFailure.ITERATIONS -> BackupDocumentFailure.FRAMING
                            BackupPasswordOpenFailure.PARAMETERS -> BackupDocumentFailure.FRAMING
                            null -> BackupDocumentFailure.FRAMING
                        })
                        plain = opened.bytes() ?: return failed(BackupDocumentFailure.FRAMING)
                    } finally { opened.destroy() }
                }
                // A LinSCP vault is not a portable backup: its reader is the JVM host's.
                else -> return failed(BackupDocumentFailure.FORMAT)
            }
            val document = try { plain.decodeToString(throwOnInvalidSequence = true) }
                catch (_: Exception) { return failed(BackupDocumentFailure.TEXT) }
            BackupDocumentResult(document.removePrefix("\uFEFF"), null)
        } finally {
            plain?.fill(0)
        }
    }

    private fun failed(value: BackupDocumentFailure) = BackupDocumentResult(null, value)
    override fun toString() = "BackupDocumentOpen(redacted)"
}
