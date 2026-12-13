package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class EmailDetailsPresentationTest {
    @Test fun visibilityIsMetadataEvenWhenTranslationsAreIdenticalOrReversed() {
        for ((show, hide) in listOf("same" to "same", "localized-hide" to "localized-show")) {
            val surfaces = VaultOperationSurfaces().also {
                it.strings = VaultOperationStrings(showPasswords = show, hidePasswords = hide)
            }
            val summary = PortableEntrySummary().also {
                it.kind = "EMAIL"; it.index = 17
                it.emailDetails = listOf(PortableDetailRow("server", "example.invalid"))
            }
            for (visible in listOf(false, true)) {
                val state = surfaces.entryDetails(summary, visible)
                val toggle = state.sections.flatMap { it.rows }.first { it.key == "toggleEmailSecrets:17" }
                assertEquals(visible, toggle.checked)
                assertEquals(if (visible) hide else show, toggle.title)
                assertTrue(toggle.enabled)
            }
        }
    }
}
