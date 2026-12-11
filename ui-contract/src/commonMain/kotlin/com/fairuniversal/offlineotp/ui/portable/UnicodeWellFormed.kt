package com.fairuniversal.offlineotp.ui.portable

/**
 * Well-formedness of user-entered text, for the every-build Compose forms.
 *
 * `ui-foundation` may not import the `:shared-domain` package, so this wraps
 * `UnicodeSurrogates` rather than restating it: one algorithm, one admission rule on every
 * build. A lone UTF-16 surrogate encodes to U+FFFD at the KDF; that is the collision this closes.
 * Password text is never trimmed, normalised or reordered — only well-formed pairs pass.
 */
object UnicodeWellFormed {
    fun hasUnpairedSurrogates(value: CharSequence): Boolean =
        com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(value)

    /** Swift-facing entry: a Kotlin `CharSequence` parameter does not surface as a Swift `String`, so the iPhone bridge calls this. */
    fun hasUnpairedSurrogates(value: String): Boolean =
        com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(value)
}
