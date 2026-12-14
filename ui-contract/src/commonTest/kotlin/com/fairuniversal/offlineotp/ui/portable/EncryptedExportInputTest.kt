package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EncryptedExportInputTest {
    @Test fun backupPasswordsHaveNoVaultRekeyMinimumButAreBoundedAndWellFormed() {
        for ((password, confirmation, valid) in listOf(
            Triple("x", "x", true), Triple("", "", false), Triple("x", "different", false),
            Triple("x".repeat(1024), "x".repeat(1024), true),
            Triple("x".repeat(1025), "x".repeat(1025), false),
            Triple("x\uD800", "x\uD800", false), Triple("x", "x\uDC00", false)
        )) {
            assertEquals(valid, EncryptedExportInput.valid(password, confirmation))
            assertEquals(valid, EncryptedExportInput.validationError(password, confirmation) == null)
        }
        assertTrue(EncryptedExportInput.valid("x", "x"))
        assertFalse(PortableRekeyInput.validationError("old", "x", "x") == null)
    }

    @Test fun errorWordingUsesCatalogueWithoutCredentialEcho() {
        val words = VaultControllerStrings(backupPasswordMissing = "missing", backupPasswordMismatch = "mismatch",
            passwordBrokenCharacter = "broken", passwordTooLong = { "too-long" })
        assertEquals("missing", EncryptedExportInput.validationError("", "", words))
        assertEquals("mismatch", EncryptedExportInput.validationError("private", "different", words))
        assertEquals("broken", EncryptedExportInput.validationError("private\uD800", "private\uD800", words))
        assertEquals("too-long", EncryptedExportInput.validationError("x".repeat(1025), "x".repeat(1025), words))
        assertNull(EncryptedExportInput.validationError("private", "private", words))
    }
}
