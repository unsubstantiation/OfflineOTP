package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class HardwareAccountMutationFlowTest {
    private class Port : HardwareAccountMutationPort {
        var epoch = 1L
        var revision = 1L
        var allowed = true
        val events = mutableListOf<String>()
        var onDismiss: () -> Unit = {}
        var onRetire: () -> Unit = {}
        override fun generation() = epoch
        override fun accountRevision() = revision
        override fun authorized() = allowed
        override fun dismissConsent() { events += "dismiss"; onDismiss() }
        override fun retireAccounts() { events += "retire"; revision++; onRetire() }
    }
    private fun flow(port: Port, operation: HardwareOathOperation = HardwareOathOperation.DELETE) =
        HardwareAccountMutationFlow(operation, false, 30, port)

    @Test fun acceptedMutationRetiresBeforeTransportAndIsNeverReusable() {
        for (operation in listOf(HardwareOathOperation.DELETE, HardwareOathOperation.RENAME)) {
            val port = Port()
            val flow = flow(port, operation)
            assertEquals(HardwareMutationAdmission.ACCEPTED, flow.submit("issuer", "account") { port.events += "execute" })
            assertEquals(listOf("dismiss", "retire", "execute"), port.events)
            assertEquals(HardwareMutationAdmission.REVOKED, flow.submit("issuer", "account") { fail("reused") })
            assertEquals("uncertain", flow.completionMessage(false, "done", "uncertain"))
            assertEquals("done", flow.completionMessage(true, "done", "uncertain"))
        }
    }
    @Test fun invalidRenameConsumesConsentWithoutRetiringAccountsOrStartingTransport() {
        val port = Port()
        val flow = flow(port, HardwareOathOperation.RENAME)
        assertEquals(HardwareMutationAdmission.INVALID_NAME, flow.submit("bad:issuer", "account") { fail("invalid") })
        assertEquals(listOf("dismiss"), port.events)
        assertEquals(HardwareMutationAdmission.REVOKED, flow.submit("issuer", "account") { fail("reused") })
    }
    @Test fun staleSessionAccountAndDismissedOrUnauthorizedPromptsCannotExecute() {
        for (revoke in listOf<(Port, HardwareAccountMutationFlow) -> Unit>(
            { port, _ -> port.epoch++ }, { port, _ -> port.revision++ },
            { port, _ -> port.allowed = false }, { _, flow -> flow.close() })) {
            val port = Port()
            val flow = flow(port)
            revoke(port, flow)
            assertEquals(HardwareMutationAdmission.REVOKED, flow.submit { fail("revoked") })
            assertTrue(port.events.isEmpty())
        }
    }
    @Test fun nativeCallbacksCannotReenterOrLendAnOperationToANewSession() {
        val port = Port()
        val flow = flow(port)
        port.onDismiss = {
            flow.close() // Normal native window disposal must not cancel accepted handoff.
            assertEquals(HardwareMutationAdmission.REVOKED, flow.submit { fail("reentered") })
        }
        assertEquals(HardwareMutationAdmission.ACCEPTED, flow.submit {})
        for (duringRetire in listOf(false, true)) {
            val changed = Port()
            val pending = HardwareAccountMutationFlow(HardwareOathOperation.DELETE, false, 30, changed)
            if (duringRetire) changed.onRetire = { changed.epoch++ }
            else changed.onDismiss = { changed.epoch++ }
            assertEquals(HardwareMutationAdmission.REVOKED, pending.submit { fail("new session") })
        }
    }
}
