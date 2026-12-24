package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.domain.EntryMetadata
import com.fairuniversal.offlineotp.domain.EntryMetadataError
import org.junit.Assert.assertEquals
import org.junit.Test

class PortableEntryMetadataTest {
    private fun metadata(issuer: String = "Issuer") =
        EntryMetadata(issuer, "Label", "hidden", Long.MAX_VALUE, Long.MIN_VALUE, true)

    @Test fun metadataIsRedacted() = assertEquals("EntryMetadata(redacted)", metadata().toString())

    @Test fun boundsCountUtf16Units() {
        assertEquals(null, metadata("x".repeat(1024)).validationError())
        assertEquals(EntryMetadataError.TEXT_TOO_LONG, metadata("x".repeat(1025)).validationError())
        assertEquals(null, metadata("😀".repeat(512)).validationError())
        assertEquals(EntryMetadataError.TEXT_TOO_LONG, metadata("😀".repeat(513)).validationError())
        assertEquals(EntryMetadata.MAX_TEXT_CHARS, com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TEXT_CHARS)
    }
}
