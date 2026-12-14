package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PreferencesTransferSubmissionTest {
    private class Port : PreferencesTransferPort {
        var epoch = 1L
        var active = true
        var exports = 0
        var imports = 0
        var result = PreferencesTransferResult("saved", 2)
        var callback: () -> Unit = {}
        var duringAuthorization: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun hasImportData() = true
        override fun exportPreferences(): PreferencesTransferResult { exports++; callback(); return result }
        override fun importPreferences(): PreferencesTransferResult { imports++; callback(); return result }
    }
    @Test fun commonRoutesExportAndImportAndPublishesOnlyAcceptedEffects() {
        for (key in listOf("prefsExportConfirm", "prefsConfirm")) {
            val controller = PortableVaultController().also { it.open(key, 1, false) }
            val port = Port()
            val result = PreferencesTransferSubmission.submit(controller, port)
            assertTrue(result.accepted); assertTrue(result.closeSurface)
            assertEquals(key == "prefsExportConfirm", result.offerExport)
            assertEquals(key == "prefsConfirm", result.clearImport)
            assertEquals(if (key == "prefsExportConfirm") 1 else 0, port.exports)
            assertEquals(if (key == "prefsConfirm") 1 else 0, port.imports)
            assertFalse(PreferencesTransferSubmission.submit(controller, port).accepted)
        }
    }
    @Test fun nativeFailureRetainsSurfaceForRetryWithoutOfferingExport() {
        val controller = PortableVaultController().also { it.open("prefsExportConfirm", 1, false) }
        val port = Port().also { it.result = PreferencesTransferResult("failed") }
        val failed = PreferencesTransferSubmission.submit(controller, port)
        assertTrue(failed.accepted); assertFalse(failed.closeSurface); assertFalse(failed.offerExport)
        port.result = PreferencesTransferResult("saved")
        assertTrue(PreferencesTransferSubmission.submit(controller, port).offerExport)
    }
    @Test fun sessionRevocationAndReentrantSubmissionCannotPublishOrDuplicateWork() {
        val controller = PortableVaultController().also { it.open("prefsExportConfirm", 1, false) }
        val port = Port()
        port.callback = { assertFalse(PreferencesTransferSubmission.submit(controller, port).accepted); port.epoch++ }
        assertFalse(PreferencesTransferSubmission.submit(controller, port).accepted)
        assertEquals(1, port.exports)
    }
    @Test fun unrelatedPreferenceOperationNeverExecutesTransferCapabilities() {
        val controller = PortableVaultController().also { it.open("appearance", 1, false) }
        val port = Port()
        assertFalse(PreferencesTransferSubmission.submit(controller, port).accepted)
        assertEquals(0, port.imports + port.exports)
    }
    @Test fun capabilityCallbacksCannotReenterBeforeControllerRequestExists() {
        val controller = PortableVaultController().also { it.open("prefsExportConfirm", 1, false) }
        val port = Port()
        port.duringAuthorization = { assertFalse(PreferencesTransferSubmission.submit(controller, port).accepted) }
        assertTrue(PreferencesTransferSubmission.submit(controller, port).offerExport)
        assertEquals(1, port.exports)
    }
    @Test fun changedAuthorityBeforeNativeExecutionPreventsTheEffect() {
        val controller = PortableVaultController().also { it.open("prefsExportConfirm", 1, false) }
        val port = Port()
        var reads = 0
        port.duringAuthorization = { reads++; if (reads == 2) port.epoch++ }
        assertFalse(PreferencesTransferSubmission.submit(controller, port).accepted)
        assertEquals(0, port.exports)
        assertFalse(controller.submitting)
    }

}
