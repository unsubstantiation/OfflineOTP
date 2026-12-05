package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedProgressStrings

/**
 * The Android face of the shared in-flight verbs.
 *
 * Three messages from `compose_progress_*`. Two screens already ship a dialog-specific "Saving…"
 * (`compose_email_saving`, `compose_thumbnail_picker_saving`); they keep their own names because a screen may
 * eventually want a more specific verb, but a translator types the same word three times either way.
 *
 * Parity is checked by `scripts/tests/test_shared_progress_strings.py`.
 */
object AndroidSharedProgressStrings {
    fun of(context: Context): SharedProgressStrings {
        val res = context.resources
        return SharedProgressStrings(
            working = res.getString(R.string.compose_progress_working),
            saving = res.getString(R.string.compose_progress_saving),
            exporting = res.getString(R.string.compose_progress_exporting)
        )
    }
}
