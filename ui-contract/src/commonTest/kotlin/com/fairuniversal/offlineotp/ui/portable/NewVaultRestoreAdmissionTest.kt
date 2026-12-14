package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class NewVaultRestoreAdmissionTest {
    private val words = VaultControllerStrings()
    private fun context(permitted: Boolean = true, vault: Boolean = false, file: Boolean = true,
                        unlocked: Boolean = false, generation: Long = 0) =
        PortableNewVaultRestoreContext(generation, vault, unlocked, file, permitted)
    private fun error(context: PortableNewVaultRestoreContext, password: String = "new-password", confirmation: String = password,
                      backup: String = "backup", format: String = "auto") =
        PortableNewVaultRestoreInput.admissionError(context, backup, password, confirmation, format, words)

    @Test fun capabilityAdmissionPrecedesCredentialErrors() {
        assertEquals(words.vaultAlreadyExists, error(context(vault = true), backup = ""))
        assertEquals(words.vaultAlreadyExists, error(context(unlocked = true)))
        assertEquals(words.newVaultReselect, error(context(permitted = false)))
        assertEquals(words.newVaultReselect, error(context(file = false)))
        assertEquals(words.newVaultReselect, error(context(generation = Long.MAX_VALUE)))
    }
    @Test fun asyncAndSynchronousHostsUseTheSameCredentialValidation() {
        assertEquals(words.backupPasswordInvalid, error(context(), backup = ""))
        assertEquals(words.backupFormatUnsupported, error(context(), format = "unknown"))
        assertEquals(words.newVaultPasswordsDiffer, error(context(), confirmation = "different"))
        assertNotNull(error(context(), password = "short"))
        assertEquals(words.passwordBrokenCharacter, error(context(), password = "password\uD800"))
        assertNull(error(context()))
        val controller = PortableNewVaultRestoreController()
        assertNull(controller.begin(context(), "backup", "short", "short", "auto"))
        assertEquals(error(context(), password = "short"), controller.error)
        assertNotNull(controller.begin(context(), "backup", "new-password", "new-password", "auto"))
    }
    @Test fun submissionRejectsCapabilityCallbackReentryBeforeAnyRequestExists() {
        val controller = PortableNewVaultRestoreController()
        var executions = 0
        var callbacks = 0
        val port = object : PortableNewVaultRestorePort {
            override fun context(): PortableNewVaultRestoreContext {
                callbacks++
                if (callbacks == 1) {
                    controller.submit(this, "backup", "new-password", "new-password", "auto")
                    assertEquals(1, callbacks)
                }
                return PortableNewVaultRestoreContext(0, false, false, true, true)
            }
            override fun execute(request: PortableNewVaultRestoreRequest): PortableNewVaultRestoreResult {
                executions++
                assertNotNull(request.takeCredentials())
                return PortableNewVaultRestoreResult(false, false, null)
            }
        }
        controller.submit(port, "backup", "new-password", "new-password", "auto")
        assertEquals(1, executions)
        assertFalse(controller.busy)
    }
    @Test fun authorityRevokedBetweenBeginAndEffectNeverReachesNativeRestore() {
        val controller = PortableNewVaultRestoreController()
        var callbacks = 0
        val port = object : PortableNewVaultRestorePort {
            override fun context(): PortableNewVaultRestoreContext {
                callbacks++
                return PortableNewVaultRestoreContext(if (callbacks == 1) 0 else 1, false, false, true, true)
            }
            override fun execute(request: PortableNewVaultRestoreRequest): PortableNewVaultRestoreResult =
                throw AssertionError("Revoked restore reached native execution")
        }
        controller.submit(port, "backup", "new-password", "new-password", "auto")
        assertFalse(controller.busy)
        assertEquals(words.newVaultReselect, controller.error)
    }

}
