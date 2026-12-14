package com.fairuniversal.offlineotp.ui.unlock

/** Available shared translations only; absent keys retain the screen's existing defaults. */
object UnlockWordingResolver {
    fun of(locale: String?): UnlockStrings {
        val defaults = UnlockStrings()
        fun t(key: String, fallback: String) =
            com.fairuniversal.offlineotp.ui.portable.ComposeLocales.of(locale, key) ?: fallback
        return defaults.copy(passwordLabel = t("compose_password_label", defaults.passwordLabel),
            unlockAction = t("auth_button_unlock", defaults.unlockAction),
            unlocking = t("compose_unlocking", defaults.unlocking))
    }
}
