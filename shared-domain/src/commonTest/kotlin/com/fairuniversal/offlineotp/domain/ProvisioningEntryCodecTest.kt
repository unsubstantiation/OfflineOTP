package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class ProvisioningEntryCodecTest {
    private val codec = ProvisioningEntryCodec()
    private fun assemble(value: PortableOtp, fresh: Boolean = true, now: Long = 9007199254740993): EntryDraftResult {
        val seed = value.secretBytesSnapshot()
        return try { codec.assemble(value.kind.name, seed, value.period, value.digits, value.counter,
            value.issuer, value.label, value.algorithm.name, value.tags, "GitHub", fresh, now) }
        finally { seed.fill(0) }
    }
    @Test fun parsedUrisBecomeCompleteRecordsWithoutLosingParameters() {
        val links = listOf(
            "otpauth://totp/GitHub:alice?secret=JBSWY3DPEHPK3PXP&issuer=GitHub&tags=work&tags=personal",
            "otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&period=60&digits=8&algorithm=SHA512",
            "otpauth://hotp/alice?secret=JBSWY3DPEHPK3PXP&counter=42&digits=7&algorithm=SHA256",
            "otpauth://steam/alice?secret=JBSWY3DPEHPK3PXP",
            "otpauth://motp/alice?secret=4c6f72656d697073756d")
        for (link in links) {
            val value = (ProvisioningCodec.parse(link) as ProvisioningResult.Success).value
            try {
                val result = assemble(value)
                assertNull(result.error)
                val document = EntryDocumentCodec().decode(result.json!!).document!!
                try {
                    val entry = document.entries.single()
                    assertEquals(value.kind, entry.parameters.kind)
                    assertEquals(value.digits, entry.parameters.digits)
                    assertEquals(value.algorithm, entry.parameters.algorithm)
                    assertEquals(value.counter, entry.parameters.counter)
                    if (value.kind != EntryRecordKind.MOTP) assertEquals(value.period, entry.parameters.period)
                    assertEquals(value.issuer, entry.metadata.issuer)
                    assertEquals(value.label, entry.metadata.label)
                    assertEquals(value.tags, entry.metadata.tags)
                    assertEquals(9007199254740993, entry.metadata.lastUsed)
                    assertEquals(0, entry.metadata.usedFrequency)
                    assertEquals("\"GitHub\"", entry.field("thumbnail")!!.json())
                    assertFalse(entry.metadata.detailsVisible)
                    val secret = InterchangeEncoding.unbase32(entry.encodedPayload)
                    val original = value.secretBytesSnapshot()
                    try { assertContentEquals(original, secret) } finally { original.fill(0); secret.fill(0) }
                } finally { document.destroy() }
            } finally { value.destroy() }
        }
    }
    @Test fun migrationAccountAssemblyRetainsRfcTokenAndUnstampedMode() {
        val seed = "12345678901234567890".encodeToByteArray()
        val value = PortableOtp(EntryRecordKind.TOTP, seed, 30, 8, 0, "Example", "alice", EntryRecordAlgorithm.SHA1, emptyList())
        try {
            val result = assemble(value, false)
            val document = EntryDocumentCodec().decode(result.json!!).document!!
            try {
                assertEquals(0, document.entries.single().metadata.lastUsed)
                val restored = InterchangeEncoding.unbase32(document.entries.single().encodedPayload)
                try { assertContentEquals(seed, restored) } finally { restored.fill(0) }
                assertEquals(8, document.entries.single().parameters.digits)
                assertEquals(30, document.entries.single().parameters.period)
                assertEquals(EntryRecordKind.TOTP, document.entries.single().parameters.kind)
            } finally { document.destroy() }
        } finally { value.destroy(); seed.fill(0) }
    }
    @Test fun qrClassificationUsesRawInputAndReturnsOwnedParsedValues() {
        val interchange = InterchangeCodec()
        for (blank in listOf(null, "", "   ", "\n")) assertEquals("unrecognized", interchange.qr(blank).kind)
        for (migration in listOf("otpauth-migration://offline?data=abc", "OTPAUTH-MIGRATION://OFFLINE?DATA=ABC")) {
            val result = interchange.qr(migration)
            assertEquals("migration", result.kind)
            assertNull(result.value)
        }
        val input = "otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP"
        val parsed = interchange.qr(input)
        try {
            assertEquals("otp", parsed.kind)
            assertNull(parsed.error)
            assertNull(assemble(parsed.value!!).error)
        } finally { parsed.value?.destroy() }
        val invalid = interchange.qr(" $input")
        assertEquals("invalid", invalid.kind)
        assertEquals("INVALID_URI", invalid.error)
        assertNull(invalid.value)
        assertEquals("MISSING_COUNTER", interchange.qr(input.replace("totp", "hotp")).error)
    }
    @Test fun invalidRequestsDoNotMutateBorrowedSeed() {
        val seed = byteArrayOf(1, 2, 3)
        fun create(kind: String, period: Int = 30, digits: Int = 6, counter: Long = 0) = codec.assemble(kind, seed,
            period, digits, counter, "Issuer", "alice", "SHA1", emptyList(), "Default", true, 0)
        for (bad in listOf(create("NOTE"), create("invalid"), create("TOTP", 0), create("STEAM", digits = 6),
            create("HOTP", counter = Long.MAX_VALUE), create("TOTP", digits = 10))) {
            assertNull(bad.json)
            assertEquals(EntryDraftFailure.INVALID_PARAMETERS, bad.error)
        }
        assertContentEquals(byteArrayOf(1, 2, 3), seed)
        assertNull(create("TOTP").error)
        assertContentEquals(byteArrayOf(1, 2, 3), seed)
    }
}
