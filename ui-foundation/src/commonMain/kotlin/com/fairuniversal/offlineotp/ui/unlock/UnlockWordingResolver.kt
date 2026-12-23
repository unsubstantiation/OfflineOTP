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
