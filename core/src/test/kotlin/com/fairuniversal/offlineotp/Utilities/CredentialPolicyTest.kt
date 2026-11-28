package com.fairuniversal.offlineotp.Utilities

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialPolicyTest {
    @Test fun rejectsMissingTooShortAndMismatchedPasswords() {
        for ((password, confirmation) in listOf(null to null, "" to "", "abc" to "abc", "abcdef" to "abcdeg")) {
            assertFalse(CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
                Constants.AUTH_MIN_PASSWORD_LENGTH, password, confirmation))
        }
    }

    @Test fun acceptsConfirmedPasswordAtMinimum() {
        val password = "a".repeat(Constants.AUTH_MIN_PASSWORD_LENGTH)
        assertTrue(CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
            Constants.AUTH_MIN_PASSWORD_LENGTH, password, password))
    }

    @Test fun rejectsOversizedPassword() {
        val password = "x".repeat(InputPolicy.MAX_TEXT_CHARS + 1)
        assertFalse(CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
            Constants.AUTH_MIN_PASSWORD_LENGTH, password, password))
    }

    @Test fun acceptsMaximumLengthPassword() {
        val password = "x".repeat(InputPolicy.MAX_TEXT_CHARS)
        assertTrue(CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
            Constants.AUTH_MIN_PASSWORD_LENGTH, password, password))
    }

    @Test fun nonPasswordModesRequireNoText() {
        for (mode in listOf(Constants.AuthMethod.NONE, Constants.AuthMethod.DEVICE)) {
            assertTrue(CredentialPolicy.canSaveCredentials(mode, Constants.AUTH_MIN_PASSWORD_LENGTH, null, null))
        }
    }
}
