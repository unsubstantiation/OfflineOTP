package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class PortableInputLimitsTest {
    @Test
    fun publicBoundsAreAliasesOfOnePortablePolicy() {
        assertEquals(8, PortableInputLimits.MIN_VAULT_PASSWORD_CHARS)
        assertEquals(128, PortableInputLimits.MAX_SHORT_TEXT_CHARS)
        assertEquals(PortableInputLimits.MAX_URI_CHARS, InterchangeLimits.MAX_URI_CHARS)
        assertEquals(PortableInputLimits.MAX_ENTRIES, EntryDocumentCodec.MAX_ENTRIES)
        assertEquals(PortableInputLimits.MAX_ENTRIES, RestoreWorkflow.MAX_ENTRIES)
        assertEquals(PortableInputLimits.MAX_JSON_DEPTH, EntryDocumentCodec.MAX_DEPTH)
        assertEquals(PortableInputLimits.MAX_DOCUMENT_BYTES, EntryDocumentCodec.MAX_BYTES)
        assertEquals(PortableInputLimits.MAX_DOCUMENT_BYTES, VaultProtocol.MAX_DOCUMENT_BYTES)
        assertEquals(PortableInputLimits.MAX_DOCUMENT_BYTES, VaultCryptoEngine.MAX_BYTES)
        assertEquals(PortableInputLimits.MAX_DOCUMENT_BYTES, VaultPersistenceExecutor.MAX_BYTES)
        assertEquals(PortableInputLimits.MAX_TEXT_CHARS, EntryMetadata.MAX_TEXT_CHARS)
        assertEquals(PortableInputLimits.MAX_NOTE_CHARACTERS, NoteTextPolicy.MAX_CHARACTERS)
        assertEquals(PortableInputLimits.MAX_PIN_CHARS, OtpInputLimits.MAX_PIN_CHARS)
        assertEquals(PortableInputLimits.MAX_SECRET_BYTES, InterchangeLimits.MAX_SECRET_BYTES)
        assertEquals(PortableInputLimits.MAX_PERIOD_SECONDS, InterchangeLimits.MAX_PERIOD_SECONDS)
    }
}
