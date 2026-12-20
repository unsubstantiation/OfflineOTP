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

    @Test fun cardPreferenceBatchKeepsPartialEditsTypedAndPreservesStoredCopyTokens() {
        val rules = VaultPreferenceSurfaces()
        val batch = checkNotNull(rules.cardPreferenceBatch(mapOf(
            "layout" to "FULL", "tapSingle" to "COPY", "tapDouble" to "REVEAL",
            "showThumbnails" to "false", "tokenGroupSize" to "0", "unknown" to "ignored"
        ), "copy_background", "send_keystrokes")).associateBy { it.key }
        assertEquals(5, batch.size)
        assertEquals("FULL", batch.getValue("ui_card_layout").text)
        assertEquals("copy_background", batch.getValue("ui_tap_single").text)
        assertEquals("REVEAL", batch.getValue("ui_tap_double").text)
        assertEquals("BOOLEAN", batch.getValue("ui_show_thumbnails").kind)
        assertEquals(false, batch.getValue("ui_show_thumbnails").booleanValue)
        assertEquals("INTEGER", batch.getValue("ui_split_group_size").kind)
        assertEquals(0, batch.getValue("ui_split_group_size").integerValue)
        assertNull(rules.cardPreferenceBatch(mapOf("layout" to "FULL", "tokenGroupSize" to "1"), null, null))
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
