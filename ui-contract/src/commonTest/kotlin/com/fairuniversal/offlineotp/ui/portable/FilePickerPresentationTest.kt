package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.ExportFileNames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class FilePickerPresentationTest {
    @Test fun everyOpenPurposeHasNoInventedSaveName() {
        val open = listOf(FilePickerPurpose.OPEN_THUNDERBIRD, FilePickerPurpose.OPEN_SSHBOSS,
            FilePickerPurpose.OPEN_SSHBOSS_KEY, FilePickerPurpose.OPEN_PREFERENCES,
            FilePickerPurpose.OPEN_EMAIL, FilePickerPurpose.OPEN_PASSWORDS,
            FilePickerPurpose.OPEN_QR_IMAGE, FilePickerPurpose.OPEN_ENCRYPTED_BACKUP)
        for (purpose in open) {
            val request = FilePickerPresentation.request(purpose)
            assertFalse(request.saving)
            assertNull(request.suggestedFilename)
            assertTrue(request.title.isNotBlank())
        }
    }

    @Test fun fixedNamesComeFromSharedFormatTableAndNeverFromStoredPaths() {
        val names = mapOf(FilePickerPurpose.EXPORT_ARCHIVE to "password-archive.bin",
            FilePickerPurpose.EXPORT_PASSWORDS to ExportFileNames.BROWSER_PASSWORDS,
            FilePickerPurpose.EXPORT_EMAIL to ExportFileNames.FAIR_EMAIL_ACCOUNTS,
            FilePickerPurpose.EXPORT_THUNDERBIRD to ExportFileNames.THUNDERBIRD_CREDENTIALS,
            FilePickerPurpose.EXPORT_PREFERENCES to ExportFileNames.PREFERENCES)
        for ((purpose, filename) in names) {
            val request = FilePickerPresentation.request(purpose, "ignored-native-name")
            assertTrue(request.saving)
            assertEquals(filename, request.suggestedFilename)
        }
    }

    @Test fun datedNamesRequireClockFormatCapabilityAndWordingCanBeTranslated() {
        for (purpose in listOf(FilePickerPurpose.EXPORT_SSHBOSS, FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP)) {
            assertFailsWith<IllegalArgumentException> { FilePickerPresentation.request(purpose) }
            assertEquals("generated", FilePickerPresentation.request(purpose, "generated").suggestedFilename)
        }
        val translated = FilePickerStrings(openPreferences = "translated-open", preferences = "translated-save")
        assertEquals("translated-open", FilePickerPresentation.request(FilePickerPurpose.OPEN_PREFERENCES, words = translated).title)
        assertEquals("translated-save", FilePickerPresentation.request(FilePickerPurpose.EXPORT_PREFERENCES, words = translated).title)
    }
}
