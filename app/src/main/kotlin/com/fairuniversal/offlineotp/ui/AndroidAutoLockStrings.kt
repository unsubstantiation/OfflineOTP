package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.AutoLockStrings

/**
 * The Android face of the shared auto-lock timeout dialog.
 *
 * Six messages from `compose_auto_lock_*`, the cancel button reusing `compose_cancel`. The "Selected:" marker is
 * a formatter with one `%1$s` placeholder for the option label, so a translation can move the marker.
 *
 * Android does not override the background-relock wording: the shared default says "backgrounded or minimized",
 * which is what this platform does.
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
            relockOnBackground = res.getString(R.string.compose_auto_lock_relock),
            saveFailed = res.getString(R.string.compose_auto_lock_save_failed),
            save = res.getString(R.string.compose_auto_lock_save),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
