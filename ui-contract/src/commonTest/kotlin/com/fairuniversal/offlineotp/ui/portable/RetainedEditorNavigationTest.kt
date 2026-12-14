package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RetainedEditorNavigationTest {
    private fun editor() = PortableVaultController().also {
        it.open(VaultSurfaceKeys.EDITOR, 7, false)
        it.replaceDraft(mapOf("label" to "Draft", "secret" to "not-logged"))
    }

    @Test fun retainedChildrenRestoreExactParentDraftOnce() {
        for (action in listOf(EntryEditorAction.DETAILS, EntryEditorAction.QR)) {
            val controller = editor()
            val original = controller.draftSnapshot()
            assertTrue(controller.openEditorChild(action, 2, true, 7, true))
            assertTrue(controller.draftSnapshot().isEmpty())
            assertTrue(controller.returnFromEditorChild(true, 7, true))
            assertEquals(VaultSurfaceKeys.EDITOR, controller.navigation.key)
            assertEquals(original, controller.draftSnapshot())
            assertFalse(controller.returnFromEditorChild(true, 7, true))
        }
    }

    @Test fun deleteDiscardsEditorAsRequiredByCommonPolicy() {
        val controller = editor()
        assertTrue(controller.openEditorChild(EntryEditorAction.DELETE, 2, true, 7, true))
        assertEquals(VaultSurfaceKeys.DELETE, controller.navigation.key)
        assertFalse(controller.returnFromEditorChild(true, 7, true))
        assertTrue(controller.draftSnapshot().isEmpty())
    }

    @Test fun invalidChildCannotRetireCurrentDraft() {
        for (reason in 0..3) {
            val controller = editor()
            val original = controller.draftSnapshot()
            assertFalse(controller.openEditorChild(EntryEditorAction.DETAILS,
                if (reason == 0) -1 else 2, reason != 1, if (reason == 2) 8 else 7, reason != 3))
            assertEquals(original, controller.draftSnapshot())
            assertEquals(VaultSurfaceKeys.EDITOR, controller.navigation.key)
        }
    }

    @Test fun staleReturnConsumesParentAndNeverResurrectsSecrets() {
        for (reason in 0..2) {
            val controller = editor()
            assertTrue(controller.openEditorChild(EntryEditorAction.QR, 2, true, 7, true))
            assertFalse(controller.returnFromEditorChild(reason != 0, if (reason == 1) 8 else 7, reason != 2))
            assertFalse(controller.returnFromEditorChild(true, 7, true))
            assertTrue(controller.draftSnapshot().isEmpty())
        }
    }

    @Test fun unrelatedNavigationAndCloseRetireRetainedDraft() {
        for (close in listOf(false, true)) {
            val controller = editor()
            assertTrue(controller.openEditorChild(EntryEditorAction.DETAILS, 2, true, 7, true))
            if (close) controller.close() else controller.open("appearance", 7, false)
            assertFalse(controller.returnFromEditorChild(true, 7, true))
            assertTrue(controller.draftSnapshot().isEmpty())
        }
    }
}
