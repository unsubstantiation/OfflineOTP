package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.unlock.SharedSetupStrings

/**
 * The Android face of the first-run wizard's step counter.
 *
 * `compose_setup_step_counter` is a two-argument formatter — `%1$d` for the current step, `%2$d` for the total —
 * so a translation can choose its own separator and order. Parity is checked by
 * `scripts/tests/test_page_frame_strings.py`.
 */
object AndroidSharedSetupStrings {
    fun of(context: Context): SharedSetupStrings {
        val res = context.resources
        return SharedSetupStrings(
            stepCounter = { step, count -> res.getString(R.string.compose_setup_step_counter, step, count) }
        )
    }
}
