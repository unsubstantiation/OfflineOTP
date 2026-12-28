package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AddEntryMenuTest {
    @Test fun otpMenuHasExactThreeQrOptions() {
        assertEquals(
            listOf("Scan QR code", "Load QR code from file", "Screenshot QR Code"),
            AddEntryMenu.otpOptions.map { it.defaultLabel }
        )
        assertEquals(
            listOf("qrCamera", "qrImageFromTools", "qrScreenshot"),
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
