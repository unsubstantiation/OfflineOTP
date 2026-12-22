package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PortableActionNavigationTest {
    private fun route(action: String, current: String = "settings", permitted: Boolean = true,
                      busy: Boolean = false, epoch: Long = 7) =
        PortableActionNavigation.route(action, current, permitted, busy, 7, epoch)

    // No "sort" among them: the order menu is deleted, so its key is no longer a plain route.
    @Test fun plainRoutesOnlyOpenKnownSurfaces() {
        for (surface in listOf("about", "autoLock", "passwordChange", "settings", "backups", "uriImport",
            "storageLocation", "cardLayout", "searchIncludes", "appearance", "automaticBackup")) {
            val plan = assertNotNull(route(surface))
            assertEquals(surface, plan.surface)
            assertTrue(VaultSurfaceKeys.isKnown(assertNotNull(plan.surface)))
            assertFalse(plan.closeCurrent); assertFalse(plan.cancelPayload); assertNull(plan.picker)
        }
        assertEquals("prefsExportConfirm", assertNotNull(route("prefsExport")).surface)
        for (gesture in listOf("revealTimeout", "singleTap", "doubleTap"))
            assertEquals("cardLayout", assertNotNull(route(gesture)).surface, gesture)
        val export = assertNotNull(route("backupExport"))
        assertEquals("backupExportDialog", export.surface)
        assertTrue(export.clearDraft); assertTrue(export.keepDraft)
    }
    @Test fun filePickersShareMappingAndCloseBeforeLaunch() {
        val expected = mapOf("backupImport" to "backup", "csvImport" to "backup",
            "importPasswordsCsv" to "passwordsCsv", "prefsImport" to "preferences",
            "fairEmailImport" to "fairEmail", "thunderbirdImport" to "thunderbird", "sshBossImport" to "sshBoss")
        for ((action, picker) in expected) {
            val plan = assertNotNull(route(action))
            assertEquals(picker, plan.picker); assertTrue(plan.closeCurrent); assertNull(plan.surface)
        }
    }
    @Test fun qrLaunchPreservesOnlyItsOwningSurfaceAndClearsReplacedPayloads() {
        assertFalse(assertNotNull(route("qrCamera", "uriImport")).closeCurrent)
        assertTrue(assertNotNull(route("qrCamera", "editor")).closeCurrent)
        val image = assertNotNull(route("qrImageFromTools"))
        assertEquals("uriImport", image.surface); assertEquals("qrImage", image.picker); assertTrue(image.cancelPayload)
        assertTrue(assertNotNull(route("switchToUriImport")).cancelPayload)
        assertTrue(assertNotNull(route("qrImageDiscard")).cancelPayload)
        assertNull(assertNotNull(route("qrImageDiscard")).picker)
    }
    @Test fun unauthorizedBusyOrStaleRoutesCannotLaunchAndEffectCommandsAreNotPlainRoutes() {
        for (action in listOf("settings", "prefsImport", "qrCamera", "backupExport")) {
            assertNull(route(action, permitted = false))
            assertNull(route(action, busy = true))
            assertNull(route(action, epoch = 8))
            assertNotNull(route(action, current = "", epoch = 8)) // No previous dialog epoch to inherit.
        }
        for (action in listOf("unknown", "hardwareEnroll", "passwordImportPreview", "csvExport")) assertNull(route(action))
    }
}
