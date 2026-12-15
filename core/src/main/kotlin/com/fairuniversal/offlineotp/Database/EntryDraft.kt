package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.SshConnection
import com.fairuniversal.offlineotp.Utilities.TokenCalculator

/**
 * Turns the values of a manual-entry form into an [Entry].
 *
 * The Android dialog and the desktop dialog collect the same fields in different widgets, and both
 * used to assemble the entry themselves: which constructor a type uses, what a blank period means,
 * whether digits apply to a note, what an unparsable counter does. Two copies of that meant a value
 * one form accepted could be rejected by the other. The assembly lives here instead, so a type the
 * model accepts is accepted everywhere, and the two forms only differ where the platform does
 * (widgets, field-level error messages, a PIN field the desktop offers and the phone does not).
 *
 * Every constructor here validates, so a rejected draft throws [IllegalArgumentException] before any
 * caller can publish or persist it.
 */
object EntryDraft {

    /**
     * A secret is Base32 or a raw mOTP/OTP seed: whitespace is never part of it, and a pasted secret
     * is commonly broken across lines. Notes and SSH keys are free text and keep every character.
     */
    @JvmStatic
    fun sanitizeSecret(type: Entry.OTPType?, raw: String): String =
        com.fairuniversal.offlineotp.domain.EntryDraftEditPolicy.sanitizeSecret(type?.name, raw)

    /**
     * The kinds a manual-entry form offers, in the model's own order. Password and email entries
     * are structured credentials that only an import can produce, so neither form may list them.
     */
    @JvmStatic
    fun offerableTypes(): List<Entry.OTPType> =
        com.fairuniversal.offlineotp.domain.EntryDraftCodec().offerableKinds().map { Entry.OTPType.valueOf(it) }

    /** Digits for a form that typed them in; the same wording whichever dialog asked. */
    @JvmStatic
    fun digits(text: String): Int =
        com.fairuniversal.offlineotp.domain.EntryDraftEditPolicy.parseInteger(text)
            ?: throw IllegalArgumentException("Digits must be a number")

    /** Period for a form that typed it in. */
    @JvmStatic
    fun period(text: String): Int =
        com.fairuniversal.offlineotp.domain.EntryDraftEditPolicy.parseInteger(text)
            ?: throw IllegalArgumentException("Period must be a number")

    /** HOTP counter for a form that typed it in. */
    @JvmStatic
    fun counter(text: String): Long =
        com.fairuniversal.offlineotp.domain.EntryDraftEditPolicy.parseCounter(text)
            ?: throw IllegalArgumentException("HOTP counter must be a number")

    /**
     * Builds (and validates) one entry without touching its usage stamp.
     *
     * @param secret the encoded secret; for notes the note text, for SSH keys the private key.
     * @param timingText the period for TOTP/Steam, the counter for HOTP, ignored otherwise.
     * @param newEntry stamp the draft as used now, as a new entry is; an edit passes `false` and
     *   keeps the stamp the entry already carries.
     */
    @JvmStatic
    fun create(
        type: Entry.OTPType,
        issuer: String,
        label: String,
        secret: String?,
        digitsText: String,
        timingText: String,
        algorithm: TokenCalculator.HashAlgorithm,
        pin: String = "",
        publicKey: String = "",
        sshConnection: SshConnection.Details? = null,
        hiddenLabel: String = "",
        newEntry: Boolean = false
    ): Entry {
        // Notes, SSH keys and mOTP entries carry no typed OTP parameter set, so a digits field
        // they cannot show must not be able to reject them.
        if (type == Entry.OTPType.NOTE || type == Entry.OTPType.SSH_KEY || type == Entry.OTPType.MOTP) {
            val draft = when (type) {
                Entry.OTPType.NOTE -> Entry(type, secret ?: "", issuer, label, hiddenLabel)
                Entry.OTPType.SSH_KEY ->
                    Entry.sshKey(publicKey, secret ?: "", issuer, label, sshConnection).apply { setHiddenLabel(hiddenLabel) }
                // mOTP seeds are raw strings rather than Base32; the simple constructor stores them
                // verbatim and validate() enforces the seed bounds.
                else -> Entry(type, secret ?: "", issuer, label, hiddenLabel).apply {
                    if (pin.isNotEmpty()) setPin(pin)
                }
            }
            if (newEntry) EntryUsage.markImported(draft)
            return draft
        }

        val digits = digits(digitsText)
        val entry = when (type) {
            Entry.OTPType.PASSWORD, Entry.OTPType.PASSWORD_ARCHIVE ->
                throw IllegalArgumentException("Use password import")
            Entry.OTPType.EMAIL ->
                throw IllegalArgumentException("Email entries must be managed through FairEmail import/export")
            Entry.OTPType.HOTP ->
                Entry(type, secret, counter(timingText), digits, issuer, label, algorithm, hiddenLabel)
            Entry.OTPType.TOTP, Entry.OTPType.STEAM ->
                Entry(type, secret, period(timingText), digits, issuer, label, algorithm, hiddenLabel)
            // Handled above; listed so a new kind cannot silently fall through.
            Entry.OTPType.NOTE, Entry.OTPType.SSH_KEY, Entry.OTPType.MOTP ->
                throw IllegalStateException("unreachable")
        }
        // A hand-typed entry leads a "last used" list, exactly as an imported one does.
        if (newEntry) EntryUsage.markImported(entry)
        return entry
    }
}
