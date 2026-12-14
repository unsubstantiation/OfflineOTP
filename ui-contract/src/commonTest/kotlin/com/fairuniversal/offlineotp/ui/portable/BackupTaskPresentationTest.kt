package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupTaskPresentationTest {
    @Test fun decodeSuccessCanOnlyOpenPreviewAndMissingPayloadIsFailure() {
        assertEquals(BackupTaskRoute.RESTORE_PREVIEW, BackupTaskPresentation.complete(BackupTaskKind.RESTORE, true, true))
        assertEquals(BackupTaskRoute.RESTORE_FAILED, BackupTaskPresentation.complete(BackupTaskKind.RESTORE, true, false))
        assertEquals(BackupTaskRoute.RESTORE_FAILED, BackupTaskPresentation.complete(BackupTaskKind.RESTORE, false, true))
    }

    @Test fun exportsReportNativeWriteOutcomeAndUnknownTasksDoNothing() {
        for (payload in listOf(false, true)) {
            assertEquals(BackupTaskRoute.EXPORT_SAVED, BackupTaskPresentation.complete(BackupTaskKind.EXPORT, true, payload))
            assertEquals(BackupTaskRoute.EXPORT_FAILED, BackupTaskPresentation.complete(BackupTaskKind.EXPORT, false, payload))
            assertEquals(BackupTaskRoute.IGNORE, BackupTaskPresentation.complete(BackupTaskKind.NONE, true, payload))
        }
    }

    @Test fun runningTaskDisablesBothOperationsAndUnknownStateDoesNotOverrideControls() {
        assertNull(BackupTaskPresentation.progress(BackupTaskKind.NONE, true))
        for (kind in listOf(BackupTaskKind.EXPORT, BackupTaskKind.RESTORE)) {
            val running = BackupTaskPresentation.progress(kind, true)!!
            assertFalse(running.allowExit); assertFalse(running.exportEnabled); assertFalse(running.restoreEnabled)
            val idle = BackupTaskPresentation.progress(kind, false)!!
            assertTrue(idle.allowExit); assertTrue(idle.exportEnabled); assertTrue(idle.restoreEnabled)
        }
    }

    @Test fun failedTaskUsesSaveDocumentIntentWithoutTreatingItAsSuccessfulExport() {
        assertEquals(BackupTaskRoute.EXPORT_FAILED, BackupTaskPresentation.failed(BackupTaskKind.NONE, true))
        assertEquals(BackupTaskRoute.EXPORT_FAILED, BackupTaskPresentation.failed(BackupTaskKind.EXPORT, false))
        assertEquals(BackupTaskRoute.RESTORE_FAILED, BackupTaskPresentation.failed(BackupTaskKind.RESTORE, false))
    }
}
