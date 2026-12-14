package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.PasswordPairPolicy
import com.fairuniversal.offlineotp.domain.UnicodeSurrogates

/** Separate backup exports accept any nonempty bounded password, unlike a vault rekey.
 * Confirmation, malformed Unicode and direct callback admission must agree on every host.
 */
object EncryptedExportInput {
    fun valid(password: String, confirmation: String): Boolean = PasswordPairPolicy.valid(
        password, confirmation, minimum = 1, maximum = PortableInputBounds.MAX_TEXT_CHARS, allowEmpty = false)

    fun validationError(password: String, confirmation: String,
                        words: VaultControllerStrings = VaultControllerStrings()): String? = when {
        password.isEmpty() -> words.backupPasswordMissing
        password.length > PortableInputBounds.MAX_TEXT_CHARS -> words.passwordTooLong(PortableInputBounds.MAX_TEXT_CHARS.toLong())
        UnicodeSurrogates.hasUnpairedSurrogates(password) || UnicodeSurrogates.hasUnpairedSurrogates(confirmation) -> words.passwordBrokenCharacter
        password != confirmation -> words.backupPasswordMismatch
        else -> null
    }
}
