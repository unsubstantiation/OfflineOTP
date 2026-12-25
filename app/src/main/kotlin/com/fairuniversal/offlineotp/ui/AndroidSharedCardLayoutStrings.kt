package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedCardLayoutStrings

/**
 * The Android face of the shared card-layout dialog.
 *
 * The dialog's value says the desktop and the Kotlin/Native host render its English defaults — Android
 * was not supposed to be one of them, but it was: `CardDisplayComposeView` builds `CardLayoutDialog`,
 * which passed no `strings`, so the one dialog a translated build opens from its tools row and from its
 * settings page drew every heading, option word, toggle and button in English while the page that
 * listed the same settings beside it was translated.
 *
 * The words that already have a translated settings name reuse it (`Card layout`, `Label display`,
 * `Token grouping`, `Thumbnail size`, `Hide global timeout bar`, `Save`, `Cancel`); the rest are
 * `compose_card_layout_*` names, English in the base catalogue like every other `compose_*` name and
 * translatable from here on. Parity is checked by `scripts/tests/test_android_shared_card_layout_strings.py`
 * and `scripts/tests/test_shared_strings_android_face.py`: every member of the value is resolved here,
 * and every name here exists.
 */
object AndroidSharedCardLayoutStrings {

    fun of(context: Context): SharedCardLayoutStrings = with(context) {
        SharedCardLayoutStrings(
            title = getString(R.string.settings_title_card_layout),
            note = getString(R.string.compose_card_layout_note),
            labelDisplay = getString(R.string.settings_title_label_display),
            labelSize = getString(R.string.compose_card_layout_label_size),
            tokenGrouping = getString(R.string.settings_title_split_group_size),
            singleTap = getString(R.string.compose_card_layout_single_tap),
            doubleTap = getString(R.string.compose_card_layout_double_tap),
            autoHide = getString(R.string.compose_card_layout_auto_hide),
            thumbnailSize = getString(R.string.settings_title_thumbnail_size_ask),
            defaultOption = getString(R.string.compose_card_layout_default),
            compact = getString(R.string.compose_card_layout_compact),
            full = getString(R.string.compose_card_layout_full),
            truncate = getString(R.string.compose_card_layout_truncate),
            scroll = getString(R.string.compose_card_layout_scroll),
            multiline = getString(R.string.compose_card_layout_multiline),
            nothing = resources.getStringArray(R.array.settings_entries_tap)[0],
            revealOrHide = resources.getStringArray(R.array.settings_entries_tap)[1],
            copyToken = resources.getStringArray(R.array.settings_entries_tap)[2],
            copyBackground = resources.getStringArray(R.array.settings_entries_tap)[3],
            sendKeystrokes = resources.getStringArray(R.array.settings_entries_tap)[4],
            dontSplit = getString(R.string.compose_card_layout_dont_split),
            afterTwo = getString(R.string.compose_card_layout_after_two),
            afterThree = getString(R.string.compose_card_layout_after_three),
            stayVisible = getString(R.string.compose_card_layout_stay_visible),
            sp = { value -> getString(R.string.compose_card_layout_sp, value) },
            dp = { value -> getString(R.string.compose_card_layout_dp, value) },
            seconds = { value -> getString(R.string.compose_card_layout_seconds, value) },
            hideIssuer = getString(R.string.compose_card_layout_hide_issuer),
            showPrevious = getString(R.string.compose_card_layout_show_previous),
            individualCountdowns = getString(R.string.compose_card_layout_individual_countdowns),
            showThumbnails = getString(R.string.compose_card_layout_show_thumbnails),
            highlightExpiring = getString(R.string.compose_card_layout_highlight_expiring),
            hideGlobalBar = getString(R.string.settings_title_hide_global_timeout),
            focusSearch = getString(R.string.compose_card_layout_focus_search),
            selected = { label -> getString(R.string.compose_card_layout_selected, label) },
            saveFailed = getString(R.string.compose_card_layout_save_failed),
            saving = getString(R.string.compose_card_layout_saving),
            save = getString(R.string.button_save),
            cancel = getString(R.string.button_cancel)
        )
    }
}
