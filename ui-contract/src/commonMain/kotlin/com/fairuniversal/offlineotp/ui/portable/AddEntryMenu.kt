package com.fairuniversal.offlineotp.ui.portable

/**
 * Actions offered when adding a new OTP entry from the add button.
 *
 * OTPs are added by QR codes only: the entry type is whatever the QR payload declares, so there is
 * no type picker. The menu lists the QR-based tools a host can actually run; a host that cannot run
 * a tool leaves its callback out and the menu simply does not offer it.
 */
enum class OtpAddOption(val key: String) {
    SCAN_QR("qrCamera"),
    LOAD_QR_FILE("qrImageFromTools"),
    SCREENSHOT_QR("qrScreenshot"),
    IMPORT_LINK("uriImport")
}

/**
 * Resolves the add-entry options for the currently viewed vault category.
 *
 * Viewing OTP entries opens the QR-tool menu; other categories (notes, SSH keys, passwords, emails)
 * default directly to their own creation form, which has no type picker.
 */
object AddEntryMenu {
    /** The full catalogue, in display order. A host shows the subset it can actually run. */
    val otpOptions: List<OtpAddOption> = listOf(
        OtpAddOption.SCAN_QR,
        OtpAddOption.LOAD_QR_FILE,
        OtpAddOption.SCREENSHOT_QR,
        OtpAddOption.IMPORT_LINK
    )

    /** Keys a host can dispatch directly through [PortableActionNavigation]. */
    val dispatchableKeys: Set<String> = otpOptions.mapTo(linkedSetOf()) { it.key }

    fun isOtpCategory(categoryName: String?): Boolean {
        val normalized = categoryName?.trim()?.uppercase().orEmpty()
        return normalized.isEmpty() || normalized == "OTP" || normalized == "ALL" || normalized == "TOTP" || normalized == "HOTP"
    }
}
