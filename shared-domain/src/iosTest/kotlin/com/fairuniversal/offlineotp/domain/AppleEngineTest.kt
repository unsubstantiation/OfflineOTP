package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Executes real Apple HMAC bindings, not the JVM host seam. */
class AppleEngineTest {
    @Test fun publishedRfc6238AlgorithmsUseRealApplePrimitives() {
        val engine = OtpEngine(AppleOtpCrypto())
        for ((algorithm, seed, expected) in listOf(
            Triple(EntryRecordAlgorithm.SHA1, "12345678901234567890", "94287082"),
            Triple(EntryRecordAlgorithm.SHA256, "12345678901234567890123456789012", "46119246"),
            Triple(EntryRecordAlgorithm.SHA512, "1234567890123456789012345678901234567890123456789012345678901234", "90693936")
        )) assertEquals(expected, engine.totp(seed.encodeToByteArray(), 30, 59, 8, algorithm))
    }
    @Test fun swiftFacingSeamValidatesDocumentsAndUsesSharedInterpretation() {
        val engine = IosOtpEngine()
        assertEquals("324550", engine.code("""[{"type":"TOTP","label":"test","secret":"JBSWY3DPEHPK3PXP"}]""", 1700000000))
        assertNull(engine.code("[]", 0))
        assertNull(engine.code("not json", 0))
        assertNull(engine.code("""[{"type":"NOTE","label":"note","secret":"ME======"}]""", 0))
    }
}
