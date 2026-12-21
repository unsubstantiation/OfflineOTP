package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PlaintextExportKind
import com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaintextExportPresentationTest {
    @Test fun selectionNeverBecomesAWriteNotice() {
        var selections = 0
        val presentation = PlaintextExportPresentation(
            PlaintextExportPhase.SELECT, PlaintextExportKind.EMAIL, {}, {}
        ) { selections++; null }
        assertNull(presentation.notice)
        assertEquals(0, selections)
        assertNull(presentation.selectedForm())
        assertEquals(1, selections)
        assertFailsWith<IllegalArgumentException> {
            PlaintextExportNotice(PlaintextExportKind.EMAIL, PlaintextExportPhase.SELECT, {}, {})
        }
    }

    @Test fun eachNoticeRetainsItsPhaseAndOnlyConfirmationCanExport() {
        for (kind in PlaintextExportKind.entries) {
            for (phase in PlaintextExportPhase.entries.filter { it != PlaintextExportPhase.SELECT }) {
                var exports = 0
                var dismissals = 0
                val presentation = PlaintextExportPresentation(phase, kind, { exports++ }, { dismissals++ }) {
                    error("a notice must not evaluate the selection")
                }
                val notice = requireNotNull(presentation.notice)
                assertEquals(phase, notice.phase)
                assertEquals(kind, notice.kind)
                assertNull(presentation.selectedForm())
                assertTrue(notice.strings.message(notice).isNotBlank())
                notice.confirm()
                assertEquals(if (phase == PlaintextExportPhase.CONFIRM) 1 else 0, exports)
                assertEquals(if (phase == PlaintextExportPhase.CONFIRM) 0 else 1, dismissals)
            }
        }
    }
}
