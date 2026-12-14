package com.fairuniversal.offlineotp.ui.unlock

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the FIDO2 PRF unlock form. */
object HardwareUnlockWording {
    fun of(locale: String?): HardwareUnlockStrings {
        val d = HardwareUnlockStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return HardwareUnlockStrings(
            title = t("compose_hardware_unlock_title", d.title),
            transportNotice = t("compose_hardware_unlock_transport", d.transportNotice),
            pinLabel = t("hardware_fido_pin_hint", d.pinLabel),
            confirm = t("compose_hardware_unlock_confirm", d.confirm),
            dismiss = t("compose_hardware_unlock_back", d.dismiss),
            cancelBusy = t("compose_hardware_unlock_cancel", d.cancelBusy),
            busyNotice = t("compose_hardware_unlock_busy", d.busyNotice)
        )
    }
}
