package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class PendingBackupTriggerTest {
    private class Port : BackupTriggerPort {
        val calls = mutableListOf<String>()
        var stop = ""
        var copy = false; var login = false
        val failures = mutableListOf<BackupTriggerFailure>()
        private fun probe(name: String): Boolean { calls.add(name); return stop != name }
        override fun enabled() = probe("enabled")
        override fun locationAvailable() = probe("location")
        override fun unlocked() = probe("unlocked")
        override fun vaultCopy(): Boolean { calls.add("copy"); return copy }
        override fun loginPassword(): Boolean { calls.add("login"); return login }
        override fun automaticEnabled() = probe("automatic")
        override fun pending() = probe("pending")
        override fun acquireSlot() = probe("slot")
        override fun passwordAvailable() = probe("password")
        override fun supportedEncryption() = probe("encryption")
        override fun failed(reason: BackupTriggerFailure) { failures.add(reason) }
        override fun enqueueUnique() { calls.add("enqueue") }
    }
    private val order = listOf("enabled", "location", "unlocked", "copy", "login", "automatic", "pending", "slot", "password", "encryption", "enqueue")
    @Test fun eligibleTriggerAcquiresOneSlotAndEnqueuesOnlyAfterAllGates() {
        val port = Port(); PendingBackupTrigger().receive(port)
        assertEquals(order, port.calls); assertTrue(port.failures.isEmpty())
    }
    @Test fun eachRejectionShortCircuitsWithoutReadingLaterCapabilities() {
        val expected = mapOf("enabled" to BackupTriggerFailure.DISABLED, "location" to BackupTriggerFailure.NO_LOCATION,
            "password" to BackupTriggerFailure.NO_PASSWORD, "encryption" to BackupTriggerFailure.UNSUPPORTED_ENCRYPTION)
        for (gate in listOf("enabled", "location", "unlocked", "automatic", "pending", "slot", "password", "encryption")) {
            val port = Port().apply { stop = gate }; PendingBackupTrigger().receive(port)
            assertEquals(order.take(order.indexOf(gate) + 1), port.calls)
            assertEquals(listOfNotNull(expected[gate]), port.failures)
        }
    }
    @Test fun sessionCredentialModesCannotBeScheduledAsDetachedPasswordExports() {
        for (copy in listOf(true, false)) {
            val port = Port().apply { this.copy = copy; login = !copy }; PendingBackupTrigger().receive(port)
            assertEquals(order.take(order.indexOf(if (copy) "copy" else "login") + 1), port.calls)
            assertTrue(port.failures.isEmpty()); assertFalse("slot" in port.calls)
        }
    }
}
