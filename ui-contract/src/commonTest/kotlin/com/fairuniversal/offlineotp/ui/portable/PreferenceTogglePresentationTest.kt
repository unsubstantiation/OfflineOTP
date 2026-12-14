package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PreferenceTogglePresentationTest {
    @Test fun commonPlanChoosesNextValueAndOnlyReportsItAfterSaved() {
        val words = VaultPreferenceStrings(issuerHidden = "hidden", issuerShown = "shown",
            backupTimestampIncluded = "included", backupTimestampOmitted = "omitted", settingSaveFailed = "failed")
        for ((action, enabled, disabled) in listOf(Triple("hideIssuer", "hidden", "shown"),
            Triple("backupTimestamp", "included", "omitted"))) {
            for (current in listOf(false, true)) {
                val plan = assertNotNull(PreferenceTogglePresentation.plan(action, current))
                assertEquals(!current, plan.nextValue)
                assertEquals(if (current) disabled else enabled, plan.completion(true, words))
                assertEquals("failed", plan.completion(false, words))
            }
        }
        assertNull(PreferenceTogglePresentation.plan("unknown", false))
    }
}
