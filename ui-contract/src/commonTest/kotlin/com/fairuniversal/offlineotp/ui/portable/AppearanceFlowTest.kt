package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearanceFlowTest {
    private class Port : AppearancePort {
        var epoch = 1L
        var active = true
        var succeeds = true
        var writes = 0
        var saved = emptyMap<String, String>()
        var duringWrite: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = active
        override fun persist(values: Map<String, String>): Boolean {
            writes++; saved = values.toMap(); duringWrite()
            return succeeds
        }
    }

    @Test fun normalizationAndBlackAutoPolicyAreCommonAndCompletionIsSingleUse() {
        val port = Port(); val flow = AppearanceFlow(port, "system", false)
        assertTrue(flow.submit(" DARK ", true))
        assertEquals(mapOf("theme" to "dark", "blackInAuto" to "false"), port.saved)
        assertEquals("dark", flow.theme); assertFalse(flow.blackInAuto)
        assertFalse(flow.submit("light", false)); assertEquals(1, port.writes)
        val system = AppearanceFlow(port, "dark", false)
        assertTrue(system.submit("system", true)); assertTrue(system.blackInAuto)
        assertEquals("true", port.saved["blackInAuto"])
    }

    @Test fun invalidThemeNeverWritesAndValidSelectionCanBeRetried() {
        val port = Port(); val flow = AppearanceFlow(port, "system", false)
        assertFalse(flow.submit("unsupported", true)); assertEquals(0, port.writes)
        assertTrue(flow.error.isNotEmpty())
        assertTrue(flow.submit("light", false)); assertEquals(1, port.writes)
    }

    @Test fun failureOrExceptionKeepsBothFieldsForRetry() {
        for (throwing in listOf(false, true)) {
            val port = Port().also { it.succeeds = false }; val flow = AppearanceFlow(port, "light", false)
            if (throwing) port.duringWrite = { error("disk unavailable") }
            assertFalse(flow.submit("system", true)); assertTrue(flow.error.isNotEmpty())
            assertEquals("system", flow.theme); assertTrue(flow.blackInAuto)
            port.succeeds = true; port.duringWrite = {}
            assertTrue(flow.submit(flow.theme, flow.blackInAuto)); assertEquals(2, port.writes)
        }
    }

    @Test fun closedExpiredOrReplacedSessionCannotCompleteOrRenderStaleFailure() {
        for (during in listOf(false, true)) for (reason in 0..2) {
            val port = Port().also { it.succeeds = false }; val flow = AppearanceFlow(port, "system", false)
            val revoke = { when (reason) { 0 -> flow.close(); 1 -> { port.epoch++; Unit }; else -> { port.active = false } } }
            if (during) port.duringWrite = revoke else revoke()
            assertFalse(flow.submit("black", false)); assertEquals(if (during) 1 else 0, port.writes)
            assertEquals("", flow.error)
        }
    }

    @Test fun reentrantWriteCannotSubmitTwice() {
        val port = Port(); val flow = AppearanceFlow(port, "system", false)
        port.duringWrite = { assertFalse(flow.submit("light", false)) }
        assertTrue(flow.submit("dark", false)); assertEquals(1, port.writes)
    }

    @Test fun portableReplacementCannotAcceptOldAppearanceResult() {
        val controller = PortableVaultController()
        controller.open("appearance", 1L, false)
        controller.change("theme", "dark", true, false)
        val port = Port()
        port.duringWrite = {
            controller.close()
            controller.open("appearance", 1L, false)
            controller.change("theme", "light", true, false)
        }
        val result = AppearanceSubmission.submit(controller, port)
        assertFalse(result.accepted); assertFalse(result.closeSurface)
        assertEquals("", controller.submitError)
        assertEquals("light", controller.beginPreferences(1L, true, false)?.values?.get("theme"))
    }
}
