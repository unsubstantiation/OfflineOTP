package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BooleanSettingsFlowTest {
    private open class Port : BooleanSettingsPort {
        var epoch = 1L
        var active = true
        var succeeds = true
        var writes = 0
        var saved: Map<BooleanSetting, Boolean> = emptyMap()
        override fun generation() = epoch
        override fun authorized() = active
        override fun read(kind: BooleanSettingsKind) = kind.fields.associateWith { true }
        override fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean {
            writes++
            saved = values
            return succeeds
        }
    }

    @Test fun everyFormUsesItsCommonSchemaAndCanPersistAllUnchecked() {
        for (kind in BooleanSettingsKind.entries) {
            val port = Port()
            val flow = BooleanSettingsFlow(kind, port)
            assertEquals(kind.fields.map { "choice:${it.name}" }, flow.state.sections.single().rows.map { it.key })
            assertEquals(kind.fields.indices.toSet(), flow.initialSelected)
            assertTrue(flow.confirmSelection(emptySet()))
            assertEquals(kind.fields.associateWith { false }, port.saved)
            assertFalse(flow.confirmSelection(setOf(0)))
            assertEquals(1, port.writes)
        }
    }

    @Test fun invalidIndicesAndForeignOrDuplicateFieldsNeverReachStorage() {
        val port = Port()
        val flow = BooleanSettingsFlow(BooleanSettingsKind.BACKUP_FILES, port)
        for (indices in listOf(setOf(-1), setOf(2), setOf(0, 999))) assertFalse(flow.confirmSelection(indices))
        for (raw in listOf("ALLOW_SCREENSHOTS", "APPEND_DATE_TIME,APPEND_DATE_TIME", "unknown", "APPEND_DATE_TIME,")) {
            assertFalse(flow.confirm(raw))
        }
        assertEquals(0, port.writes)
        assertTrue(flow.confirm("APPEND_DATE_TIME"))
        assertEquals(mapOf(BooleanSetting.APPEND_DATE_TIME to true, BooleanSetting.ASK_FOR_DESTINATION to false), port.saved)
    }

    @Test fun storageFailureRetainsTheEditedSelectionAndAllowsRetry() {
        val port = Port().also { it.succeeds = false }
        val flow = BooleanSettingsFlow(BooleanSettingsKind.SCREEN_PRIVACY, port)
        assertFalse(flow.confirmSelection(setOf(1)))
        assertEquals(setOf(1), flow.initialSelected)
        assertTrue(flow.state.message.isNotEmpty())
        port.succeeds = true
        assertTrue(flow.confirmSelection(setOf(1)))
        assertEquals(2, port.writes)
    }

    @Test fun authorityGenerationAndDismissalAreRequiredBeforeAnyWrite() {
        for (revoke in listOf<(Port, BooleanSettingsFlow) -> Unit>(
            { port, _ -> port.active = false }, { port, _ -> port.epoch++ }, { _, flow -> flow.close() }
        )) {
            val port = Port()
            val flow = BooleanSettingsFlow(BooleanSettingsKind.INPUT_PROTECTION, port)
            revoke(port, flow)
            assertFalse(flow.confirmSelection(emptySet()))
            assertEquals(0, port.writes)
        }
    }
    @Test fun missingSnapshotValuesCannotOverwritePoliciesWithInventedDefaults() {
        val port = object : Port() {
            override fun read(kind: BooleanSettingsKind) = emptyMap<BooleanSetting, Boolean>()
        }
        val flow = BooleanSettingsFlow(BooleanSettingsKind.SCREEN_PRIVACY, port)
        assertFalse(flow.state.showConfirm)
        assertTrue(flow.state.message.isNotEmpty())
        assertFalse(flow.confirmSelection(emptySet()))
        assertEquals(0, port.writes)
    }

    @Test fun postWriteRevocationDoesNotReportSuccessfulCompletion() {
        val port = object : Port() {
            override fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean {
                super.save(kind, values)
                epoch++
                return true
            }
        }
        val flow = BooleanSettingsFlow(BooleanSettingsKind.BACKUP_FILES, port)
        assertFalse(flow.confirmSelection(emptySet()))
        assertEquals(1, port.writes)
    }

    @Test fun policyWireValuesAndNotificationEffectAreCommon() {
        assertEquals(listOf("accounts", "settings"), BooleanSettingsKind.PANIC.fields.map { it.policyValue })
        assertEquals(listOf("encrypted"), BooleanSettingsKind.BACKUP_BROADCASTS.fields.map { it.policyValue })
        for (kind in BooleanSettingsKind.entries) {
            val port = Port()
            val flow = BooleanSettingsFlow(kind, port)
            assertFalse(flow.requestNotificationPermissionOnSave)
            assertTrue(flow.confirmSelection(kind.fields.indices.toSet()))
            assertEquals(kind == BooleanSettingsKind.BACKUP_BROADCASTS, flow.requestNotificationPermissionOnSave)
            assertEquals(kind == BooleanSettingsKind.SCREEN_PRIVACY, flow.effectsOnSave.refreshScreenPrivacy)
            assertEquals(kind == BooleanSettingsKind.BACKUP_BROADCASTS, flow.effectsOnSave.requestNotificationPermission)
        }
        val empty = BooleanSettingsFlow(BooleanSettingsKind.BACKUP_BROADCASTS, Port())
        assertTrue(empty.confirmSelection(emptySet()))
        assertFalse(empty.requestNotificationPermissionOnSave)
    }

    @Test fun failedOrRevokedBroadcastSaveCannotRequestPermission() {
        val failed = Port().also { it.succeeds = false }
        val retry = BooleanSettingsFlow(BooleanSettingsKind.BACKUP_BROADCASTS, failed)
        assertFalse(retry.confirmSelection(setOf(0)))
        assertFalse(retry.requestNotificationPermissionOnSave)
        failed.succeeds = true
        assertTrue(retry.confirmSelection(setOf(0)))
        assertTrue(retry.requestNotificationPermissionOnSave)
        lateinit var flow: BooleanSettingsFlow
        val revoked = object : Port() {
            override fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean {
                flow.close()
                return true
            }
        }
        flow = BooleanSettingsFlow(BooleanSettingsKind.BACKUP_BROADCASTS, revoked)
        assertFalse(flow.confirmSelection(setOf(0)))
        assertFalse(flow.requestNotificationPermissionOnSave)
    }

    @Test fun authorizationCallbackThatClosesFormCannotAuthorizeItsWrite() {
        lateinit var flow: BooleanSettingsFlow
        val port = object : Port() {
            override fun authorized(): Boolean { flow.close(); return true }
        }
        flow = BooleanSettingsFlow(BooleanSettingsKind.PANIC, port)
        assertFalse(flow.confirmSelection(setOf(0, 1)))
        assertEquals(0, port.writes)
    }

}
