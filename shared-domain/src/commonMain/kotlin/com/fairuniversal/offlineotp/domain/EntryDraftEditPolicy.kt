package com.fairuniversal.offlineotp.domain

/** Shared admission for manual editor transitions and explicit secret-removal intent.
 * Does not inspect or retain existing secret values and does not authorize a vault write.
 */
enum class EntryKindTransitionFailure { UNSUPPORTED, SECRET_REQUIRED }

/** Only non-secret form parameters; this value never captures editor credentials. */
data class EntryDraftParameters(val digits: String, val timing: String, val algorithm: String) {
    // Form text is untrusted: a user can paste a credential into any input.
    override fun toString(): String = "EntryDraftParameters(redacted)"
}

/** A decision, never a credential. Previous values are obtained lazily by the owning adapter. */
enum class EntryDraftFieldSource {
    ENTERED, PREVIOUS, EMPTY;

    fun resolve(entered: String, previous: () -> String): String = when (this) {
        ENTERED -> entered
        PREVIOUS -> previous()
        EMPTY -> ""
    }
}

/** Non-secret decisions for assembling an admitted draft. Does not own or fetch material. */
data class EntryDraftMaterialPlan(
    val secret: EntryDraftFieldSource, val privateKey: EntryDraftFieldSource,
    val publicKey: EntryDraftFieldSource, val pin: EntryDraftFieldSource,
    val sshPassword: EntryDraftFieldSource, val hiddenLabel: EntryDraftFieldSource
)

object EntryDraftEditPolicy {
    /** Manual numeric fields use Kotlin's shared decimal parsing after the same surrounding trim. */
    fun parseInteger(text: String): Int? = text.trim().toIntOrNull()
    fun parseCounter(text: String): Long? = text.trim().toLongOrNull()

    /** OTP and mOTP editor input uses the same Unicode whitespace set on every host.
     * Notes and SSH keys are verbatim material and must never be normalized here.
     */
    fun sanitizeSecret(kind: String?, raw: String): String =
        if (kind == "NOTE" || kind == "SSH_KEY") raw else raw.filterNot { isSecretWhitespace(it) }

    private fun isSecretWhitespace(c: Char): Boolean =
        c in '\u0009'..'\u000d' || c == ' ' || c == '\u0085' || c == '\u00a0' ||
            c == '\u1680' || c in '\u2000'..'\u200a' || c == '\u2028' || c == '\u2029' ||
            c == '\u202f' || c == '\u205f' || c == '\u3000'

    /** Call only after [permits]. Presence is determined by the adapter after its existing
     * normalization. No credential, callback, native model, or result is retained here.
     */
    fun materialPlan(previousKind: String?, kind: String, secretEmpty: Boolean,
                     privateKeyEmpty: Boolean, publicKeyEmpty: Boolean, pinEmpty: Boolean,
                     sshPasswordEmpty: Boolean, hiddenLabelEmpty: Boolean,
                     clearPin: Boolean, clearSshPassword: Boolean,
                     clearHiddenLabel: Boolean): EntryDraftMaterialPlan {
        val same = previousKind != null && previousKind == kind
        fun source(empty: Boolean, mayRetain: Boolean, clear: Boolean = false) = when {
            clear -> EntryDraftFieldSource.EMPTY
            empty && mayRetain -> EntryDraftFieldSource.PREVIOUS
            else -> EntryDraftFieldSource.ENTERED
        }
        return EntryDraftMaterialPlan(
            secret = source(secretEmpty, same),
            privateKey = source(privateKeyEmpty, same && kind == "SSH_KEY"),
            publicKey = source(publicKeyEmpty, same && kind == "SSH_KEY"),
            pin = if (kind == "MOTP") source(pinEmpty, same, clearPin) else EntryDraftFieldSource.EMPTY,
            sshPassword = source(sshPasswordEmpty, previousKind != null, clearSshPassword),
            hiddenLabel = source(hiddenLabelEmpty, previousKind != null, clearHiddenLabel)
        )
    }

    fun parameters(kind: String, newEntry: Boolean, digits: String, timing: String,
                   algorithm: String): EntryDraftParameters =
        if (kind == "STEAM" && newEntry) EntryDraftParameters("5", "30", "SHA1")
        else EntryDraftParameters(digits, timing, algorithm)

    private val otpKinds = setOf("TOTP", "HOTP", "STEAM", "MOTP")

    /** Validation only: a null previous kind represents creation, not an edit. */
    fun transitionFailure(previousKind: String?, kind: String, secret: String): EntryKindTransitionFailure? {
        if (previousKind == null || previousKind == kind) return null
        if (previousKind !in otpKinds || kind !in otpKinds) return EntryKindTransitionFailure.UNSUPPORTED
        if (secret.isBlank()) return EntryKindTransitionFailure.SECRET_REQUIRED
        return null
    }

    fun permits(previousKind: String?, kind: String, secret: String,
                clearPin: Boolean, pin: String,
                clearSshPassword: Boolean, sshPassword: String,
                clearHiddenLabel: Boolean, hiddenLabel: String): Boolean {
        if (transitionFailure(previousKind, kind, secret) != null) return false
        if (previousKind == null && (clearPin || clearSshPassword || clearHiddenLabel)) return false
        if (clearPin && (kind != "MOTP" || pin.isNotEmpty())) return false
        if (clearSshPassword && (kind != "SSH_KEY" || sshPassword.isNotEmpty())) return false
        if (clearHiddenLabel && (kind == "NOTE" || kind == "SSH_KEY" || hiddenLabel.isNotEmpty())) return false
        return true
    }
}
