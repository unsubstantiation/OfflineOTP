package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupSourceFlowTest {
    private class Port : BackupSourcePort {
        var epoch = 1L
        var active = true
        var legacy = true
        var current = BackupPasswordSource.SEPARATE_PASSWORD
        var succeeds = true
        var writes = 0
        var removals = 0
        var duringWrite: () -> Unit = {}
        var duringLegacyRead: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = active
        override fun read() = current
        override fun hasLegacyPassword(): Boolean { duringLegacyRead(); return legacy }
        override fun save(source: BackupPasswordSource, removeLegacy: Boolean): Boolean {
            writes++
            duringWrite()
            if (!succeeds || source == BackupPasswordSource.VAULT_PASSWORD && legacy && !removeLegacy) return false
            if (removeLegacy) { legacy = false; removals++ }
            current = source
            return true
        }
    }

    @Test fun choosingVaultPasswordRequiresSeparateExplicitConsentBeforeAnyWrite() {
        val port = Port(); val flow = BackupSourceFlow(port)
        assertFalse(flow.confirmLegacyRemoval())
        assertFalse(flow.submit(0)); assertEquals(BackupSourceStage.REMOVE_LEGACY, flow.stage)
        assertEquals(0, port.writes); assertTrue(port.legacy)
        assertFalse(flow.submit(1)); assertEquals(0, port.writes)
        assertTrue(flow.confirmLegacyRemoval())
        assertFalse(port.legacy); assertEquals(1, port.removals)
        assertEquals(BackupPasswordSource.VAULT_PASSWORD, port.current)
        assertFalse(flow.confirmLegacyRemoval()); assertFalse(flow.submit(1)); assertEquals(1, port.writes)
    }

    @Test fun cancelAndStaleConsentNeverDeleteOrReplaceANewerSelection() {
        val port = Port(); val flow = BackupSourceFlow(port)
        assertFalse(flow.submit(0)); flow.close()
        assertFalse(flow.confirmLegacyRemoval()); assertTrue(port.legacy); assertEquals(0, port.writes)
        val newer = BackupSourceFlow(port)
        assertTrue(newer.submit(1)); assertTrue(port.legacy)
        assertFalse(flow.confirmLegacyRemoval()); assertEquals(BackupPasswordSource.SEPARATE_PASSWORD, port.current)
        assertEquals(0, port.removals)
    }

    @Test fun otherChoicesNeverCarryDeletionConsentAndNoLegacyNeedsNoConfirmation() {
        for (source in BackupPasswordSource.entries) {
            val port = Port().also { it.legacy = false; it.current = source }
            val flow = BackupSourceFlow(port)
            assertEquals(source.ordinal, flow.selectedIndex)
            assertTrue(flow.submit(source.ordinal)); assertEquals(source, port.current); assertEquals(0, port.removals)
        }
        for (index in listOf(1, 2)) {
            val port = Port(); val flow = BackupSourceFlow(port)
            assertTrue(flow.submit(index)); assertTrue(port.legacy); assertEquals(0, port.removals)
        }
    }

    @Test fun failureAndExceptionRetainConsentForRetryWithoutPrematureDeletion() {
        for (throwing in listOf(false, true)) {
            val port = Port().also { it.succeeds = false }; val flow = BackupSourceFlow(port)
            assertFalse(flow.submit(0))
            if (throwing) port.duringWrite = { error("unavailable") }
            assertFalse(flow.confirmLegacyRemoval()); assertTrue(port.legacy); assertEquals(0, port.removals)
            assertTrue(flow.error.isNotEmpty()); assertEquals(BackupSourceStage.REMOVE_LEGACY, flow.stage)
            port.succeeds = true; port.duringWrite = {}
            assertTrue(flow.confirmLegacyRemoval()); assertEquals(1, port.removals); assertEquals(2, port.writes)
        }
    }

    @Test fun invalidIndicesAndRevokedAuthorityCannotReachStorageOrUseConsent() {
        val port = Port(); val flow = BackupSourceFlow(port)
        assertFalse(flow.submit(-1)); assertFalse(flow.submit(3)); assertEquals(0, port.writes)
        assertFalse(flow.submit(0)); port.epoch++
        assertFalse(flow.confirmLegacyRemoval()); assertTrue(port.legacy); assertEquals(0, port.writes)
        for (close in listOf(false, true)) {
            val another = Port(); val operation = BackupSourceFlow(another)
            another.duringLegacyRead = { if (close) operation.close() else another.epoch++ }
            assertFalse(operation.submit(0)); assertEquals(BackupSourceStage.CHOOSE, operation.stage)
            assertFalse(operation.confirmLegacyRemoval()); assertEquals(0, another.writes)
        }
    }

    @Test fun slowFailureAndReentrantStorageCannotCompleteARevokedForm() {
        val port = Port().also { it.succeeds = false }; val flow = BackupSourceFlow(port)
        port.duringWrite = { assertFalse(flow.submit(1)); flow.close() }
        assertFalse(flow.submit(2)); assertEquals(1, port.writes); assertEquals("", flow.error)
        assertFalse(flow.submitting)
    }

    @Test fun vaultCopyFailureShowsMigrationGuidanceAndRemainsRetryable() {
        val port = Port().also { it.succeeds = false }; val flow = BackupSourceFlow(port)
        assertFalse(flow.submit(2)); assertEquals(BackupSourceText.MIGRATION_REQUIRED.fallback, flow.error)
        assertEquals(2, flow.selectedIndex); assertTrue(port.legacy)
        port.succeeds = true
        assertTrue(flow.submit(2)); assertEquals(BackupPasswordSource.VAULT_COPY, port.current)
    }
    @Test fun legacyCapabilityFailureIsFailClosedAndRetryable() {
        val port = Port(); val flow = BackupSourceFlow(port)
        port.duringLegacyRead = { error("unavailable") }
        assertFalse(flow.submit(0)); assertEquals(0, port.writes)
        assertTrue(port.legacy); assertEquals(BackupSourceStage.CHOOSE, flow.stage)
        assertTrue(flow.error.isNotEmpty()); assertFalse(flow.submitting)
        port.duringLegacyRead = {}
        assertFalse(flow.submit(0)); assertEquals(BackupSourceStage.REMOVE_LEGACY, flow.stage)
        assertTrue(flow.confirmLegacyRemoval()); assertEquals(1, port.removals)
    }

}
