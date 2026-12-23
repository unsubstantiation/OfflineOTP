package com.fairuniversal.offlineotp.ui.vault

/**
 * The words the shared appearance dialog draws.
 *
 * The four options are the cross-build vocabulary, so the dialog renders the same choice on the
 * desktop, on the iPhone and (with translated words) on the phone's settings page. A host passes
 * its own words for every member; the defaults are the English the other shared dialogs ship.
 */
data class AppearanceStrings(
    val title: String = "Theme",
    val followSystem: String = "Follow system",
    val light: String = "Light theme",
    val dark: String = "Dark theme",
    val black: String = "Black theme",
    val blackInSystemDark: String = "Use the black theme in dark mode",
    val selected: (String) -> String = { "Selected: $it" },
    val save: String = "OK",
    val cancel: String = "Cancel"
)
