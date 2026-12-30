package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.OtpAddOption

/**
 * Wording for the shared add-OTP tool menu.
 *
 * OTPs are added by QR codes only, so the add button opens a small menu of the QR-based tools a
 * host can run rather than a type picker. Same rule as the other shared wording values:
 * `:ui-foundation` may not depend on `:jvm-adapters`, so the messages sit beside the menu with the
 * English text as the default, and a host that has translations resolves them (Android:
 * `AndroidAddOtpMenuStrings.of(context)`).
 *
 * The four tool labels are separate fields, not one template: each names a distinct import action
 * and a translator may need different wording for each.
 */
data class SharedAddOtpMenuStrings(
    val title: String = "Add OTP entry",
    val scanQr: String = "Scan QR code",
    val loadQrImage: String = "Load QR image",
    val screenshotQr: String = "Screenshot QR code",
    val importLink: String = "Import an otpauth:// link",
    val close: String = "Close"
) {
    /** The label for [option], so the menu body never spells visible text itself. */
    fun label(option: OtpAddOption): String = when (option) {
        OtpAddOption.SCAN_QR -> scanQr
        OtpAddOption.LOAD_QR_FILE -> loadQrImage
        OtpAddOption.SCREENSHOT_QR -> screenshotQr
        OtpAddOption.IMPORT_LINK -> importLink
    }
}
