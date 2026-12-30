package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AddEntryMenuTest {
    @Test fun otpMenuHasTheFourQrOptions() {
        assertEquals(
            listOf(
                OtpAddOption.SCAN_QR,
                OtpAddOption.LOAD_QR_FILE,
                OtpAddOption.SCREENSHOT_QR,
                OtpAddOption.IMPORT_LINK
            ),
            AddEntryMenu.otpOptions
        )
        assertEquals(
            listOf("qrCamera", "qrImageFromTools", "qrScreenshot", "uriImport"),
            AddEntryMenu.otpOptions.map { it.key }
        )
    }

    @Test fun detectsOtpCategory() {
        assertTrue(AddEntryMenu.isOtpCategory("OTP"))
        assertTrue(AddEntryMenu.isOtpCategory("TOTP"))
        assertTrue(AddEntryMenu.isOtpCategory("HOTP"))
        assertTrue(AddEntryMenu.isOtpCategory("ALL"))
        assertTrue(AddEntryMenu.isOtpCategory(null))
        assertFalse(AddEntryMenu.isOtpCategory("PASSWORD"))
        assertFalse(AddEntryMenu.isOtpCategory("EMAIL"))
    }
}
