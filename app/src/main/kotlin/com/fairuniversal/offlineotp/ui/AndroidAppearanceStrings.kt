package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.AppearanceStrings

/**
 * The appearance switch's words, for both places that open it. The follow-the-OS option and the
 * selected line have no resource, so they stay at the shared default on every build.
 */
object AndroidAppearanceStrings {
    fun of(context: Context): AppearanceStrings {
        val res = context.resources
        return AppearanceStrings(
            title = res.getString(R.string.settings_title_theme),
            light = res.getStringArray(R.array.settings_entries_theme)[0],
            dark = res.getStringArray(R.array.settings_entries_theme)[1],
            black = res.getStringArray(R.array.settings_entries_theme)[2],
            blackInSystemDark = res.getString(R.string.settings_desc_theme_black_auto),
            save = res.getString(R.string.button_ok),
            cancel = res.getString(R.string.button_cancel)
        )
    }
}
