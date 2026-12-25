/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * JVM vectors for the entry document format: parse outcomes, the serialized field set and
 * byte-identical round trips. The Android platform's insertion-order behavior is covered by
 * EntryDocumentDeviceTest; the host org.json implementation intentionally does not promise it.
 */
package com.fairuniversal.offlineotp.Database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject


class StoredEntryTest {
    private fun success(json: JSONObject, assertions: (Entry) -> Unit) {
        val entry = Entry(json)
        try { assertions(entry) } finally { entry.destroy() }
    }

    private fun refused(document: String) {
        try { Entry(JSONObject(document)).destroy() } catch (_: IllegalArgumentException) { return }
        throw AssertionError("expected a refusal for $document")
    }

    private fun minimalDocument(): JSONObject =
        JSONObject("""{"secret":"JBSWY3DPEHPK3PXP","issuer":"Example","label":"alice",
            "digits":6,"type":"TOTP","algorithm":"SHA1","thumbnail":"Default",
            "last_used":0,"used_frequency":0,"tags":[]}""")

    @Test
    fun privacyChoiceDefaultsHiddenAndOnlyBooleanTrueReveals() {
        success(minimalDocument()) { assertFalse(it.areDetailsVisible()) }
        for (value in listOf(false, "true", 1, JSONObject.NULL)) {
            success(minimalDocument().put("details_visible", value)) { assertFalse(it.areDetailsVisible()) }
        }
        success(minimalDocument().put("details_visible", true)) { assertTrue(it.areDetailsVisible()) }
    }

    @Test
    fun privacyChoiceRoundTripsForEveryEntryKind() {
        val entries = listOf(
            Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Issuer", "OTP", com.fairuniversal.offlineotp.Utilities.TokenCalculator.HashAlgorithm.SHA1),
            Entry(Entry.OTPType.NOTE, "secret", "", "Note"),
            Entry.sshKey("public", "private", "", "SSH")
        )
        for (entry in entries) {
            assertFalse(entry.areDetailsVisible())
            assertFalse(entry.toJSON().has("details_visible"))
            assertFalse(Entry(entry.toJSON()).areDetailsVisible())
            entry.setDetailsVisible(true)
            assertTrue(Entry(entry.toJSON()).areDetailsVisible())
            entry.setDetailsVisible(false)
            assertFalse(Entry(entry.toJSON()).areDetailsVisible())
        }
    }

    @Test
    fun parsesAMinimalDocument() {
        success(minimalDocument()) { value ->
            assertEquals(Entry.OTPType.TOTP, value.getType())
            assertEquals("alice", value.getLabel())
            assertEquals("Example", value.getIssuer())
            assertEquals(30, value.getPeriod())
            assertEquals(6, value.getDigits())
            assertEquals(com.fairuniversal.offlineotp.Utilities.TokenCalculator.HashAlgorithm.SHA1, value.getAlgorithm())
            assertEquals("Default", value.getThumbnailName())
            assertEquals(10, value.getSecretSize())
            assertEquals("", value.getPin())
        }
    }

    @Test
    fun olderDocumentsDefaultTheMissingFields() {
        success(JSONObject("""{"secret":"JBSWY3DPEHPK3PXP","label":"alice"}""")) { value ->
            assertEquals(Entry.OTPType.TOTP, value.getType())
            assertEquals("", value.getIssuer())
            assertEquals(30, value.getPeriod())
            assertEquals(6, value.getDigits())
            assertEquals(com.fairuniversal.offlineotp.Utilities.TokenCalculator.HashAlgorithm.SHA1, value.getAlgorithm())
            assertEquals("Default", value.getThumbnailName())
        }
        success(JSONObject("""{"secret":"JBSWY3DPEHPK3PXP","label":"alice","type":"STEAM"}""")) { value ->
            assertEquals(5, value.getDigits())
            assertEquals(30, value.getPeriod())
        }
        success(JSONObject("""{"secret":"JBSWY3DPEHPK3PXP","label":"alice","type":"HOTP","counter":9}""")) { value ->
            assertEquals(9L, value.getCounter())
            assertEquals(30, value.getPeriod())
        }
        success(JSONObject("""{"secret":"JBSWY3DPEHPK3PXP","label":"alice","type":"MOTP","pin":"1234"}""")) { value ->
            assertEquals("1234", value.getPin())
        }
    }

