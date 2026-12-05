package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedEmailDetailsStrings

/**
 * The Android face of the shared FairEmail connection details dialog.
 *
 * Seven messages from `compose_email_details_*`, plus the generic `compose_close` for the dismiss verb. The
 * show/hide pair are separate resources: they are two sentences, not one label with a flipped prefix.
 *
 * Parity is checked by `scripts/tests/test_email_details_strings.py`.
 */
object AndroidEmailDetailsStrings {
    fun of(context: Context): SharedEmailDetailsStrings {
        val res = context.resources
        return SharedEmailDetailsStrings(
            title = res.getString(R.string.compose_email_details_title),
            unavailable = res.getString(R.string.compose_email_details_unavailable),
            editSettings = res.getString(R.string.compose_email_details_edit_settings),
            changePasswords = res.getString(R.string.compose_email_details_change_passwords),
            showSecrets = res.getString(R.string.compose_email_details_show_secrets),
            hideSecrets = res.getString(R.string.compose_email_details_hide_secrets),
            close = res.getString(R.string.compose_close),
            warning = res.getString(R.string.compose_email_edit_warning)
        )
    }
}
