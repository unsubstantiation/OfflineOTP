package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.PreferencesImportStrings

/**
 * The Android face of the shared portable-preferences import confirmation.
 *
 * `PreferencesImportFlowComposeView` opens it from the settings screen, so its chrome is translated:
 * `compose_preferences_import_*`, with the buttons reusing `compose_cancel`. The platform name is passed by
 * the host view as "Android" and the two formatters place it inside the sentence, so a translation can move
 * it. The apply detail is mapped for parity, but Android always passes its own
 * (`preferences_import_question_detail`) — the value's copy is only the fallback.
 *
 * Parity is checked by `scripts/tests/test_preferences_import_strings.py`.
 */
object AndroidPreferencesImportStrings {
    fun of(context: Context): PreferencesImportStrings {
        val res = context.resources
        return PreferencesImportStrings(
            title = res.getString(R.string.compose_preferences_import_title),
            onlyLine = { platform -> res.getString(R.string.compose_preferences_import_only, platform) },
            reading = res.getString(R.string.compose_preferences_import_reading),
            readyLine = { count, skipped ->
                res.getString(R.string.compose_preferences_import_ready, count, skipped)
            },
            applyDetail = res.getString(R.string.compose_preferences_import_apply_detail),
            failureLine = { platform ->
                res.getString(R.string.compose_preferences_import_failure, platform)
            },
            applyAction = res.getString(R.string.compose_preferences_import_apply_action),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
