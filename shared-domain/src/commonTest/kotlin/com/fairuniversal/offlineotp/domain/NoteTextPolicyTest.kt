package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NoteTextPolicyTest {
    @Test
    fun countsUnicodeScalarsAndPreservesWhitespaceText() {
        NoteTextPolicy.validate("🔐".repeat(NoteTextPolicy.MAX_CHARACTERS))
        NoteTextPolicy.validate("   ")
        assertEquals("note 🔐", NoteTextPolicy.decode("note 🔐".encodeToByteArray()))

        assertFailsWith<IllegalArgumentException> { NoteTextPolicy.validate("") }
        assertFailsWith<IllegalArgumentException> {
            NoteTextPolicy.validate("🔐".repeat(NoteTextPolicy.MAX_CHARACTERS + 1))
        }
        assertFailsWith<IllegalArgumentException> { NoteTextPolicy.validate("\uD800") }
        assertFailsWith<IllegalArgumentException> { NoteTextPolicy.validate("\uDC00") }
    }

    @Test
    fun manualNoteDraftsUseTheSameStrictPolicyAndReportInvalidSecret() {
        val drafts = EntryDraftCodec()
        assertNotNull(drafts.create("NOTE", mapOf("label" to "Private", "secret" to "🔐".repeat(200)),
            "Default", false, 0).json)
        for (note in listOf("🔐".repeat(201), "\uD800", "\uDC00")) {
            assertEquals(EntryDraftFailure.INVALID_SECRET,
                drafts.create("NOTE", mapOf("label" to "Private", "secret" to note), "Default", false, 0).error)
        }
    }

    @Test
    fun strictDecoderRejectsMalformedUtf8WithoutIncludingInputInFailure() {
        val failure = assertFailsWith<IllegalArgumentException> {
            NoteTextPolicy.decode(byteArrayOf(0xc3.toByte(), 0x28))
        }
        kotlin.test.assertEquals("Invalid note text", failure.message)
    }

    @Test
    fun everySharedDocumentReaderRejectsMalformedOrOversizedNotePayloads() {
        val codec = EntryDocumentCodec()
        fun document(bytes: ByteArray) =
            "[{\"type\":\"NOTE\",\"label\":\"Private note\",\"secret\":\"${InterchangeEncoding.base32(bytes)}\"}]"

        val accepted = codec.decode(document("🔐".repeat(NoteTextPolicy.MAX_CHARACTERS).encodeToByteArray()))
        assertNull(accepted.error)
        assertNotNull(accepted.document).destroy()

        val rejected = listOf(
            document("x".repeat(NoteTextPolicy.MAX_CHARACTERS + 1).encodeToByteArray()),
            document(byteArrayOf(0xc3.toByte(), 0x28))
        )
        for (input in rejected) assertEquals(EntryDocumentError.INVALID_ENTRY, codec.decode(input).error)
    }
}
