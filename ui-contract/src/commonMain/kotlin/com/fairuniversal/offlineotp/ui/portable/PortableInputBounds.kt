package com.fairuniversal.offlineotp.ui.portable

/**
 * Toolkit-free input bounds and shared warning copy across JVM, Android and Kotlin/Native Compose forms.
 * Persisted portable-input limits alias `:shared-domain`; editor-only field and list caps stay here.
 * Desktop parity tests pin the remaining adapter bounds against their JVM format owners.
 */
object PortableInputBounds {
    /** New-vault password floor; the JVM adapter aliases it and the standalone Swift package mirrors it. */
    const val MIN_PASSWORD_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MIN_VAULT_PASSWORD_CHARS
    const val MAX_TEXT_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_TEXT_CHARS
    const val MAX_URI_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_URI_CHARS
    const val MAX_PIN_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_PIN_CHARS
    const val MAX_SHORT_TEXT_CHARS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_SHORT_TEXT_CHARS
    const val MAX_NOTE_CHARACTERS: Int = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_NOTE_CHARACTERS
    const val MAX_PASSWORD_FIELD_CHARS: Int = 64 * 1024
    const val MAX_EMAIL_CREDENTIAL_CHARS: Int = 16 * 1024
    const val MAX_EMAIL_BYTES: Int = 128 * 1024
    const val MAX_EMAIL_IDENTITIES: Int = 16
    // Existing imported accounts can have more identities than the settings editor can add.
    const val MAX_EMAIL_PASSWORD_IDENTITIES: Int = 128

    /**
     * The English paragraph above the rows of every email editor.
     *
     * It is the **default** of `EmailDialogStrings.warning`, `SharedEmailAccountStrings.warning` and
     * `SharedEmailDetailsStrings.warning` — the five dialogs read the value, so a host with resources (Android,
     * `compose_email_edit_warning`) translates the paragraph once. No shared composable refers to this constant
     * directly; `test_email_edit_warning.py` fails if one starts to.
     */
    const val EMAIL_EDIT_WARNING: String =
        "Warning: You should only make edits if you know what you are doing and that it will work. " +
            "No changes you make here will be reflected on your server, If you make a mistake in edits " +
            "you may disable your ability to connect, there is no edit history, edits are not recoverable"
}
