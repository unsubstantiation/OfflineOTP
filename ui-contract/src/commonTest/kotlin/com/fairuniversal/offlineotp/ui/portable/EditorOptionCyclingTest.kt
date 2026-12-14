package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.EntryDraftCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditorOptionCyclingTest {
    @Test fun manualKindsUseDomainOrderingAndWrap() {
        val controller = PortableVaultController().also { it.open("editor", 7, false) }
        val kinds = EntryDraftCodec().offerableKinds()
        controller.replaceDraft(mapOf("type" to kinds.first(), "label" to "kept"))
        for (next in kinds.drop(1) + kinds.first()) {
            assertTrue(controller.cycleEditorOption("type", "TOTP", 7, true))
            assertEquals(next, controller.draftSnapshot()["type"])
            assertEquals("kept", controller.draftSnapshot()["label"])
        }
    }
    @Test fun emailOptionsAndWrappingStayCommon() {
        val controller = PortableVaultController().also { it.open("emailEditor", 7, false) }
        for ((action, field, expected) in listOf(
            Triple("emailCycleProto", "inProto", listOf("1", "0")),
            Triple("emailCycleInEnc", "inEnc", listOf("1", "2", "0")),
            Triple("emailCycleOutEnc", "outEnc", listOf("1", "2", "0")))) {
            for (next in expected) {
                assertTrue(controller.cycleEditorOption(action, "TOTP", 7, true))
                assertEquals(next, controller.draftSnapshot()[field])
            }
        }
    }
    @Test fun wrongSurfaceSessionOrAuthorityCannotMutateDraft() {
        val controller = PortableVaultController().also { it.open("editor", 7, false) }
        controller.replaceDraft(mapOf("type" to "TOTP"))
        assertFalse(controller.cycleEditorOption("type", "TOTP", 8, true))
        assertFalse(controller.cycleEditorOption("type", "TOTP", 7, false))
        assertFalse(controller.cycleEditorOption("emailCycleProto", "TOTP", 7, true))
        assertFalse(controller.cycleEditorOption("unknown", "TOTP", 7, true))
        assertEquals(mapOf("type" to "TOTP"), controller.draftSnapshot())
    }
}
