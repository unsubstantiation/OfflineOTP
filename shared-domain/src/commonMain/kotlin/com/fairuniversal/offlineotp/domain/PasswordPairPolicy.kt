package com.fairuniversal.offlineotp.domain

/** One non-normalizing admission rule for matching password pairs, without retaining values. */
object PasswordPairPolicy {
    fun valid(password: String, confirmation: String, minimum: Int, maximum: Int, allowEmpty: Boolean): Boolean =
        minimum >= 0 && maximum >= minimum &&
            (allowEmpty || password.isNotEmpty()) &&
            password.length in minimum..maximum && password == confirmation &&
            !UnicodeSurrogates.hasUnpairedSurrogates(password) &&
            !UnicodeSurrogates.hasUnpairedSurrogates(confirmation)
}
