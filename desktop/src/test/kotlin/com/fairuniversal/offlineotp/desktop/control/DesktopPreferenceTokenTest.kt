package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.PasswordVault
import com.fairuniversal.offlineotp.Utilities.PreferenceTokens
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.nio.file.Files
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The desktop used to read display settings with `Enum.valueOf`, which accepts only the exact
 * stored spelling. Android stores `default`, `truncate` and `unsorted` — its list preferences
 * and its first-run defaults are lower case — so a preferences document exported from the phone was
 * applied here and then read as the fallback: the user's choice silently did not move.
 */
class DesktopPreferenceTokenTest {
    private fun withController(block: (VaultController, PasswordVault) -> Unit) {
        val dir = Files.createTempDirectory("preference-tokens-").toFile()
        try {
            val vault = DesktopStorage.open(dir)
            block(VaultController(vault), vault)
        } finally { dir.deleteRecursively() }
    }

    @Test fun aLowerCaseSettingWrittenByThePhoneReadsTheSameHere() {
        withController { controller, vault ->
            vault.preferences.putString(PreferencesExport.UI_CARD_LAYOUT, "full")
            vault.preferences.putString(PreferencesExport.UI_LABEL_DISPLAY, "multiline")
            vault.preferences.putString(PreferencesExport.UI_SORT_MODE, "issuer")
            assertEquals(Constants.CardLayouts.FULL, controller.savedCardLayout())
            assertEquals(Constants.LabelDisplay.MULTILINE, controller.savedLabelDisplay())
            assertEquals(Constants.SortMode.ISSUER, controller.savedSortMode())
        }
    }

    @Test fun paddingAndUnknownTokensStillFallBackToTheDefault() {
        withController { controller, vault ->
            vault.preferences.putString(PreferencesExport.UI_CARD_LAYOUT, "  compact \n")
            vault.preferences.putString(PreferencesExport.UI_LABEL_DISPLAY, "future-mode")
            vault.preferences.putString(PreferencesExport.UI_SORT_MODE, "2147483648")
            assertEquals(Constants.CardLayouts.COMPACT, controller.savedCardLayout())
            assertEquals(Constants.LabelDisplay.TRUNCATE, controller.savedLabelDisplay())
            assertEquals(Constants.SortMode.UNSORTED, controller.savedSortMode())
        }
    }

    @Test fun theSharedParseDoesNotDependOnTheDefaultLocale() {
        // Locale-sensitive uppercasing changes the i in issuer; parsing must remain locale-independent.
        val prior = Locale.getDefault()
        try {
            Locale.setDefault(Locale("tr", "TR"))
            assertEquals(Constants.SortMode.ISSUER,
                PreferenceTokens.parse(Constants.SortMode.values(), "issuer", Constants.SortMode.UNSORTED))
            assertEquals(Constants.SortMode.MOST_USED,
                PreferenceTokens.parse(Constants.SortMode.values(), "most_used", Constants.SortMode.UNSORTED))
        } finally { Locale.setDefault(prior) }
    }

    @Test fun anAbsentValueIsTheCallersFallbackAndAnUnknownOneIsDroppedFromAList() {
        assertEquals(Constants.CardLayouts.DEFAULT,
            PreferenceTokens.parse(Constants.CardLayouts.values(), null, Constants.CardLayouts.DEFAULT))
        assertEquals(null, PreferenceTokens.parseOrNull(Constants.SearchIncludes.values(), "future"))
        assertEquals(Constants.SearchIncludes.LABEL,
            PreferenceTokens.parseOrNull(Constants.SearchIncludes.values(), " Label "))
    }
}
