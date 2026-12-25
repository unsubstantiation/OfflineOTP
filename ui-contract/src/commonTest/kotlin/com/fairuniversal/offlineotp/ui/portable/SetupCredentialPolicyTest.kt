package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class SetupCredentialPolicyTest {
    @Test fun gateHasOneErrorPriorityAndPreservesConfirmationGuidance() {
        assertEquals(SetupCredentialProblem.EMPTY, SetupCredentialPolicy.problem("", ""))
        assertEquals(SetupCredentialProblem.BROKEN_CHARACTER, SetupCredentialPolicy.problem("\uD800", ""))
        assertEquals(SetupCredentialProblem.TOO_SHORT, SetupCredentialPolicy.problem("short", ""))
        assertEquals(SetupCredentialProblem.TOO_LONG, SetupCredentialPolicy.problem("x".repeat(1025), ""))
        assertEquals(SetupCredentialProblem.CONFIRMATION_EMPTY, SetupCredentialPolicy.problem("password", ""))
        assertEquals(SetupCredentialProblem.MISMATCH, SetupCredentialPolicy.problem("password", "different"))
        assertNull(SetupCredentialPolicy.problem("password", "password"))
    }
    @Test fun matchingPairsAreAcceptedUpToTheLengthLimit() {
        for (value in listOf("password", "x".repeat(1024), "pass\uD83D\uDE00word"))
            assertNull(SetupCredentialPolicy.problem(value, value))
        for (value in listOf("", "short", "x".repeat(1025), "password\uD800"))
            assertNotNull(SetupCredentialPolicy.problem(value, value))
    }
    @Test fun nativeCreateAndFirstRunRestoreTranslateTheSameCredentialProblems() {
        val words = VaultControllerStrings()
        for ((password, confirmation) in listOf("" to "", "short" to "short", "password" to "", "password" to "different",
                "password" to "password", "password" to "broken\uD800", "x".repeat(1025) to "x".repeat(1025))) {
            assertEquals(SetupCredentialPolicy.validationError(password, confirmation, words),
                PortableNewVaultRestoreInput.validationError("backup", password, confirmation, "auto", words))
        }
    }

}
