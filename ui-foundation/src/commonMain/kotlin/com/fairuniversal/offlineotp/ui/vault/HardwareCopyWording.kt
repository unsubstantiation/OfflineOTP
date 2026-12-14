package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the hardware-copy dialog. Transport notice stays the desktop default. */
object HardwareCopyWording {
    fun of(locale: String?): HardwareCopyStrings {
        val d = HardwareCopyStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return HardwareCopyStrings(
            title = t("compose_hardware_copy_title", d.title),
            chooseNote = t("compose_hardware_copy_choose_note", d.chooseNote),
            empty = t("compose_hardware_copy_empty", d.empty),
            passwordLabel = t("compose_hardware_copy_password_label", d.passwordLabel),
            transportNotice = d.transportNotice,
            confirm = t("compose_hardware_copy_confirm", d.confirm),
            dismiss = t("compose_close", d.dismiss)
        )
    }
}
