package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.AutoLockStrings

/**
 * The Android face of the shared auto-lock timeout dialog.
 *
 * Seven messages from `compose_auto_lock_*`, the cancel button reusing `compose_cancel`. The "Selected:" marker
 * is a formatter with one `%1$s` placeholder for the option label, so a translation can move the marker.
 *
 * The timeout rows are the app's first **plural** resources. `durationLabel` picks the grouping (zero is
 * disabled, whole minutes are said in minutes) and then asks the platform for the agreeing form, so a language
 * with more than two plural forms — or none of the English ones — is spelled the way that language spells it.
 * The shared default can only do English, which is why the English words are no longer built in `:ui-contract`.
 *
 * The background-relock wording is the shared default's sentence on every host (chunk C16);
 * this face still resolves it from the resource, where a locale may carry its own.
 *
 * Parity is checked by `scripts/tests/test_auto_lock_strings.py`.
 */
object AndroidAutoLockStrings {
    fun of(context: Context): AutoLockStrings {
        val res = context.resources
        return AutoLockStrings(
            title = res.getString(R.string.compose_auto_lock_title),
            note = res.getString(R.string.compose_auto_lock_note),
            selectedOption = { label -> res.getString(R.string.compose_auto_lock_selected, label) },
            durationLabel = { seconds -> when {
                seconds <= 0 -> res.getString(R.string.compose_auto_lock_disabled)
                seconds % 60 == 0 -> res.getQuantityString(
                    R.plurals.compose_auto_lock_minutes, seconds / 60, seconds / 60)
                else -> res.getQuantityString(R.plurals.compose_auto_lock_seconds, seconds, seconds)
            } },
            relockOnBackground = res.getString(R.string.compose_auto_lock_relock),
            saveFailed = res.getString(R.string.compose_auto_lock_save_failed),
            save = res.getString(R.string.compose_auto_lock_save),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
