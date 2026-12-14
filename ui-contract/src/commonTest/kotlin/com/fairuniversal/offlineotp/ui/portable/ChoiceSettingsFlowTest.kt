package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChoiceSettingsFlowTest {
    private class Port : ChoiceSettingsPort {
        var epoch = 1L
        var active = true
        var succeeds = true
        var backupReady = true
        var duringReadiness: () -> Unit = {}
        var duringAuthorization: () -> Unit = {}
        var writes = 0
        var current = "unknown imported value"
        var saved = ""
        var catalog: ((ChoiceSettingsKind) -> Map<String, String>?) = { kind -> kind.values.associateWith { "Label $it" } }
        var duringWrite: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun read(kind: ChoiceSettingsKind) = current
        override fun labels(kind: ChoiceSettingsKind) = catalog(kind)
        override fun automaticBackupReady(): Boolean { duringReadiness(); return backupReady }
        override fun save(kind: ChoiceSettingsKind, value: String): Boolean {
            writes++
            saved = value
            duringWrite()
            return succeeds
        }
    }

    @Test fun specialFeaturesUsesSharedRetryAndNeverRequestsAppearanceRecreation() {
        val port = Port().also { it.current = "false"; it.succeeds = false }
        val flow = ChoiceSettingsFlow(ChoiceSettingsKind.SPECIAL_FEATURES, port)
        assertEquals(ChoiceSettingsKind.SPECIAL_FEATURES, ChoiceSettingsKind.fromRoute("specialFeatures"))
        assertEquals(listOf("false", "true"), flow.kind.values)
        assertFalse(flow.submit(2)); assertEquals(0, port.writes)
        assertFalse(flow.submit(1)); assertEquals(1, flow.selectedIndex)
        assertTrue(flow.error.isNotEmpty()); assertFalse(flow.recreateWindowOnSave)
        port.succeeds = true
        assertTrue(flow.submit(1)); assertEquals("true", port.saved)
        assertFalse(flow.recreateWindowOnSave)
        assertFalse(flow.submit(0)); assertEquals(2, port.writes)
    }

    @Test fun everySemanticChoiceRoundTripsIndependentlyOfNativeCatalogOrder() {
        for (kind in ChoiceSettingsKind.entries) for ((index, value) in kind.values.withIndex()) {
            val port = Port().also {
                it.current = value
                it.catalog = { schema -> schema.values.reversed().associateWith { token -> "Label $token" } }
            }
            val flow = ChoiceSettingsFlow(kind, port)
            assertTrue(flow.available)
            assertEquals(index, flow.selectedIndex)
            assertEquals(kind.values.map { "Label $it" }, flow.items)
            assertTrue(flow.submit(index))
            assertEquals(value, port.saved)
            assertFalse(flow.submit(index))
            assertEquals(1, port.writes)
        }
    }

    @Test fun appearanceEligibilityAndRouteResolutionHaveOneCommonPolicy() {
        for (supported in listOf(false, true)) for (mode in listOf("auto", "manual", "unknown")) {
            assertEquals(supported, ChoiceSettingsKind.THEME_MODE.enabled(supported, mode))
            assertEquals(supported && mode == "auto", ChoiceSettingsKind.BLACK_AUTO.enabled(supported, mode))
            assertEquals(!supported || mode != "auto", ChoiceSettingsKind.THEME.enabled(supported, mode))
            assertTrue(ChoiceSettingsKind.LANGUAGE.enabled(supported, mode))
        }
        val routes = mapOf("language" to ChoiceSettingsKind.LANGUAGE, "themeMode" to ChoiceSettingsKind.THEME_MODE,
            "theme" to ChoiceSettingsKind.THEME, "blackAuto" to ChoiceSettingsKind.BLACK_AUTO)
        for ((route, kind) in routes) {
            assertEquals(kind, ChoiceSettingsKind.fromRoute(route))
            assertTrue(kind.recreatesWindow)
        }
        for (kind in listOf(ChoiceSettingsKind.SINGLE_TAP, ChoiceSettingsKind.DOUBLE_TAP, ChoiceSettingsKind.BACKUP_RETENTION)) {
            assertFalse(kind.recreatesWindow)
        }
        assertEquals(null, ChoiceSettingsKind.fromRoute("unrecognized"))
    }

    @Test fun recreationEffectIsOnlyForAChangedAppearanceValue() {
        val unchanged = Port().also { it.current = "en" }
        val unchangedFlow = ChoiceSettingsFlow(ChoiceSettingsKind.LANGUAGE, unchanged)
        assertTrue(unchangedFlow.submit(ChoiceSettingsKind.LANGUAGE.values.indexOf("en")))
        assertFalse(unchangedFlow.recreateWindowOnSave)
        val changed = Port().also { it.current = "en" }
        val changedFlow = ChoiceSettingsFlow(ChoiceSettingsKind.LANGUAGE, changed)
        assertTrue(changedFlow.submit(ChoiceSettingsKind.LANGUAGE.values.indexOf("de")))
        assertTrue(changedFlow.recreateWindowOnSave)
        val tap = ChoiceSettingsFlow(ChoiceSettingsKind.SINGLE_TAP, Port())
        assertTrue(tap.submit(2)); assertFalse(tap.recreateWindowOnSave)
    }

    @Test fun unknownStoredValueNeverSilentlyBecomesTheFirstChoice() {
        val port = Port()
        val flow = ChoiceSettingsFlow(ChoiceSettingsKind.BACKUP_RETENTION, port)
        assertEquals(-1, flow.selectedIndex)
        assertFalse(flow.submit(-1)); assertFalse(flow.submit(100))
        assertEquals(0, port.writes)
        assertTrue(flow.submit(2)); assertEquals("10", port.saved)
    }

    @Test fun missingExtraBlankOrUnavailableCatalogCannotWrite() {
        for (catalog in listOf<Map<String, String>?>(null, emptyMap(), mapOf("COPY" to "Copy"),
            ChoiceSettingsKind.SINGLE_TAP.values.associateWith { "" },
            ChoiceSettingsKind.SINGLE_TAP.values.associateWith { it } + ("FOREIGN" to "Foreign"))) {
            val port = Port().also { it.catalog = { catalog } }
            val flow = ChoiceSettingsFlow(ChoiceSettingsKind.SINGLE_TAP, port)
            assertFalse(flow.available); assertFalse(flow.submit(0)); assertEquals(0, port.writes)
        }
    }

    @Test fun failureOrExceptionKeepsDraftAndAllowsRetry() {
        for (throwing in listOf(false, true)) {
            val port = Port().also { it.succeeds = false }
            val flow = ChoiceSettingsFlow(ChoiceSettingsKind.DOUBLE_TAP, port)
            if (throwing) port.duringWrite = { error("storage unavailable") }
            assertFalse(flow.submit(4)); assertEquals(4, flow.selectedIndex)
            assertTrue(flow.error.isNotEmpty())
            port.succeeds = true; port.duringWrite = {}
            assertTrue(flow.submit(flow.selectedIndex)); assertEquals("SEND_KEYSTROKES", port.saved)
            assertEquals(2, port.writes)
        }
    }

    @Test fun revocationBeforeAndDuringWriteNeverReportsSuccessOrStaleFailure() {
        for (during in listOf(false, true)) for (kind in 0..2) {
            val port = Port().also { it.succeeds = false }
            val flow = ChoiceSettingsFlow(ChoiceSettingsKind.BACKUP_RETENTION, port)
            val revoke = { when (kind) { 0 -> flow.close(); 1 -> { port.epoch++; Unit }; else -> { port.active = false } } }
            if (during) port.duringWrite = revoke else revoke()
            assertFalse(flow.submit(3)); assertEquals(if (during) 1 else 0, port.writes)
            assertEquals("", flow.error)
        }
    }

    @Test fun reentrantSaveCannotWriteTwice() {
        val port = Port()
        val flow = ChoiceSettingsFlow(ChoiceSettingsKind.SINGLE_TAP, port)
        port.duringWrite = { assertFalse(flow.submit(0)) }
        assertTrue(flow.submit(2)); assertEquals(1, port.writes); assertEquals("COPY", port.saved)
    }
    @Test fun unavailableAutomaticBackupsKeepOffSelectableWithoutWritingOtherModes() {
        val port = Port().also { it.backupReady = false; it.current = "all_edits" }
        val flow = ChoiceSettingsFlow(ChoiceSettingsKind.AUTO_BACKUP_MODE, port)
        assertEquals(setOf(0), flow.enabledIndices)
        assertEquals(2, flow.selectedIndex)
        assertEquals(flow.strings.requirements, flow.introduction)
        assertFalse(flow.submit(1)); assertFalse(flow.submit(2)); assertEquals(0, port.writes)
        assertTrue(flow.submit(0)); assertEquals("off", port.saved); assertEquals(1, port.writes)
        assertFalse(flow.recreateWindowOnSave)
    }

    @Test fun readinessLossBlocksEnablingAndCanBeRetriedOrDisabled() {
        val port = Port(); val flow = ChoiceSettingsFlow(ChoiceSettingsKind.AUTO_BACKUP_MODE, port)
        assertEquals(setOf(0, 1, 2), flow.enabledIndices)
        port.backupReady = false
        assertFalse(flow.submit(2)); assertEquals(0, port.writes)
        assertEquals(flow.strings.requirements, flow.error); assertEquals(2, flow.selectedIndex)
        port.backupReady = true
        assertTrue(flow.submit(flow.selectedIndex)); assertEquals("all_edits", port.saved)
        val another = ChoiceSettingsFlow(ChoiceSettingsKind.AUTO_BACKUP_MODE, port)
        port.backupReady = false
        assertTrue(another.submit(0)); assertEquals("off", port.saved)
    }

    @Test fun readinessCallbackCannotAuthorizeRevokedForm() {
        for (reason in 0..2) {
            val port = Port(); val flow = ChoiceSettingsFlow(ChoiceSettingsKind.AUTO_BACKUP_MODE, port)
            port.duringReadiness = {
                when (reason) { 0 -> flow.close(); 1 -> port.epoch++; else -> port.active = false }
            }
            assertFalse(flow.submit(1)); assertEquals(0, port.writes); assertEquals("", flow.error)
        }
    }

    @Test fun automaticModePolicyRejectsUnknownValuesAndNeverBlocksOff() {
        for (ready in listOf(false, true)) {
            assertTrue(ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled("off", ready))
            assertFalse(ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled("foreign", ready))
            assertEquals(ready, ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled("new_entries", ready))
            assertEquals(ready, ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled("all_edits", ready))
        }
        assertEquals(ChoiceSettingsKind.AUTO_BACKUP_MODE, ChoiceSettingsKind.fromRoute("autoBackupMode"))
    }

    @Test fun authorizationAndReadinessCallbacksCannotReenterSave() {
        val port = Port(); val flow = ChoiceSettingsFlow(ChoiceSettingsKind.AUTO_BACKUP_MODE, port)
        port.duringAuthorization = { assertFalse(flow.submit(0)) }
        port.duringReadiness = { assertFalse(flow.submit(0)) }
        assertTrue(flow.submit(1)); assertEquals(1, port.writes); assertEquals("new_entries", port.saved)
        assertFalse(flow.submitting)
    }

}
