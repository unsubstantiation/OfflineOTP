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
        // The phone's mode reaches the renderer as an alias for `system`; unknown values follow the OS.
        assertEquals(PortableAppearance.SYSTEM, PortableAppearance.value("auto"))
        assertEquals(PortableAppearance.SYSTEM, PortableAppearance.value(null))
        assertEquals(PortableAppearance.SYSTEM, PortableAppearance.value("purple"))
    }

    @Test fun thePageModeFollowsTheOsOnlyForTheSystemValue() {
        assertEquals(PortableAppearance.AUTO, PortableAppearance.mode("system"))
        assertEquals(PortableAppearance.AUTO, PortableAppearance.mode("auto"))
        assertEquals(PortableAppearance.AUTO, PortableAppearance.mode(null))
        for (theme in PortableAppearance.themes) {
            assertEquals(PortableAppearance.MANUAL, PortableAppearance.mode(theme))
            assertEquals(theme, PortableAppearance.theme(theme))
        }
        assertNull(PortableAppearance.theme("system"))
        assertNull(PortableAppearance.theme("auto"))
        assertNull(PortableAppearance.theme(""))
    }

    @Test fun theRowsEnableThemselvesFromTheSameModeThePageReports() {
        // Terminal: the phone enables exactly the theme rows its mode allows, so the desktop's theme-mode
        // row cannot disagree with the theme row beside it.
        assertTrue(ChoiceSettingsKind.THEME_MODE.enabled(automaticThemeSupported = true,
            themeMode = PortableAppearance.AUTO))
        assertTrue(ChoiceSettingsKind.BLACK_AUTO.enabled(true, PortableAppearance.AUTO))
        assertEquals(false, ChoiceSettingsKind.THEME.enabled(true, PortableAppearance.AUTO))
        assertTrue(ChoiceSettingsKind.THEME.enabled(true, PortableAppearance.MANUAL))
        assertEquals(false, ChoiceSettingsKind.BLACK_AUTO.enabled(true, PortableAppearance.MANUAL))
        // Without an automatic theme the mode row and the OS choice are gone, the theme row stays.
        assertEquals(false, ChoiceSettingsKind.THEME_MODE.enabled(false, PortableAppearance.AUTO))
        assertTrue(ChoiceSettingsKind.THEME.enabled(false, PortableAppearance.AUTO))
        // The vocabulary the rows offer is the vocabulary `value`/`theme` answer with.
        assertEquals(listOf("light", "dark", "black"), ChoiceSettingsKind.THEME.values)
        assertEquals(listOf("auto", "manual"), ChoiceSettingsKind.THEME_MODE.values)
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
        // A portable vault is password-authenticated and password-encrypted by construction, and renders
        // its own theme, so the automatic choice always exists.
        assertTrue(state.authenticationRequired)
        assertTrue(state.passwordEncryption)
        assertTrue(state.passwordAuthentication)
        assertTrue(state.automaticThemeSupported)
        assertEquals(PortableAppearance.MANUAL, state.themeMode)
        assertTrue(state.specialFeaturesEnabled)
        assertEquals("5 minutes", state.autoLockLabel)
        assertEquals(23, state.revealTimeoutSeconds)
        assertEquals("STANDARD", state.cardLayout)
        assertEquals("issuer,label", state.searchFieldsLabel)
        assertEquals(SettingsCapability.settingsPage(), state.capabilities)
        // Nothing is invented for the row a portable vault cannot answer.
        assertEquals(false, state.biometricEnabled)
        assertEquals("", state.appearanceValue)
        assertEquals(PortableAppearance.AUTO, PortableVaultOverview.snapshot(
            appearance = PortableAppearance.SYSTEM, specialFeaturesEnabled = false, autoLockLabel = "Never",
            revealTimeoutSeconds = 0, cardLayout = "STANDARD", searchFieldsLabel = "").themeMode)
    }

    @Test fun thePageDrawsTheSameRowsForTheSameFacts() {
        val words = mutableSetOf<SettingsOverviewWord>()
        val groups = SettingsOverviewProjection.groups(
            PortableVaultOverview.snapshot(PortableAppearance.SYSTEM, false, "Never", 0, "STANDARD", ""),
            "en"
        ) { words.add(it); "word:" + it.name }
        // The settings page asks for every word its own capabilities carry; the four this build cannot
        // answer (no change-password row, no issuer, no about, no appearance row) and the quick-unlock row
        // (this vault has no enrolment) are the only words it must not ask for.
        assertEquals(
            SettingsOverviewWord.entries.toSet() - setOf(SettingsOverviewWord.CHANGE_PASSWORD,
                SettingsOverviewWord.HIDE_ISSUER, SettingsOverviewWord.ABOUT,
                SettingsOverviewWord.APPEARANCE, SettingsOverviewWord.BIOMETRIC),
            words)
        val keys = groups.flatMap { it.items }.map { it.key }
        // The page's own row list decides what is drawn; a capability a portable build lacks removes a row.
        val page = VaultPageBody.SETTINGS
        val displayedOrder = page.sections.flatMap { section -> page.rows().filter { it.section == section } }
        assertEquals(displayedOrder.map { it.key }.filter { it in keys }, keys)
        assertEquals("word:AUTO_LOCK", groups.flatMap { it.items }.first { it.key == "autoLock" }.label)
    }
}
