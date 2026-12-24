package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultPreferenceBatchTest {
    private val rules = VaultPreferenceSurfaces()

    @Test fun appearanceRequiresBothFieldsAndOnlyEnablesBlackInSystemMode() {
        fun batch(theme: String) = checkNotNull(rules.appearancePreferenceBatch(
            mapOf("theme" to theme, "blackInAuto" to "true")
        )).associateBy { it.key }
        assertEquals("dark", batch("dark").getValue("ui_theme").text)
        assertFalse(batch("dark").getValue("ui_theme_black_auto").booleanValue)
        assertTrue(batch("system").getValue("ui_theme_black_auto").booleanValue)
        assertNull(rules.appearancePreferenceBatch(mapOf("theme" to "dark")))
        assertNull(rules.appearancePreferenceBatch(mapOf("blackInAuto" to "false")))
        assertNull(rules.appearancePreferenceBatch(mapOf("theme" to " DARK ", "blackInAuto" to "false")))
        assertNull(rules.appearancePreferenceBatch(mapOf("theme" to "dark", "blackInAuto" to "yes")))
    }

    @Test fun searchSettingsReadLegacyValuesAndRejectEmptySubmissions() {
        assertEquals(listOf("LABEL", "ISSUER"), rules.storedSearchFields(null))
        assertEquals(listOf("LABEL", "ISSUER"), rules.storedSearchFields("unknown"))
        assertEquals(listOf("ISSUER"), rules.storedSearchFields(" issuer\nunknown\nISSUER "))
        val item = checkNotNull(rules.searchPreferenceBatch(listOf("ISSUER", "LABEL", "ISSUER"))).single()
        assertEquals("ui_search_includes", item.key)
        assertEquals("STRING_SET", item.kind)
        assertEquals(listOf("LABEL", "ISSUER"), item.items)
        assertNull(rules.searchPreferenceBatch(emptyList()))
        assertNull(rules.searchPreferenceBatch(listOf("LABEL", "UNKNOWN")))
    }

    @Test fun backupRetentionAcceptsOnlyThePositiveOfferedCounts() {
        // C5: 0 ("keep everything") is not offered where the timing-validated configuration
        // record applies the choice; every other shared choice is accepted as typed.
        for (keep in listOf(5, 10, 20, 50)) {
            assertEquals(mapOf("keep" to keep.toString()), rules.backupRetentionChanges(mapOf("keep" to keep.toString())))
        }
        assertEquals(mapOf("keep" to "20"), rules.backupRetentionChanges(mapOf("keep" to " 20 ")))
        assertNull(rules.backupRetentionChanges(mapOf("keep" to "0")))
        assertNull(rules.backupRetentionChanges(mapOf("keep" to "7")))
        assertNull(rules.backupRetentionChanges(mapOf("keep" to "abc")))
        assertNull(rules.backupRetentionChanges(emptyMap()))
        assertNull(rules.backupRetentionChanges(mapOf("other" to "10")))
    }

    @Test fun backupRetentionSurfaceShowsDraftOverCurrent() {
        val current = rules.backupRetention(10, emptyMap())
        assertEquals("backupRetention", current.key)
        assertEquals("10", current.sections.single().rows.single().value)
        val drafted = rules.backupRetention(10, mapOf("keep" to "50"))
        assertEquals("50", drafted.sections.single().rows.single().value)
    }

    @Test fun autoLockAcceptsDisabledTimerAndRejectsNegativeDurations() {
        val batch = checkNotNull(rules.autoLockPreferenceBatch(0, true)).associateBy { it.key }
        assertEquals(0, batch.getValue("ui_inactivity_lock_seconds").integerValue)
        assertTrue(batch.getValue("ui_relock_background").booleanValue)
        assertNull(rules.autoLockPreferenceBatch(-1, false))
    }
}
