package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.ExportFileNames

enum class FilePickerPurpose {
    EXPORT_ARCHIVE, EXPORT_PASSWORDS, EXPORT_EMAIL, EXPORT_THUNDERBIRD,
    OPEN_THUNDERBIRD, OPEN_SSHBOSS, OPEN_SSHBOSS_KEY, OPEN_PREFERENCES,
    OPEN_EMAIL, OPEN_PASSWORDS, OPEN_QR_IMAGE, OPEN_ENCRYPTED_BACKUP,
    EXPORT_SSHBOSS, EXPORT_PREFERENCES, EXPORT_ENCRYPTED_BACKUP
}

/** App-owned wording and save/open intent. The OS picker is a capability, not another app form.
 * Timestamped format names come from the native format/clock adapter, not a second UI default.
 */
class FilePickerRequest(val title: String, val saving: Boolean, val suggestedFilename: String?)
object FilePickerPresentation {
    fun failure(purpose: FilePickerPurpose, words: FilePickerFailureStrings = FilePickerFailureStrings()): String = when (purpose) {
        FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP, FilePickerPurpose.EXPORT_SSHBOSS -> words.backupDestination
        FilePickerPurpose.OPEN_ENCRYPTED_BACKUP -> words.backupSource
        FilePickerPurpose.OPEN_PASSWORDS -> words.passwordsSource
        FilePickerPurpose.OPEN_EMAIL -> words.emailSource
        FilePickerPurpose.OPEN_THUNDERBIRD -> words.thunderbirdSource
        FilePickerPurpose.OPEN_SSHBOSS -> words.sshBossSource
        FilePickerPurpose.OPEN_SSHBOSS_KEY -> words.sshBossKey
        FilePickerPurpose.OPEN_PREFERENCES -> words.preferencesSource
        FilePickerPurpose.OPEN_QR_IMAGE -> words.qrImage
        FilePickerPurpose.EXPORT_PASSWORDS, FilePickerPurpose.EXPORT_ARCHIVE -> words.passwordsDestination
        FilePickerPurpose.EXPORT_EMAIL -> words.emailDestination
        FilePickerPurpose.EXPORT_THUNDERBIRD -> words.thunderbirdDestination
        FilePickerPurpose.EXPORT_PREFERENCES -> words.preferencesDestination
    }
    fun request(purpose: FilePickerPurpose, generatedFilename: String? = null,
                words: FilePickerStrings = FilePickerStrings()): FilePickerRequest = when (purpose) {
        FilePickerPurpose.EXPORT_ARCHIVE -> FilePickerRequest(words.archive, true, "password-archive.bin")
        FilePickerPurpose.EXPORT_PASSWORDS -> FilePickerRequest(words.passwords, true, ExportFileNames.BROWSER_PASSWORDS)
        FilePickerPurpose.EXPORT_EMAIL -> FilePickerRequest(words.email, true, ExportFileNames.FAIR_EMAIL_ACCOUNTS)
        FilePickerPurpose.EXPORT_THUNDERBIRD -> FilePickerRequest(words.thunderbird, true, ExportFileNames.THUNDERBIRD_CREDENTIALS)
        FilePickerPurpose.EXPORT_PREFERENCES -> FilePickerRequest(words.preferences, true, ExportFileNames.PREFERENCES)
        FilePickerPurpose.EXPORT_SSHBOSS -> FilePickerRequest(words.sshBoss, true, requireNotNull(generatedFilename))
        FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP -> FilePickerRequest(words.encryptedBackup, true, requireNotNull(generatedFilename))
        FilePickerPurpose.OPEN_THUNDERBIRD -> FilePickerRequest(words.openThunderbird, false, null)
        FilePickerPurpose.OPEN_SSHBOSS -> FilePickerRequest(words.openSshBoss, false, null)
        FilePickerPurpose.OPEN_SSHBOSS_KEY -> FilePickerRequest(words.openSshBossKey, false, null)
        FilePickerPurpose.OPEN_PREFERENCES -> FilePickerRequest(words.openPreferences, false, null)
        FilePickerPurpose.OPEN_EMAIL -> FilePickerRequest(words.openEmail, false, null)
        FilePickerPurpose.OPEN_PASSWORDS -> FilePickerRequest(words.openPasswords, false, null)
        FilePickerPurpose.OPEN_QR_IMAGE -> FilePickerRequest(words.openQrImage, false, null)
        FilePickerPurpose.OPEN_ENCRYPTED_BACKUP -> FilePickerRequest(words.openEncryptedBackup, false, null)
    }
}
