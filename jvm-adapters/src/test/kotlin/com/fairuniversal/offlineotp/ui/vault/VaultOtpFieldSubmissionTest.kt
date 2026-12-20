package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultOtpFieldSubmissionTest {
    private fun controller(operation: String, value: String): PortableVaultController = PortableVaultController().also {
        it.open(operation, 15, false)
        it.replaceDraft(mapOf((if (operation == "pinEdit") "pin" else "counter") to value))
    }
    private fun kind(operation: String) = if (operation == "pinEdit") "MOTP" else "HOTP"

    @Test fun otpEditsRequireCurrentSelectionCorrectKindAndSession() {
        for (operation in listOf("pinEdit", "counterEdit")) {
            assertEquals(null, controller(operation, "1").beginOtpField(-1, true, kind(operation), 15, true))
            assertEquals(null, controller(operation, "1").beginOtpField(0, false, kind(operation), 15, true))
            assertEquals(null, controller(operation, "1").beginOtpField(0, true, "TOTP", 15, true))
            assertEquals(null, controller(operation, "1").beginOtpField(0, true, kind(operation), 16, true))
            assertEquals(null, controller(operation, "1").beginOtpField(0, true, kind(operation), 15, false))
        }
        assertEquals(null, controller("editor", "1").beginOtpField(0, true, "HOTP", 15, true))
    }

    @Test fun countersUseExactInt64BoundsAndRejectMalformedText() {
        for (raw in listOf("abc", "", "9223372036854775808")) {
            val controller = controller("counterEdit", raw)
            assertEquals(null, controller.beginOtpField(0, true, "HOTP", 15, true))
            assertEquals("HOTP counter must be a number", controller.submitError)
        }
        for (raw in listOf("-1", Long.MAX_VALUE.toString())) {
            val controller = controller("counterEdit", raw)
            assertEquals(null, controller.beginOtpField(0, true, "HOTP", 15, true))
            assertEquals("The counter could not be saved.", controller.submitError)
        }
        for (number in listOf(0L, 9007199254740993L, Long.MAX_VALUE - 1)) {
            val controller = controller("counterEdit", " $number ")
            assertEquals(number, checkNotNull(controller.beginOtpField(4294967296L, true, "HOTP", 15, true)).counter)
        }
        val missing = controller("counterEdit", "")
        missing.replaceDraft(emptyMap())
        assertEquals(0L, checkNotNull(missing.beginOtpField(0, true, "HOTP", 15, true)).counter)
    }

    @Test fun pinHandoffIsSingleUseAndEmptyMeansExplicitClearNotMissingInput() {
        val controller = controller("pinEdit", "private-pin")
        val request = checkNotNull(controller.beginOtpField(4294967296L, true, "MOTP", 15, true))
        assertEquals(4294967296L, request.entryIndex)
        assertFalse(controller.draftSnapshot().containsKey("pin"))
        assertFalse(request.toString().contains("private-pin"))
        assertEquals("private-pin", request.takePin())
        assertEquals(null, request.takePin())
        val empty = controller("pinEdit", "")
        assertEquals("", checkNotNull(empty.beginOtpField(0, true, "MOTP", 15, true)).takePin())
        val missing = controller("pinEdit", "")
        missing.replaceDraft(emptyMap())
        assertEquals(null, missing.beginOtpField(0, true, "MOTP", 15, true))
        assertEquals(null, controller("pinEdit", "x".repeat(129)).beginOtpField(0, true, "MOTP", 15, true))
        assertTrue(controller("pinEdit", "x".repeat(128)).beginOtpField(0, true, "MOTP", 15, true) != null)
    }

    @Test fun busyFailureRetryAndSuccessAreSharedForBothFields() {
        for (operation in listOf("pinEdit", "counterEdit")) {
            val controller = controller(operation, "1234")
            val request = checkNotNull(controller.beginOtpField(0, true, kind(operation), 15, true))
            assertTrue(controller.otpFieldSurface(0).busy)
            assertFalse(controller.change(if (operation == "pinEdit") "pin" else "counter", "9999", true, false).accepted)
            assertEquals(null, controller.beginOtpField(0, true, kind(operation), 15, true))
            assertEquals(null, controller.beginPreferences(15, true, true))
            val failed = controller.completeOtpField(request, false, "Storage refused the update.", 15, true)
            assertTrue(failed.accepted)
            assertFalse(failed.closeSurface)
            assertEquals(failed.message, controller.otpFieldSurface(0).message)
            assertEquals(null, request.takePin())
            assertFalse(controller.submitting)
            if (operation == "pinEdit") {
                assertEquals(null, controller.beginOtpField(0, true, "MOTP", 15, true))
                controller.change("pin", "retry-pin", true, false)
            }
            val retry = checkNotNull(controller.beginOtpField(0, true, kind(operation), 15, true))
            assertFalse(controller.completeOtpField(request, true, null, 15, true).accepted)
            assertTrue(controller.submitting)
            val saved = controller.completeOtpField(retry, true, null, 15, true)
            assertTrue(saved.accepted)
            assertTrue(saved.closeSurface)
            assertEquals(if (operation == "pinEdit") "PIN updated." else "Counter updated.", saved.message)
            assertTrue(controller.draftSnapshot().isEmpty())
            assertEquals("", controller.navigation.key)
            assertFalse(controller.completeOtpField(retry, true, null, 15, true).accepted)
        }
    }

    @Test fun fallbackErrorsAndStaleResultsCannotModifyNewFormsOrRetainPins() {
        for (operation in listOf("pinEdit", "counterEdit")) {
            val fallback = controller(operation, "1")
            val fallbackRequest = checkNotNull(fallback.beginOtpField(0, true, kind(operation), 15, true))
            assertEquals(if (operation == "pinEdit") "The PIN could not be saved." else "The counter could not be saved.",
                fallback.completeOtpField(fallbackRequest, false, null, 15, true).message)
            for (transition in listOf("close", "open", "draft", "session", "locked")) {
                val controller = controller(operation, "1")
                val request = checkNotNull(controller.beginOtpField(0, true, kind(operation), 15, true))
                when (transition) {
                    "close" -> controller.close()
                    "open" -> controller.open("editor", 15, false)
                    "draft" -> controller.replaceDraft(mapOf("label" to "new"))
                }
                if (transition in listOf("close", "open", "draft")) assertEquals(null, request.takePin())
                val before = controller.draftSnapshot()
                assertFalse(controller.completeOtpField(request, true, null,
                    if (transition == "session") 16 else 15, transition != "locked").accepted)
                assertEquals(before, controller.draftSnapshot())
                assertEquals(null, request.takePin())
                assertFalse(controller.submitting)
            }
        }
    }
}
