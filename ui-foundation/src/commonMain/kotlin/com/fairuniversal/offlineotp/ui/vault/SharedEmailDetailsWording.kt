package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the read-only FairEmail connection details dialog. */
object SharedEmailDetailsWording {
    fun of(locale: String?): SharedEmailDetailsStrings {
        val d = SharedEmailDetailsStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return SharedEmailDetailsStrings(
            title = t("compose_email_details_title", d.title),
            unavailable = t("compose_email_details_unavailable", d.unavailable),
            editSettings = t("compose_email_details_edit_settings", d.editSettings),
            changePasswords = t("compose_email_details_change_passwords", d.changePasswords),
            showSecrets = t("compose_email_details_show_secrets", d.showSecrets),
            hideSecrets = t("compose_email_details_hide_secrets", d.hideSecrets),
            close = t("compose_close", d.close),
            warning = t("compose_email_edit_warning", d.warning)
        )
    }
}
