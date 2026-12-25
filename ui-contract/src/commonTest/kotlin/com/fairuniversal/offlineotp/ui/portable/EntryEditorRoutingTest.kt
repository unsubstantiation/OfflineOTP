package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.ui.vault.EntryCreationMode
import kotlin.test.*

class EntryEditorRoutingTest {
    @Test fun allEditFlagCombinationsChooseOneFormWithEmailPrecedence() {
        for (email in listOf(false, true)) for (password in listOf(false, true))
            for (settings in listOf(false, true)) for (credentials in listOf(false, true)) {
                val result = EntryEditorRouting.edit(email, password, settings, credentials)
                val expected = if (email) {
                    if (settings) EntryEditKind.EMAIL_CONNECTIONS
                    else if (credentials) EntryEditKind.EMAIL_CREDENTIALS
                    else EntryEditKind.EMAIL_ACCOUNT
                } else if (password) EntryEditKind.PASSWORD else EntryEditKind.MANUAL
                assertEquals(expected, result)
            }
    }

    @Test fun modeSwitchActionsReuseGlobalCreationDefaults() {
        for ((action, category) in mapOf("switchToManualEditor" to "OTP",
            "switchToPasswordEditor" to "PASSWORDS", "switchToEmailEditor" to "EMAILS")) {
            assertEquals(EntryEditorRouting.creation(category), EntryEditorRouting.creationAction(action))
        }
        assertNull(EntryEditorRouting.creationAction("unknown"))
        assertNull(EntryEditorRouting.creationAction("edit"))
    }

    @Test fun globalAddIsQrFirstOnlyForOtpAccounts() {
        for (category in listOf("OTP", "", "unknown", "Passwords", "translated-label"))
            assertTrue(EntryEditorRouting.qrImportForAdd(category), category)
        for (category in listOf("PASSWORDS", "EMAILS", "NOTES", "SSH_KEYS"))
            assertFalse(EntryEditorRouting.qrImportForAdd(category), category)
    }

    @Test fun creationUsesStableCategoriesAndNeverLocalizedText() {
        val cases = mapOf(
            "PASSWORDS" to EntryCreationDefaults(EntryCreationMode.PASSWORD, "TOTP"),
            "EMAILS" to EntryCreationDefaults(EntryCreationMode.EMAIL, "TOTP"),
            "NOTES" to EntryCreationDefaults(EntryCreationMode.MANUAL, "NOTE"),
            "SSH_KEYS" to EntryCreationDefaults(EntryCreationMode.MANUAL, "SSH_KEY")
        )
        for ((category, defaults) in cases) assertEquals(defaults, EntryEditorRouting.creation(category))
        for (category in listOf("OTP", "", "unknown", "Passwords", "translated-label"))
            assertEquals(EntryCreationDefaults(EntryCreationMode.MANUAL, "TOTP"), EntryEditorRouting.creation(category))
    }
}
