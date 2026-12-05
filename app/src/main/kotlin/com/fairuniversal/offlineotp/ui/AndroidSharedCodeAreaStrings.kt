package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedCodeAreaStrings

/**
 * The Android face of the words the shared code area adds around the digits.
 *
 * Three formatters and one label. The PIN label reuses the existing translated `compose_pin_required`; the
 * accessibility prefixes and the seconds suffix are new `compose_code_*` names, because until now they were
 * concatenated in Kotlin — `"${remainingSeconds}s"` and `"Code " + digits` — which fixed both the word order and
 * the absence of a space between the number and its unit.
 *
 * Parity is checked by `scripts/tests/test_code_area_strings.py`, which compares the plain member against the
 * default and checks the three formatters' placeholders separately.
 */
object AndroidSharedCodeAreaStrings {
    fun of(context: Context): SharedCodeAreaStrings {
        val res = context.resources
        return SharedCodeAreaStrings(
            codeDescription = { spaced -> res.getString(R.string.compose_code_description, spaced) },
            previousTokenDescription = { spaced ->
                res.getString(R.string.compose_code_previous_description, spaced)
            },
            secondsRemaining = { seconds -> res.getString(R.string.compose_code_seconds, seconds) },
            pinRequired = res.getString(R.string.compose_pin_required)
        )
    }
}
