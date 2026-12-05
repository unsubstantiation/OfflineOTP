package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewVaultRestoreSubmissionTest {
    private fun context(generation: Long = 10, hasVault: Boolean = false, unlocked: Boolean = false,
                        file: Boolean = true, permitted: Boolean = true) =
        PortableNewVaultRestoreContext(generation, hasVault, unlocked, file, permitted)
    private fun begin(controller: PortableNewVaultRestoreController) = checkNotNull(controller.begin(context(),
        "backup-secret", "new-secret", "new-secret", "vault-copy", "encrypted"))

    @Test fun admissionAndValidationRefuseBeforeExecution() {
        for (state in listOf(context(hasVault = true), context(unlocked = true), context(file = false),
            context(permitted = false), context(generation = Long.MAX_VALUE))) {
            val controller = PortableNewVaultRestoreController()
            assertEquals(null, controller.begin(state, "backup-secret", "new-secret", "new-secret", "vault-copy", "encrypted"))
            assertFalse(controller.busy)
            assertTrue(controller.error != null)
        }
        for ((password, confirmation) in listOf("short" to "short", "x".repeat(1025) to "x".repeat(1025), "new-secret" to "mismatch")) {
            assertTrue(PortableNewVaultRestoreInput.validationError("backup", password, confirmation, "vault-copy", "encrypted") != null)
        }
        for ((format, variant) in listOf("guess" to "encrypted", "andotp" to "guess")) {
            assertTrue(PortableNewVaultRestoreInput.validationError("backup", "new-secret", "new-secret", format, variant) != null)
        }
        assertTrue(PortableNewVaultRestoreInput.validationError("", "new-secret", "new-secret", "vault-copy", "encrypted") != null)
        assertTrue(PortableNewVaultRestoreInput.validationError("x".repeat(1025), "new-secret", "new-secret", "vault-copy", "encrypted") != null)
        // The retired OfflineOTP-backup selection is not a source any more, so it cannot validate.
        assertTrue(PortableNewVaultRestoreInput.validationError("backup", "new-secret", "new-secret", "offlineotp", "encrypted") != null)
        assertEquals(null, PortableNewVaultRestoreInput.validationError("", "123456", "123456", "andotp", "plain"))
        assertEquals(null, PortableNewVaultRestoreInput.validationError("backup", "x".repeat(1024), "x".repeat(1024), "andotp", "pre063"))
    }

    @Test fun credentialsAreRedactedAndConsumedOnceAndDuplicateSubmitsAreBlocked() {
        val controller = PortableNewVaultRestoreController()
        val request = begin(controller)
        assertTrue(controller.busy)
        assertFalse(request.toString().contains("secret"))
        val credentials = checkNotNull(request.takeCredentials())
        assertEquals("backup-secret", credentials.backupPassword)
        assertEquals("new-secret", credentials.vaultPassword)
        assertFalse(credentials.toString().contains("secret"))
        assertEquals(null, request.takeCredentials())
        assertEquals(null, controller.begin(context(), "backup", "new-secret", "new-secret", "vault-copy", "encrypted"))
    }

    @Test fun successRequiresHandoffAndFreshCreatedUnlockedAuthority() {
        val controller = PortableNewVaultRestoreController()
        val request = begin(controller)
        request.takeCredentials()
        val completion = controller.complete(request, PortableNewVaultRestoreResult(true, false, null), context(12, true, true))
        assertTrue(completion.accepted)
        assertTrue(completion.closeSurface)
        assertEquals("Vault restored.", completion.message)
        assertFalse(controller.active)
        assertFalse(controller.complete(request, PortableNewVaultRestoreResult(true, false, null), context(12, true, true)).accepted)
        val noHandoff = PortableNewVaultRestoreController()
        assertFalse(noHandoff.complete(begin(noHandoff), PortableNewVaultRestoreResult(true, false, null), context(12, true, true)).accepted)
    }

    @Test fun uncertainCreationIsTerminalAndNeverOffersAnotherCreateAttempt() {
        for (state in listOf(context(11, true), context(12, true, true))) {
            val controller = PortableNewVaultRestoreController()
            val request = begin(controller)
            request.takeCredentials()
            val completion = controller.complete(request, PortableNewVaultRestoreResult(false, true, "raw-error-not-used"), state)
            assertTrue(completion.accepted)
            assertTrue(completion.closeSurface)
            assertEquals(PortableNewVaultRestoreInput.recoveryMessage(), completion.message)
            assertFalse(controller.active)
            assertEquals(null, controller.begin(context(), "backup", "new-secret", "new-secret", "vault-copy", "encrypted"))
        }
    }

    @Test fun ordinaryFailureAllowsExplicitRetryAndOldCompletionCannotAffectNewRequest() {
        val controller = PortableNewVaultRestoreController()
        val request = begin(controller)
        request.takeCredentials()
        val failed = controller.complete(request, PortableNewVaultRestoreResult(false, false, "Wrong backup password."), context(11))
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("Wrong backup password.", controller.error)
        assertEquals(null, request.takeCredentials())
        val retry = checkNotNull(controller.begin(context(11), "backup", "new-secret", "new-secret", "vault-copy", "encrypted"))
        assertFalse(controller.complete(request, PortableNewVaultRestoreResult(true, false, null), context(12, true, true)).accepted)
        assertTrue(controller.busy)
        retry.takeCredentials()
        assertTrue(controller.complete(retry, PortableNewVaultRestoreResult(true, false, null), context(13, true, true)).closeSurface)
    }

    @Test fun cancellationAndUnexpectedAuthorityRevokeResultDeliveryAndReleasePasswords() {
        val controller = PortableNewVaultRestoreController()
        val request = begin(controller)
        controller.close()
        assertEquals(null, request.takeCredentials())
        assertFalse(controller.complete(request, PortableNewVaultRestoreResult(false, false, null), context(11)).accepted)
        for (state in listOf(context(13), context(11, permitted = false), context(11, unlocked = true))) {
            val active = PortableNewVaultRestoreController()
            val pending = begin(active)
            pending.takeCredentials()
            assertFalse(active.complete(pending, PortableNewVaultRestoreResult(false, false, null), state).accepted)
            assertFalse(active.active)
        }
    }

    @Test fun unavailablePostExecutionStateIsTerminalRatherThanAnUnsafeRetry() {
        val controller = PortableNewVaultRestoreController()
        var calls = 0
        var retained: PortableNewVaultRestoreRequest? = null
        val port = object : PortableNewVaultRestorePort {
            override fun context(): PortableNewVaultRestoreContext {
                calls++
                if (calls > 1) throw IllegalStateException("provider-state-error")
                return this@NewVaultRestoreSubmissionTest.context()
            }
            override fun execute(request: PortableNewVaultRestoreRequest): PortableNewVaultRestoreResult {
                retained = request
                request.takeCredentials()
                return PortableNewVaultRestoreResult(false, false, null)
            }
        }
        val completion = controller.submit(port, "backup", "new-secret", "new-secret", "vault-copy", "encrypted")
        assertTrue(completion.closeSurface)
        assertEquals(PortableNewVaultRestoreInput.recoveryMessage(), completion.message)
        assertFalse(controller.active)
        assertFalse(controller.busy)
        assertEquals(null, retained?.takeCredentials())
    }

    @Test fun invalidSubmissionDoesNotCallExecutionAndCancellationDuringExecutionRejectsCompletion() {
        val controller = PortableNewVaultRestoreController()
        var executions = 0
        val port = object : PortableNewVaultRestorePort {
            override fun context() = this@NewVaultRestoreSubmissionTest.context()
            override fun execute(request: PortableNewVaultRestoreRequest): PortableNewVaultRestoreResult {
                executions++
                controller.close()
                assertEquals(null, request.takeCredentials())
                return PortableNewVaultRestoreResult(false, false, null)
            }
        }
        assertFalse(controller.submit(port, "backup", "short", "short", "vault-copy", "encrypted").accepted)
        assertEquals(0, executions)
        assertFalse(controller.submit(port, "backup", "new-secret", "new-secret", "vault-copy", "encrypted").accepted)
        assertEquals(1, executions)
        assertFalse(controller.active)
    }

    @Test fun commonOrchestrationUsesCapabilityStateAndDoesNotLeakExceptions() {
        val controller = PortableNewVaultRestoreController()
        var generation = 10L
        val port = object : PortableNewVaultRestorePort {
            override fun context() = this@NewVaultRestoreSubmissionTest.context(generation)
            override fun execute(request: PortableNewVaultRestoreRequest): PortableNewVaultRestoreResult {
                assertTrue(controller.busy)
                assertTrue(request.takeCredentials() != null)
                generation++
                throw IllegalStateException("sensitive-provider-description")
            }
        }
        val failed = controller.submit(port, "backup-secret", "new-secret", "new-secret", "vault-copy", "encrypted")
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("The backup could not be restored.", failed.message)
        assertFalse(failed.message.contains("sensitive"))
        assertFalse(controller.busy)
    }
}
