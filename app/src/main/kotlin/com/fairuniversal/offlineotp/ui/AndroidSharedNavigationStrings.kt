package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings

/**
 * The Android face of the shared page frame's back action.
 *
 * One message from `compose_navigation_back`. Parity is checked by `scripts/tests/test_page_frame_strings.py`.
 */
object AndroidSharedNavigationStrings {
    fun of(context: Context): SharedNavigationStrings {
        return SharedNavigationStrings(back = context.resources.getString(R.string.compose_navigation_back))
    }
}
