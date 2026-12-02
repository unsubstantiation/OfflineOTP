package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultResetExecutorTest {
    private class Port : VaultResetPort {
        val files = VaultResetFile.entries.toMutableSet()
        val calls = mutableListOf<String>()
        var fail = ""
        var stuck: VaultResetFile? = null
        var resurrect = false
        var onHardware: (() -> Unit)? = null
        fun call(name: String) { calls += name; if (name == fail) error("IO") }
        override fun invalidateHardware() { call("hardware"); onHardware?.invoke() }
        override fun invalidateBiometric() = call("biometric")
        override fun delete(file: VaultResetFile) { call("delete-$file"); if (file != stuck) files.remove(file) }
        override fun exists(file: VaultResetFile): Boolean { call("exists-$file"); return file in files }
        override fun clearPendingBackup() { call("pending"); if (resurrect) files.add(VaultResetFile.VAULT) }
    }
    @Test fun resetQuarantinesBeforeCallbacksAndNeverRevivesOldAdmission() {
        val gate = VaultMutationAdmission(); val port = Port()
        val executor = VaultResetExecutor(gate)
        port.onHardware = {
            assertTrue(gate.blocked)
            assertFalse(executor.reset(port))
        }
        assertTrue(executor.reset(port))
        assertTrue(gate.blocked)
        assertTrue(port.files.isEmpty())
        assertEquals(listOf("hardware", "biometric"), port.calls.take(2))
        assertTrue(port.calls.indexOf("pending") > port.calls.indexOf("delete-JOURNAL"))
    }
    @Test fun errorsAndSurvivingSidecarsNeverAuthorizeFreshOwners() {
        for (failure in listOf("hardware", "biometric", "delete-VAULT", "exists-VAULT", "delete-BACKUP", "delete-JOURNAL", "pending")) {
            val gate = VaultMutationAdmission(); val port = Port().also { it.fail = failure }
            assertFalse(VaultResetExecutor(gate).reset(port))
            assertTrue(gate.blocked)
            port.fail = ""
            assertTrue(VaultResetExecutor(gate).reset(port))
            assertTrue(gate.blocked)
        }
        for (file in VaultResetFile.entries) {
            val port = Port().also { it.stuck = file }
            assertFalse(VaultResetExecutor(VaultMutationAdmission()).reset(port))
            assertFalse("pending" in port.calls)
        }
        assertFalse(VaultResetExecutor(VaultMutationAdmission()).reset(Port().also { it.resurrect = true }))
    }
}
