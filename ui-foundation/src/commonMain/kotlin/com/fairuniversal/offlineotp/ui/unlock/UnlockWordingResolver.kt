package com.fairuniversal.offlineotp.ui.unlock

/** Available shared translations only; absent keys retain the screen's existing defaults. */
object UnlockWordingResolver {
    fun of(locale: String?): UnlockStrings {
        val defaults = UnlockStrings()
        fun t(key: String, fallback: String) =
            com.fairuniversal.offlineotp.ui.portable.ComposeLocales.of(locale, key) ?: fallback
        // The heading and its line resolve from the phone's auth resources too (chunk C8): hosts
        // that pass their own title/message still win, because this only sets the shared value's.
        return defaults.copy(title = t("auth_activity_title", defaults.title),
            message = t("auth_msg_authenticate", defaults.message),
            // Chunk C15: one password label on every build — the phone's `auth_hint_password`,
            // translated in every locale, instead of the English-only compose sentence.
            passwordLabel = t("auth_hint_password", defaults.passwordLabel),
            unlockAction = t("auth_button_unlock", defaults.unlockAction),
            unlocking = t("compose_unlocking", defaults.unlocking),
            securityKeyUnlockAction = t("hardware_unlock_button", defaults.securityKeyUnlockAction),
            biometricEnrollLabel = t("biometric_enable_checkbox", defaults.biometricEnrollLabel))
    }

    /**
     * The quick-unlock button's label when the host names its key (the iPhone names Face ID or
     * Touch ID; the phone names the modality in its own fixed resource, which is not this
     * template). `%1$s` is that name. Hosts ask here instead of spelling the sentence themselves
     * (docs/ui-convergence-plan.md, DV-12/DV-13).
     */
    fun biometricUnlockLabel(title: String, locale: String?): String {
        val pattern = com.fairuniversal.offlineotp.ui.portable.ComposeLocales.of(locale, "compose_biometric_unlock_label")
        return pattern?.replace("%1\$s", title) ?: UnlockStrings().biometricUnlockLabel(title)
    }
}
