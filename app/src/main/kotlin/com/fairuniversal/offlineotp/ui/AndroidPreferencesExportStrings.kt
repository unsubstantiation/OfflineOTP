package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.PreferencesExportStrings

/**
 * The Android face of the shared settings-export disclosure.
 *
 * Five messages: four `compose_preferences_export_*` and the generic `compose_cancel` for the dismiss button.
 *
 * Before this value existed, the three strings the activity passed here were already translated while the long
 * [PreferencesExportStrings.message] paragraph was a default argument in the dialog — so the platform that had
 * translations was the one showing English. The paragraph now has a resource too.
 *
 * Parity is checked by `scripts/tests/test_preferences_export_strings.py`.
 */
object AndroidPreferencesExportStrings {
    fun of(context: Context): PreferencesExportStrings {
        val res = context.resources
        return PreferencesExportStrings(
            title = res.getString(R.string.compose_preferences_export_title),
            message = res.getString(R.string.compose_preferences_export_message),
            // Reuses a name that is already translated in every locale rather than minting a new one.
            backupPasswordLabel = res.getString(R.string.preferences_export_with_secrets),
            confirmLabel = res.getString(R.string.compose_preferences_export_destination),
            dismissLabel = res.getString(R.string.compose_cancel)
        )
    }
}
