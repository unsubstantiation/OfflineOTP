package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CardDisplayStoredValuesTest {
    @Test fun gestureReadAndWritePreservesSpecializedCopies() {
        assertEquals("COPY", CardDisplayFields.storedTapMode(" copy_background ", "REVEAL"))
        assertEquals("COPY", CardDisplayFields.storedTapMode("send_keystrokes", "NOTHING"))
        assertEquals("REVEAL", CardDisplayFields.storedTapMode("unknown", "REVEAL"))
        assertEquals("copy_background", CardDisplayFields.storedTapToken("COPY", " copy_background "))
        assertEquals("REVEAL", CardDisplayFields.storedTapToken("REVEAL", "COPY_BACKGROUND"))
        assertNull(CardDisplayFields.storedTapToken("COPY_BACKGROUND", "COPY"))
    }

    @Test fun groupingAndPartialValidationKeepTheStoredVocabulary() {
        for (n in listOf(0, 2, 3)) assertEquals(n, CardDisplayFields.storedGroupSize(n))
        for (n in listOf(-1, 1, 4, Int.MAX_VALUE)) assertEquals(3, CardDisplayFields.storedGroupSize(n))
        val rules = VaultPreferenceSurfaces()
        assertEquals(mapOf("layout" to "FULL"), rules.cardChanges(mapOf("layout" to "FULL", "unknown" to "value")))
        for ((field, valid, invalid) in listOf(
            Triple("layout", "COMPACT", "compact"), Triple("hideIssuer", "true", "yes"),
            Triple("labelSizeSp", "12", "11"), Triple("thumbnailSizeDp", "96", "97"),
            Triple("tapToRevealTimeoutSeconds", "600", "601"), Triple("tokenGroupSize", "2", "1"),
            Triple("tapSingle", "COPY", "COPY_BACKGROUND")
        )) {
            assertEquals(mapOf(field to valid), rules.cardChanges(mapOf(field to valid)))
            assertNull(rules.cardChanges(mapOf("layout" to "FULL", field to invalid)))
        }
    }
}
