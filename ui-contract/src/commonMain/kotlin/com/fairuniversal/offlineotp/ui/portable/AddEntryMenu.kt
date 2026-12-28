package com.fairuniversal.offlineotp.ui.portable

/**
 * Actions offered when adding a new OTP entry from the category-aware add button.
 */
enum class OtpAddOption(val key: String, val defaultLabel: String) {
    SCAN_QR("qrCamera", "Scan QR code"),
    LOAD_QR_FILE("qrImageFromTools", "Load QR code from file"),
    SCREENSHOT_QR("qrScreenshot", "Screenshot QR Code")
}

/**
 * Resolves the add-entry options for the currently viewed vault category.
 *
 * Viewing OTP entries opens the three-option QR import menu; other categories
 * default directly to their own creation form.
 */
object AddEntryMenu {
    val otpOptions: List<OtpAddOption> = listOf(
        OtpAddOption.SCAN_QR,
        OtpAddOption.LOAD_QR_FILE,
        OtpAddOption.SCREENSHOT_QR
    )

    fun isOtpCategory(categoryName: String?): Boolean {
        val normalized = categoryName?.trim()?.uppercase().orEmpty()
        return normalized.isEmpty() || normalized == "OTP" || normalized == "ALL" || normalized == "TOTP" || normalized == "HOTP"
    }
}
