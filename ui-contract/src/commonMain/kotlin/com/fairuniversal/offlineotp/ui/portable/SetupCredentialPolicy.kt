package com.fairuniversal.offlineotp.ui.portable

enum class SetupCredentialProblem { EMPTY, BROKEN_CHARACTER, TOO_SHORT, TOO_LONG, CONFIRMATION_EMPTY, MISMATCH }

/** One setup gate and error priority. Hosts translate identities, never repeat validation branches. */
object SetupCredentialPolicy {
    fun problem(password: String, confirmation: String): SetupCredentialProblem? = when {
        password.isEmpty() -> SetupCredentialProblem.EMPTY
        UnicodeWellFormed.hasUnpairedSurrogates(password) || UnicodeWellFormed.hasUnpairedSurrogates(confirmation) -> SetupCredentialProblem.BROKEN_CHARACTER
        password.length < PortableInputBounds.MIN_PASSWORD_CHARS -> SetupCredentialProblem.TOO_SHORT
        password.length > PortableInputBounds.MAX_TEXT_CHARS -> SetupCredentialProblem.TOO_LONG
        confirmation.isEmpty() -> SetupCredentialProblem.CONFIRMATION_EMPTY
        password != confirmation -> SetupCredentialProblem.MISMATCH
        else -> null
    }

    fun validationError(password: String, confirmation: String,
                        strings: VaultControllerStrings = VaultControllerStrings()): String? = when (problem(password, confirmation)) {
        null -> null
        SetupCredentialProblem.BROKEN_CHARACTER -> strings.passwordBrokenCharacter
        SetupCredentialProblem.EMPTY, SetupCredentialProblem.TOO_SHORT, SetupCredentialProblem.TOO_LONG ->
            strings.newVaultPasswordRange(PortableInputBounds.MIN_PASSWORD_CHARS.toLong(), PortableInputBounds.MAX_TEXT_CHARS.toLong())
        SetupCredentialProblem.CONFIRMATION_EMPTY, SetupCredentialProblem.MISMATCH -> strings.newVaultPasswordsDiffer
    }

}
