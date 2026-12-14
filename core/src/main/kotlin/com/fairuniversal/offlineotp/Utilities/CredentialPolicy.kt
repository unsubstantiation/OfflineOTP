package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.PasswordPairPolicy

/** Shared validation for credential-setting forms; contains no UI or stored secrets. */
object CredentialPolicy {
    @JvmStatic
    fun canSaveCredentials(method: Constants.AuthMethod, minLength: Int,
                           password: CharSequence?, confirmation: CharSequence?): Boolean {
        if (method == Constants.AuthMethod.NONE || method == Constants.AuthMethod.DEVICE) return true
        val typed = password?.toString().orEmpty()
        val confirmed = confirmation?.toString().orEmpty()
        return PasswordPairPolicy.valid(typed, confirmed, minLength, InputPolicy.MAX_TEXT_CHARS, allowEmpty = false)
    }
}
