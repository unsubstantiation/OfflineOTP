package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockStrings

/**
 * The Android face of the shared FIDO2 PRF unlock form.
 *
 * The PIN label is **reused**, not created: `hardware_fido_pin_hint` already says exactly "FIDO PIN (optional)"
 * and is translated. The rest are new `compose_hardware_unlock_*` names.
 *
 * The phone's own transport paragraph, button wording and title still come from the host: `HardwareUnlockActivity`
 * passes `hardware_unlock_notice` + `hardware_connect` as one notice and `hardware_unlock_button` as the confirm
 * label, which is why those parameters survive as overrides.
 *
 * Parity is checked by `scripts/tests/test_hardware_unlock_strings.py`.
 */
object AndroidHardwareUnlockStrings {
    fun of(context: Context): HardwareUnlockStrings {
        val res = context.resources
        return HardwareUnlockStrings(
            title = res.getString(R.string.compose_hardware_unlock_title),
            transportNotice = res.getString(R.string.compose_hardware_unlock_transport),
            pinLabel = res.getString(R.string.hardware_fido_pin_hint),
            confirm = res.getString(R.string.compose_hardware_unlock_confirm),
            dismiss = res.getString(R.string.compose_hardware_unlock_back),
            cancelBusy = res.getString(R.string.compose_hardware_unlock_cancel),
            busyNotice = res.getString(R.string.compose_hardware_unlock_busy)
        )
    }
}
