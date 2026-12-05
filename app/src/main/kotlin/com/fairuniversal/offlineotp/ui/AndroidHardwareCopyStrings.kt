package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.HardwareCopyStrings

/**
 * The Android face of the shared hardware-key copy dialog.
 *
 * The four messages that used to be hardcoded in the dialog get new `compose_hardware_copy_*` names. The
 * transport notice is **not** new: Android already has a translated `hardware_copy_warning` that names this
 * platform's transports (USB or NFC) and says the app copy stays, which the shared English default — written for
 * a PC/SC key — does not. Reusing it keeps the existing translations instead of shipping a second, subtly wrong
 * paragraph next to the right one.
 *
 * Parity is checked by `scripts/tests/test_hardware_copy_strings.py`, which exempts the transport notice from the
 * "agrees with the default" check for that reason and asserts the reuse instead.
 */
object AndroidHardwareCopyStrings {
    fun of(context: Context): HardwareCopyStrings {
        val res = context.resources
        return HardwareCopyStrings(
            title = res.getString(R.string.compose_hardware_copy_title),
            chooseNote = res.getString(R.string.compose_hardware_copy_choose_note),
            empty = res.getString(R.string.compose_hardware_copy_empty),
            passwordLabel = res.getString(R.string.compose_hardware_copy_password_label),
            transportNotice = res.getString(R.string.hardware_copy_warning),
            confirm = res.getString(R.string.compose_hardware_copy_confirm),
            dismiss = res.getString(R.string.compose_close)
        )
    }
}
