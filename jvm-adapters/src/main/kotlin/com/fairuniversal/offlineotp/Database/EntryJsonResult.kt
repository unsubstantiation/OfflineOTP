package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.PasswordMaterial
import com.fairuniversal.offlineotp.domain.EntryRecordAlgorithm
import com.fairuniversal.offlineotp.domain.EntryRecordKind
import com.fairuniversal.offlineotp.Utilities.SshConnection
import com.fairuniversal.offlineotp.Utilities.SshKeyMaterial
import com.fairuniversal.offlineotp.Utilities.EmailMaterial


/**
 * Why an entry document was rejected. The values carry no document text, field values or seeds.
 *
 * `INVALID_TEXT` covers a required text field that is missing, JSON null or not a string;
 * `INVALID_NUMBER` covers a numeric field that is not a plain integer or does not fit;
 * `INVALID_PARAMETERS` covers numbers that are well-formed but outside the entry bounds.
 */
enum class EntryJsonError {
    INVALID_TEXT, TEXT_TOO_LONG, MISSING_SECRET, INVALID_SECRET, INVALID_NUMBER,
    MISSING_COUNTER, INVALID_PARAMETERS, UNSUPPORTED_TYPE, INVALID_ALGORITHM
}

/** Closed result of parsing a single entry JSON object. */
sealed class EntryJsonResult {
    class Success(val value: ValidatedEntry) : EntryJsonResult() {
        override fun toString(): String = "EntryJsonResult.Success(redacted)"
    }
    data class Failure(val error: EntryJsonError) : EntryJsonResult()
}

/**
 * Validated entry metadata and owned seed read from an untrusted JSON document.
 *
 * Not a data class so secrets are never exposed via generated `toString`/`equals`/`copy`.
 * Stored documents encode all seeds (including mOTP) as Base32.
 */
class ValidatedEntry private constructor(
    val kind: EntryRecordKind,
    secret: ByteArray,
    val period: Int,
    val digits: Int,
    val counter: Long,
    val issuer: String,
    val label: String,
    val hiddenLabel: String,
    val algorithm: EntryRecordAlgorithm,
    val thumbnailName: String?,
    val lastUsed: Long,
    val usedFrequency: Long,
    /** The mOTP PIN, empty for every other kind and for documents written before it was stored. */
    val pin: String,
    val detailsVisible: Boolean,
    /**
     * Optional SSH connection metadata, null for every other kind and for SSH documents written
     * before these fields existed.
     */
    val sshConnection: SshConnection.Details?
) : AutoCloseable {
    private val seed: ByteArray = secret.also {
        val limit = entrySecretLimit(kind)
        require(it.isNotEmpty() && it.size <= limit)
    }.copyOf()
    private var closed = false

    init {
        try {
            // Validate owned snapshots, not mutable caller storage after copying it.
            InputPolicy.tokenParameters(period, digits, counter)
            if (kind == EntryRecordKind.SSH_KEY) {
                SshKeyMaterial.decode(seed)
                require(label.isNotBlank())
            } else {
                require(sshConnection == null)
            }
            if (kind == EntryRecordKind.PASSWORD) PasswordMaterial.decode(seed)
            if (kind == EntryRecordKind.EMAIL) EmailMaterial.decode(seed)
            if (kind == EntryRecordKind.PASSWORD || kind == EntryRecordKind.PASSWORD_ARCHIVE) require(label.isNotBlank())
            if (kind == EntryRecordKind.NOTE) {
                InputPolicy.noteFromBytes(seed)
                require(label.isNotBlank())
            }
            require(kind != EntryRecordKind.STEAM || digits == 5)
            InputPolicy.text(issuer, InputPolicy.MAX_TEXT_CHARS)
            InputPolicy.text(label, InputPolicy.MAX_TEXT_CHARS)
            InputPolicy.text(hiddenLabel, InputPolicy.MAX_TEXT_CHARS)
            InputPolicy.text(pin, InputPolicy.MAX_PIN_CHARS)
        } catch (invalid: IllegalArgumentException) {
            seed.fill(0)
            throw invalid
        }
    }

    @Synchronized
    fun copySecret(): ByteArray {
        check(!closed) { "Entry value already closed" }
        return seed.copyOf()
    }

    @Synchronized
    override fun close() {
        seed.fill(0)
        closed = true
    }

    override fun toString(): String = "ValidatedEntry(redacted)"

    companion object {
        // Only the document boundary needs this builder; the constructor rechecks invariants too.
        @JvmSynthetic
        internal fun create(
            kind: EntryRecordKind, secret: ByteArray, period: Int, digits: Int, counter: Long,
            issuer: String, label: String, hiddenLabel: String, algorithm: EntryRecordAlgorithm, thumbnailName: String?,
            lastUsed: Long, usedFrequency: Long, pin: String, detailsVisible: Boolean,
            sshConnection: SshConnection.Details?
        ): ValidatedEntry = ValidatedEntry(kind, secret, period, digits, counter, issuer, label, hiddenLabel,
            algorithm, thumbnailName, lastUsed, usedFrequency, pin, detailsVisible, sshConnection)
    }
}

/** Maximum decoded payload admitted at both the JSON and owned-entry boundaries. */
internal fun entrySecretLimit(kind: EntryRecordKind): Int = when (kind) {
    EntryRecordKind.SSH_KEY -> SshKeyMaterial.MAX_ENCODED_BYTES
    EntryRecordKind.PASSWORD, EntryRecordKind.PASSWORD_ARCHIVE -> PasswordMaterial.MAX_BYTES
    EntryRecordKind.EMAIL -> EmailMaterial.MAX_BYTES
    else -> InputPolicy.MAX_SECRET_BYTES
}
