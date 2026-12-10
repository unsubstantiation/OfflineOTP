package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.UnicodeSurrogates

/** Shared validation for credential-setting forms; contains no UI or stored secrets. */
object CredentialPolicy {
    @JvmStatic
    fun canSaveCredentials(method: Constants.AuthMethod, minLength: Int,
                           password: CharSequence?, confirmation: CharSequence?): Boolean {
        if (method == Constants.AuthMethod.NONE || method == Constants.AuthMethod.DEVICE) return true
        val typed = password?.toString().orEmpty()
        val confirmed = confirmation?.toString().orEmpty()
        // A lone surrogate encodes to U+FFFD at the KDF, collapsing distinct passwords into one.
        if (UnicodeSurrogates.hasUnpairedSurrogates(typed) || UnicodeSurrogates.hasUnpairedSurrogates(confirmed)) return false
        return typed.isNotEmpty() && typed.length >= minLength && typed.length <= InputPolicy.MAX_TEXT_CHARS &&
            typed == confirmed
    }
}
