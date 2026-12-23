package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PortableAppearanceTest {
    @Test fun storedValueIsNormalizedOnceForEveryHost() {
        assertEquals(PortableAppearance.LIGHT, PortableAppearance.value("light"))
        assertEquals(PortableAppearance.DARK, PortableAppearance.value(" Dark "))
        assertEquals(PortableAppearance.BLACK, PortableAppearance.value("BLACK"))
        // The phone's mode reaches the renderer as an alias for `system`; anything else is the default.
        assertEquals(PortableAppearance.SYSTEM, PortableAppearance.value("auto"))
        assertEquals(PortableAppearance.DARK, PortableAppearance.value(null))
        assertEquals(PortableAppearance.DARK, PortableAppearance.value("purple"))
    }

    @Test fun thePageModeFollowsTheOsOnlyForTheSystemValue() {
        assertEquals(PortableAppearance.AUTO, PortableAppearance.mode("system"))
        assertEquals(PortableAppearance.AUTO, PortableAppearance.mode("auto"))
        assertEquals(PortableAppearance.MANUAL, PortableAppearance.mode(null))
        for (theme in PortableAppearance.themes) {
            assertEquals(PortableAppearance.MANUAL, PortableAppearance.mode(theme))
            assertEquals(theme, PortableAppearance.theme(theme))
        }
        assertNull(PortableAppearance.theme("system"))
        assertNull(PortableAppearance.theme("auto"))
        // Never chosen is a concrete theme, not "follows the OS".
        assertEquals(PortableAppearance.DARK, PortableAppearance.theme(""))
    }

    @Test fun theAppearanceRowIsTheOnlyThemeControl() {
        // The one appearance switch is the page's only theme control; the stored vocabulary is the
        // shared `ui_theme`/`ui_theme_black_auto` pair, and the renderer's rule reads it the same way.
        assertEquals(listOf("light", "dark", "black"), PortableAppearance.themes)
        assertEquals(listOf("auto", "manual"), PortableAppearance.modes)
    }

    @Test fun aPortableVaultAnswersThePageWithItsRealState() {
        val state = PortableVaultOverview.snapshot(
            appearance = PortableAppearance.DARK,
            specialFeaturesEnabled = true,
            autoLockLabel = "5 minutes",
            revealTimeoutSeconds = 23,
            cardLayout = "STANDARD",
            searchFieldsLabel = "issuer,label"
        )
        // A portable vault is password-authenticated and password-encrypted by construction.
        assertTrue(state.authenticationRequired)
        assertTrue(state.passwordEncryption)
        assertTrue(state.passwordAuthentication)
        assertTrue(state.specialFeaturesEnabled)
        assertEquals("5 minutes", state.autoLockLabel)
        assertEquals(23, state.revealTimeoutSeconds)
        assertEquals("STANDARD", state.cardLayout)
        assertEquals("issuer,label", state.searchFieldsLabel)
        assertEquals(PortableAppearance.DARK, state.appearanceValue)
        // Nothing is invented for the rows a portable vault cannot answer.
        assertEquals(false, state.biometricEnabled)
        assertEquals(0, state.entryCount)
    }

    @Test fun thePageDrawsTheSameRowsForTheSameFacts() {
        val words = mutableSetOf<SettingsOverviewWord>()
        val groups = SettingsOverviewProjection.groups(
            PortableVaultOverview.snapshot(PortableAppearance.SYSTEM, false, "Never", 0, "STANDARD", ""),
            "en"
        ) { words.add(it); "word:" + it.name }
        // The page asks for every word once; every row is drawn on every build.
        assertEquals(SettingsOverviewWord.entries.toSet(), words)
        val keys = groups.flatMap { it.items }.map { it.key }
        val page = VaultPageBody.SETTINGS
        assertEquals(page.rows().map { it.key }, keys)
        assertEquals("word:AUTO_LOCK", groups.flatMap { it.items }.first { it.key == "autoLock" }.label)
    }
}
