package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Required native-provider evidence in the Apple simulator gate, not replaced by JVM tests. */
class AppleFairEmailImportTest {
    @Test fun bothEncryptedUpstreamFormatsAndCompressionMatchIndependentFixtures() {
        val importer = IosFairEmailImporter()
        val expected = importer.importFile(FairEmailVectors.bytes(FairEmailVectors.plain), null, 9007199254740993).json
        assertNotNull(expected)
        for (fixture in listOf(FairEmailVectors.gzip, FairEmailVectors.v0Plain, FairEmailVectors.v0Gzip, FairEmailVectors.v1Plain, FairEmailVectors.v1Gzip)) {
            val result = importer.importFile(FairEmailVectors.bytes(fixture), FairEmailVectors.password, 9007199254740993)
            assertNull(result.error); assertEquals(expected, result.json)
        }
    }
    @Test fun passwordsAndGcmAuthenticationFailuresNeverPublishPlaintext() {
        val importer = IosFairEmailImporter()
        for (fixture in listOf(FairEmailVectors.v0Plain, FairEmailVectors.v1Gzip)) {
            val result = importer.importFile(FairEmailVectors.bytes(fixture), "wrong", 0)
            assertEquals("DECRYPTION_FAILED", result.error); assertNull(result.json)
        }
        val tampered = FairEmailVectors.bytes(FairEmailVectors.v1Gzip)
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 1).toByte()
        assertEquals("DECRYPTION_FAILED", importer.importFile(tampered, FairEmailVectors.password, 0).error)
    }
    @Test fun inflaterChecksCrcTruncationTailsAndExactOutputCeiling() {
        val transport = AppleFairEmailTransport()
        val gzip = FairEmailVectors.bytes(FairEmailVectors.gzip)
        val plain = FairEmailVectors.bytes(FairEmailVectors.plain)
        val output = transport.gunzip(gzip, plain.size)
        try { assertContentEquals(plain, output) } finally { output.fill(0) }
        assertEquals("TOO_LARGE", assertFailsWith<FairEmailTransportFailure> { transport.gunzip(gzip, plain.size - 1) }.code)
        val crc = gzip.copyOf(); crc[crc.size - 8] = (crc[crc.size - 8].toInt() xor 1).toByte()
        for (bad in listOf(crc, gzip.copyOf(gzip.size - 1), gzip + byteArrayOf(1), gzip + gzip)) {
            assertEquals("INVALID_BACKUP", assertFailsWith<FairEmailTransportFailure> { transport.gunzip(bad, 8192) }.code)
        }
        plain.fill(0)
    }
}
