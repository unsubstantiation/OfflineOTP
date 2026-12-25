package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardDisplayFlowTest {
    @Test fun storedDisplayTokensUseTheSameFallbacksAsAFreshVault() {
        val defaults = PortableCardDisplayDefaults.selection()
        val frame = PortableVaultState(emptyList(), "", emptyList(), "")
        assertEquals(defaults.tapSingle, frame.tapSingle)
        assertEquals(defaults.tapDouble, frame.tapDouble)
        assertEquals(defaults.labelSizeSp, frame.labelSizeSp)
        assertEquals(defaults.thumbnailSizeDp, frame.customThumbnailSizeDp)
        assertEquals(defaults.tapSingle, frame.copy(tapSingleName = "unknown").tapSingle)
        for (token in listOf(null, "", "unknown")) {
            assertEquals(defaults.layout.name, CardDisplayFields.storedLayout(token))
            assertEquals(defaults.labelDisplay.name, CardDisplayFields.storedLabelDisplay(token))
            assertEquals(defaults.tapSingle.name, CardDisplayFields.storedTapMode(token, defaults.tapSingle.name))
        }
        assertEquals("FULL", CardDisplayFields.storedLayout(" full "))
        assertEquals("MULTILINE", CardDisplayFields.storedLabelDisplay("multiline"))
    }

    private fun initial() = PortableCardDisplaySelection(
        PortableCardLayout.DEFAULT, false, true, 3, true, PortableLabelDisplay.TRUNCATE,
        true, 0, true, PortableTapMode.REVEAL, PortableTapMode.NOTHING)

    private class Port : CardDisplayPort {
        var epoch = 1L
        var active = true
        var writes = 0
        var succeeds = true
        var duringWrite: () -> Unit = {}
        var saved: PortableCardDisplaySelection? = null
        override fun generation() = epoch
        override fun authorized() = active
        override fun persist(selection: PortableCardDisplaySelection): Boolean {
            writes++
            saved = selection
            duringWrite()
            return succeeds
        }
    }

    @Test fun failureKeepsDraftForRetryAndSuccessIsSingleUse() {
        val port = Port().also { it.succeeds = false }
        val flow = CardDisplayFlow(port, initial())
        val edited = initial().copy(layout = PortableCardLayout.COMPACT, hideIssuer = true)
        assertFalse(flow.submit(edited))
        assertTrue(flow.failed)
        assertEquals(edited, flow.selection)
        port.succeeds = true
        assertTrue(flow.submit(flow.selection))
        assertFalse(flow.submit(initial()))
        assertEquals(2, port.writes)
        assertEquals(edited, port.saved)
    }

    @Test fun invalidChoicesCannotReachNativeStorage() {
        val port = Port()
        val flow = CardDisplayFlow(port, initial())
        for (bad in listOf(initial().copy(tokenGroupSize = null), initial().copy(tokenGroupSize = 4),
            initial().copy(labelSizeSp = 99), initial().copy(thumbnailSizeDp = 10),
            initial().copy(tapToRevealTimeoutSeconds = 1))) {
            assertFalse(flow.submit(bad))
        }
        assertEquals(0, port.writes)
    }

    @Test fun minimizeOnCopyIsPreservedFromTheCurrentSelection() {
        // The form does not show minimize-on-copy; the vault behaviour dialog owns it, so a
        // submitted value never changes it here. A null group size is simply invalid (above).
        val port = Port()
        val flow = CardDisplayFlow(port, initial())
        assertTrue(flow.submit(initial().copy(minimizeOnCopy = true)))
        assertEquals(3, port.saved?.tokenGroupSize)
        assertEquals(false, port.saved?.minimizeOnCopy)
    }

    @Test fun revocationDuringWriteCannotCompleteOrMarkStaleFailure() {
        for (kind in 0..2) {
            val port = Port().also { it.succeeds = false }
            val flow = CardDisplayFlow(port, initial())
            port.duringWrite = {
                when (kind) { 0 -> flow.close(); 1 -> port.epoch++; else -> port.active = false }
            }
            assertFalse(flow.submit(initial()))
            assertFalse(flow.failed)
            assertEquals(1, port.writes)
        }
    }

    @Test fun throwingWriterIsRetryableAndReentrantSubmissionIsRefused() {
        val port = Port()
        val flow = CardDisplayFlow(port, initial())
        port.duringWrite = {
            assertFalse(flow.submit(initial()))
            error("unavailable")
        }
        assertFalse(flow.submit(initial()))
        assertTrue(flow.failed)
        port.duringWrite = {}
        assertTrue(flow.submit(initial()))
        assertEquals(2, port.writes)
    }
}
