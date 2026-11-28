package com.fairuniversal.offlineotp.Utilities

/** Shared validation for credential-setting forms; contains no UI or stored secrets. */
object CredentialPolicy {
    @JvmStatic
    fun canSaveCredentials(method: Constants.AuthMethod, minLength: Int,
                           password: CharSequence?, confirmation: CharSequence?): Boolean {
        if (method == Constants.AuthMethod.NONE || method == Constants.AuthMethod.DEVICE) return true
        val typed = password?.toString().orEmpty()
        return typed.isNotEmpty() && typed.length >= minLength && typed.length <= InputPolicy.MAX_TEXT_CHARS &&
            typed == confirmation?.toString().orEmpty()
    }
}