    @Test
    fun motpIgnoresAStoredPeriodBecauseItNeverDrivesMotpTiming() {
        // mOTP always rolls over on TokenCalculator.MOTP_STEP_SECONDS (Entry.getTokenStepSeconds), never
        // on the stored period; serialize() never writes one and the otpauth:// parser forces 30, so a
        // "period" on an mOTP document can only come from a foreign/crafted file. The card shows the
        // actual 10-second step, never this foreign value.
        success(JSONObject(
            """{"secret":"JBSWY3DPEHPK3PXP","label":"alice","type":"MOTP","pin":"1234","period":60}""")
        ) { value ->
            assertEquals(30, value.getPeriod())
            assertEquals("1234", value.getPin())
        }
    }

    @Test
    fun nonMotpDocumentsIgnoreAStoredPin() {
        // serialize() only ever writes "pin" for mOTP; a pin on another kind is foreign/crafted data
        // and must not be carried into the parsed entry (Entry.getPin() is otherwise only read for mOTP).
        success(JSONObject(
            """{"secret":"JBSWY3DPEHPK3PXP","label":"alice","type":"TOTP","pin":"1234"}""")
        ) { value -> assertEquals("", value.getPin()) }
        success(JSONObject(
            """{"secret":"JBSWY3DPEHPK3PXP","label":"alice","type":"HOTP","counter":0,"pin":"1234"}""")
        ) { value -> assertEquals("", value.getPin()) }
    }

    @Test
    fun removedTagsAreDiscardedWithoutRetainingAnExtension() {
        for (value in listOf(JSONArray(listOf("work", "personal")), JSONObject(), JSONObject.NULL, 42)) {
            val json = minimalDocument().put("tags", value).put("future", "kept")
            val entry = Entry(json)
            try {
                assertFalse(entry.toJSON().has("tags"))
                assertEquals("kept", entry.toJSON().getString("future"))
            } finally { entry.destroy() }
        }
    }

    @Test
    fun malformedDocumentsAreRefused() {
        val secret = "\"secret\":\"JBSWY3DPEHPK3PXP\""
        for (document in listOf("{}", """{"label":"l"}""", """{"secret":"","label":"l"}""", """{"secret":"!!!","label":"l"}""",
            "{$secret}", "{$secret,\"label\":5}", "{$secret,\"label\":\"l\",\"period\":\"x\"}",
            "{$secret,\"label\":\"l\",\"type\":\"HOTP\"}", "{$secret,\"label\":\"l\",\"period\":0}",
            "{$secret,\"label\":\"l\",\"type\":\"STEAM\",\"digits\":6}", "{$secret,\"label\":\"l\",\"type\":\"YUBIKEY\"}",
            "{$secret,\"label\":\"l\",\"algorithm\":\"MD5\"}", "{$secret,\"label\":\"${"l".repeat(1025)}\"}",
            "{$secret,\"label\":\"l\",\"issuer\":\"${"i".repeat(1025)}\"}")) refused(document)
    }

    @Test
    fun theStoredTextHasTheSharedFieldOrderAndLeavesDefaultsOut() {
        val entry = Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Example", "alice",
            com.fairuniversal.offlineotp.Utilities.TokenCalculator.HashAlgorithm.SHA1)
        try {
            entry.setLastUsed(5); entry.setUsedFrequency(7)
            val stored = entry.portableJson()
            assertEquals("""{"secret":"JBSWY3DPEHPK3PXP","issuer":"Example","label":"alice","digits":6,"type":"TOTP",""" +
                """"algorithm":"SHA1","thumbnail":"${entry.getThumbnailName()}","last_used":5,"used_frequency":7,"period":30}""", stored)
            assertEquals("the document codec keeps it unchanged", "[$stored]", VaultJson.entriesToString(listOf(entry)))
        } finally { entry.destroy() }
    }
}
