package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.domain.EntryMetadata
import com.fairuniversal.offlineotp.domain.EntryMetadataError
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableEntryMetadataTest {
    private fun metadata(issuer: String = "Issuer") =
        EntryMetadata(issuer, "Label", "hidden", Long.MAX_VALUE, Long.MIN_VALUE, true)

    @Test fun metadataRetainsExactNumbersAndEscapesWithoutLeakingInToString() {
        val model = metadata("quotes\" \\ </script>\n\t\u0000 日本語 😀 e\u0301")
        val encoded = model.toJson()
        assertTrue(encoded.contains("9223372036854775807"))
        assertTrue(encoded.contains("-9223372036854775808"))
        val decoded = JSONObject(encoded)
        assertEquals(model.issuer, decoded.getString("issuer"))
        assertEquals(model.lastUsed, decoded.getLong("last_used"))
        assertEquals(model.usedFrequency, decoded.getLong("used_frequency"))
        assertTrue(!decoded.has("tags"))
        assertEquals("EntryMetadata(redacted)", model.toString())
        assertTrue(!model.toString().contains("hidden"))
    }



    @Test fun sharedBoundsMatchTheLegacyContractInUtf16Units() {
        assertEquals(null, metadata("x".repeat(1024)).validationError())
        assertEquals(EntryMetadataError.TEXT_TOO_LONG, metadata("x".repeat(1025)).validationError())
        assertEquals(null, metadata("😀".repeat(512)).validationError())
        assertEquals(EntryMetadataError.TEXT_TOO_LONG, metadata("😀".repeat(513)).validationError())
        assertEquals(EntryMetadata.MAX_TEXT_CHARS, com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TEXT_CHARS)
    }

    @Test fun optionalDefaultFieldsStayOmittedAndInvalidMetadataIsNotSerialized() {
        val text = EntryMetadata("", "", "", 0, 0, false).toJson()
        val json = JSONObject(text)
        assertTrue(!json.has("hidden_label")); assertTrue(!json.has("details_visible"))
        assertEquals("", json.getString("issuer")); assertTrue(!json.has("tags"))
        var rejected = false
        try { metadata("x".repeat(1025)).toJson() } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue(rejected)
    }
}
