package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertFalse

class SshBossExportInputTest {
    private val words = VaultControllerStrings(sshBossExportSelectionMissing = "selection",
        exportPasswordInvalid = "missing", exportPasswordMismatch = "mismatch",
        passwordBrokenCharacter = "unicode", passwordTooLong = { "long" })
    private fun error(selected: List<Int?> = listOf(4), plain: Boolean = false,
                      password: String = "secret", confirmation: String = password) =
        SshBossExportInput.validationError(selected, setOf(4, 9), plain, password, confirmation, words)

    @Test fun sparseSnapshotSelectionRejectsEmptyNullDuplicatesAndUnselectedIndexes() {
        for (selected in listOf(emptyList(), listOf(null), listOf(0), listOf(4, 4), listOf(4, 8))) {
            assertEquals("selection", error(selected))
            assertEquals("selection", error(selected, plain = true))
        }
        assertNull(error(listOf(9, 4)))
    }

    @Test fun encryptionRequiresBoundedMatchingWellFormedPasswordButPlaintextIsExplicit() {
        assertEquals("missing", error(password = ""))
        assertEquals("mismatch", error(confirmation = "different"))
        assertEquals("unicode", error(password = "bad\uD800"))
        assertEquals("unicode", error(confirmation = "bad\uDC00"))
        assertEquals("long", error(password = "x".repeat(PortableInputBounds.MAX_TEXT_CHARS + 1)))
        assertNull(error(password = "x".repeat(PortableInputBounds.MAX_TEXT_CHARS)))
        assertNull(error(plain = true, password = "", confirmation = "ignored"))
        assertNull(error(plain = true, password = "\uD800"))
    }

    private fun controller(password: String, plain: Boolean = false): PortableVaultController = PortableVaultController().also {
        it.openSshBossExport(listOf(PortableInterchangeCandidate(4, "SSH_KEY", "key"),
            PortableInterchangeCandidate(9, "PASSWORD", "session")), 12, 7)
        it.toggleSshBossExport(9)
        it.change("sshBossExportPassword", password, true, false)
        it.change("sshBossExportConfirm", password, true, false)
        it.change("sshBossPlain", plain.toString(), true, false)
    }

    @Test fun directPortableCallbackUsesSamePolicyAndClearsPasswordDraftEvenWhenRejected() {
        val rejected = controller("bad\uD800")
        assertNull(rejected.beginSshBossExport(12, listOf("4", "9"), 7, true))
        assertFalse(rejected.draftSnapshot().containsKey("sshBossExportPassword"))
        assertFalse(rejected.draftSnapshot().containsKey("sshBossExportConfirm"))
        val accepted = controller("secret")
        assertNotNull(accepted.beginSshBossExport(12, listOf("9"), 7, true))
        assertNull(accepted.beginSshBossExport(12, listOf("9"), 7, true))
        assertNull(controller("secret").beginSshBossExport(12, listOf("4"), 7, true))
        assertNull(controller("secret").beginSshBossExport(13, listOf("9"), 7, true))
        assertNull(controller("secret").beginSshBossExport(12, listOf("9"), 8, true))
        assertNull(controller("secret").beginSshBossExport(12, listOf("9"), 7, false))
        assertNotNull(controller("", plain = true).beginSshBossExport(12, listOf("9"), 7, true))
    }
}
