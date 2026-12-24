package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.domain.InterchangeEncoding
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.InputPolicy

class SecureNoteTest {
    private fun note(text: String) = Entry(Entry.OTPType.NOTE, text, "", "Private key")

    @Test fun noteRoundTripsThroughVaultAndEncryptedBackupWithoutOtpBehavior() {
        val text = "key with spaces\nand unicode 🔐"
        val original = note(text)
        val document = VaultJson.entriesToString(listOf(original))
        val blob = EncryptedBackupCodec.seal("password", document)
        val restored = VaultJson.stringToEntries(EncryptedBackupCodec.open("password", blob)).single()
        assertEquals(Entry.OTPType.NOTE, restored.getType())
        assertEquals(text, restored.getNote())
        assertEquals(false,restored.toJSON().has("tags"))
        assertFalse(restored.isTimeBased())
        assertFalse(restored.isCounterBased())
        assertFalse(restored.updateOTP(false))
        assertFalse(restored.hasCopyableToken())
        try { restored.toUriString(); throw AssertionError("note exported as OTP") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun noteLengthIsCountedInUnicodeCharactersAndInvalidTextIsRejected() {
        assertEquals("🔐".repeat(200), note("🔐".repeat(200)).getNote())
        for (text in listOf("", "a".repeat(201), "🔐".repeat(201), "\uD800")) {
            try { note(text); throw AssertionError("invalid note accepted") }
            catch (_: IllegalArgumentException) { }
        }
        try { Entry(Entry.OTPType.NOTE, "value", "", " "); throw AssertionError("blank title") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun malformedOrOversizedNoteDocumentsFailClosed() {
        for (bytes in listOf(byteArrayOf(0xc3.toByte(), 0x28), "x".repeat(201).toByteArray())) {
            val json = JSONObject().put("type", "NOTE").put("label", "Title")
                .put("secret", InterchangeEncoding.base32(bytes))
            assertTrue(runCatching { Entry(json) }.exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals(200, InputPolicy.MAX_NOTE_CHARACTERS)
    }

}
