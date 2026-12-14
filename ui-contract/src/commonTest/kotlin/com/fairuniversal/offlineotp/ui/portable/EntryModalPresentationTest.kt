package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryModalPresentationTest {
    private fun plan(action: String, kind: String = "HOTP", revealed: Boolean = true,
                     qr: Boolean = true, editor: Boolean = false, allowed: Boolean = true,
                     busy: Boolean = false, index: Long = 3) =
        EntryModalPresentation.plan(action, index, kind, revealed, qr, editor, allowed, busy)

    @Test fun modalTitlesUseCommonLabelsAndLocalizedNameFormatting() {
        val words = VaultOperationStrings(qrCode = "QR", passwordDetailsTitle = "PW", details = "D",
            setHotpCounter = "C", chooseArtwork = "A", namedModalTitle = { title, name -> "$name:$title" })
        assertEquals("name:QR", EntryModalPresentation.title(PortableEntryActionKind.QR, "name", words))
        assertEquals("name:PW", EntryModalPresentation.title(PortableEntryActionKind.PASSWORD_DETAILS, "name", words))
        assertEquals("name:D", EntryModalPresentation.title(PortableEntryActionKind.ENTRY_DETAILS, "name", words))
        assertEquals("D", EntryModalPresentation.title(PortableEntryActionKind.ENTRY_DETAILS, " ", words))
        assertEquals("C", EntryModalPresentation.title(PortableEntryActionKind.COUNTER, "name", words))
        assertEquals("A", EntryModalPresentation.title(PortableEntryActionKind.THUMBNAIL, "name", words))
    }

    @Test fun commonPolicyChoosesModalAndGuardsEntryKindAndDisclosure() {
        assertEquals("pinEdit", assertNotNull(plan("pin", "MOTP", false)).surface)
        assertNull(plan("pin", "TOTP"))
        assertEquals("counterEdit", assertNotNull(plan("counter")).surface)
        assertNull(plan("counter", "TOTP")); assertNull(plan("counter", revealed = false))
        assertEquals("thumbnailEdit", assertNotNull(plan("thumbnail")).surface)
        assertEquals("details:3", assertNotNull(plan("details")).surface)
        assertNull(plan("details", revealed = false)); assertNull(plan("emailDetails", "HOTP"))
        assertNotNull(plan("emailDetails", "EMAIL"))
        assertNull(plan("qr", qr = false)); assertNull(plan("qr", revealed = false))
        assertEquals("qr", assertNotNull(plan("qr")).surface)
        assertNull(plan("edit", revealed = false))
        assertEquals(EntryModalEffect.EDIT, assertNotNull(plan("edit")).effect)
        assertEquals("delete", assertNotNull(plan("delete", revealed = false)).surface)
    }
    @Test fun editorChildrenUseTheExistingCommonEditorLifecycle() {
        for ((action, child) in mapOf("details" to EntryEditorAction.DETAILS,
            "qr" to EntryEditorAction.QR, "qrFromEdit" to EntryEditorAction.QR, "delete" to EntryEditorAction.DELETE)) {
            val plan = assertNotNull(plan(action, editor = true))
            assertEquals(EntryModalEffect.EDITOR_CHILD, plan.effect)
            assertEquals(child, plan.childAction)
            assertEquals("", plan.surface)
        }
        assertNull(plan("qrFromEdit", editor = false))
    }
    @Test fun noModalCanBypassAuthoritySubmissionOrValidIdentityMetadata() {
        for (action in listOf("pin", "counter", "thumbnail", "details", "emailDetails", "qr", "qrFromEdit", "edit", "delete")) {
            assertTrue(EntryModalPresentation.handles(action))
            assertNull(plan(action, allowed = false)); assertNull(plan(action, busy = true))
            assertNull(plan(action, index = -1)); assertNull(plan(action, index = Long.MAX_VALUE))
            assertNull(plan(action, kind = ""))
        }
        assertNull(plan("unknown"))
    }
}
