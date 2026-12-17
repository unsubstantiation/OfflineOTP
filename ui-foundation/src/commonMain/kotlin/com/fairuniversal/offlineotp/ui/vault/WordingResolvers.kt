package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/**
 * Locale-resolved wording for the dialogs the desktop host draws.
 *
 * These value classes already held every sentence, but the host constructed them with no locale, so
 * the words could not follow the same catalogue the vault and the page chrome read. A resolver names
 * the catalogue key each field already has on Android and falls back to the class's English default
 * for a key the catalogue does not carry — the same fallback a phone gets for a locale without that
 * resource. A field with no key at all is passed `null` rather than an invented name: the catalogue
 * is generated from declared resources, so a made-up key would translate nothing and hide the gap.
 *
 * What the catalogue carries today: the preferences-export words and the three progress verbs. The
 * copy-field labels have keys for the five that exist; the rest, and every recovery sentence in
 * `VaultFailureStrings`, have no translated face on any build and stay at the shared English default.
 * Adding a translation needs a key here, not an edit in a host.
 */
object PreferencesExportWording {
    fun of(locale: String?): PreferencesExportStrings {
        val d = PreferencesExportStrings()
        fun t(key: String?, fallback: String) = key?.let { ComposeLocales.of(locale, it) } ?: fallback
        return PreferencesExportStrings(
            title = t("compose_preferences_export_title", d.title),
            message = t("compose_preferences_export_message", d.message),
            backupPasswordLabel = t("preferences_export_with_secrets", d.backupPasswordLabel),
            confirmLabel = t("compose_preferences_export_destination", d.confirmLabel),
            dismissLabel = t("compose_cancel", d.dismissLabel)
        )
    }
}

object CopyFieldWording {
    fun of(locale: String?): CopyFieldStrings {
        val d = CopyFieldStrings()
        fun t(key: String?, fallback: String) = key?.let { ComposeLocales.of(locale, it) } ?: fallback
        return CopyFieldStrings(
            tokenOrNote = t(null, d.tokenOrNote),
            account = t(null, d.account),
            password = t("compose_email_password_field", d.password),
            username = t(null, d.username),
            publicKey = t("ssh_public_key", d.publicKey),
            privateKey = t("ssh_private_key", d.privateKey),
            connectionPassword = t(null, d.connectionPassword),
            incomingPassword = t("compose_email_account_incoming_password", d.incomingPassword),
            outgoingPassword = t("compose_email_account_outgoing_password", d.outgoingPassword)
        )
    }
}

object SharedProgressWording {
    fun of(locale: String?): SharedProgressStrings {
        val d = SharedProgressStrings()
        fun t(key: String?, fallback: String) = key?.let { ComposeLocales.of(locale, it) } ?: fallback
        return SharedProgressStrings(
            working = t("compose_progress_working", d.working),
            saving = t("compose_progress_saving", d.saving),
            exporting = t("compose_progress_exporting", d.exporting)
        )
    }
}
