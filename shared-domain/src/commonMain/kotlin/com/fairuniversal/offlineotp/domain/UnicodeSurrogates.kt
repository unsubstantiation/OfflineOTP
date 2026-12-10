package com.fairuniversal.offlineotp.domain

/**
 * Unicode well-formedness for user-entered text that ends up in a secret.
 *
 * Kotlin/Java strings can hold UTF-16 code units that are not valid Unicode scalar values — an
 * unpaired high or low surrogate. Encoding such a string to UTF-8 for the KDF replaces each
 * unpaired unit with U+FFFD, so two passwords that differ only in their unpaired units derive the
 * same key. Rejecting the lone units at the moment a credential is created or changed closes that
 * collision window. Well-formed input (every high surrogate followed by a low one, or neither)
 * is what a vault created on another build expects anyway.
 *
 * Called from the credential forms on every build; do not trim, normalize or reorder — a password
 * is bytes and units, not text to clean up.
 */
object UnicodeSurrogates {
    private val HIGH_SURROGATE = '\uD800'..'\uDBFF'
    private val LOW_SURROGATE = '\uDC00'..'\uDFFF'

    /** True when [value] carries at least one unpaired UTF-16 surrogate. */
    fun hasUnpairedSurrogates(value: CharSequence): Boolean {
        var index = 0
        while (index < value.length) {
            val unit = value[index]
            if (unit in HIGH_SURROGATE) {
                if (index + 1 >= value.length || value[index + 1] !in LOW_SURROGATE) return true
                index += 2
            } else {
                if (unit in LOW_SURROGATE) return true
                index += 1
            }
        }
        return false
    }
}
