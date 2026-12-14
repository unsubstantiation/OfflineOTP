package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.Utilities.BackupFileNames
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.ui.portable.FilePickerPresentation
import com.fairuniversal.offlineotp.ui.portable.FilePickerPurpose
import com.fairuniversal.offlineotp.ui.portable.FilePickerRequest
import java.awt.Dialog
import java.awt.FileDialog
import java.awt.Window
import java.io.File
import java.util.Date

/** Native platform picker only. Common presentation owns wording, intent and fixed names.
 * Native writers still refuse existing files; OS save confirmation never authorizes overwriting.
 */
internal object DesktopSavePicker {
    private fun pick(owner: Window, purpose: FilePickerPurpose, generatedFilename: String? = null): File? =
        pick(owner, FilePickerPresentation.request(purpose, generatedFilename))

    private fun pick(owner: Window, request: FilePickerRequest): File? {
        val parent = Dialog(owner)
        var picker: FileDialog? = null
        try {
            val native = FileDialog(parent, request.title, if (request.saving) FileDialog.SAVE else FileDialog.LOAD)
            picker = native
            request.suggestedFilename?.let { native.file = it }
            native.isVisible = true
            val name = native.file ?: return null
            return File(native.directory, name)
        } finally { picker?.dispose(); parent.dispose() }
    }

    fun archiveExport(owner: Window): File? = pick(owner, FilePickerPurpose.EXPORT_ARCHIVE)
    fun passwordExport(owner: Window): File? = pick(owner, FilePickerPurpose.EXPORT_PASSWORDS)
    fun emailExport(owner: Window): File? = pick(owner, FilePickerPurpose.EXPORT_EMAIL)
    fun openThunderbirdCsv(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_THUNDERBIRD)
    fun thunderbirdExport(owner: Window): File? = pick(owner, FilePickerPurpose.EXPORT_THUNDERBIRD)
    fun openSshBossBackup(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_SSHBOSS)
    fun openSshBossKey(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_SSHBOSS_KEY)
    fun openPreferences(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_PREFERENCES)
    fun openEmailBackup(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_EMAIL)
    fun openPasswordFile(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_PASSWORDS)
    fun openQrImage(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_QR_IMAGE)
    fun openEncryptedBackup(owner: Window): File? = pick(owner, FilePickerPurpose.OPEN_ENCRYPTED_BACKUP)
    fun sshBossExport(owner: Window): File? = pick(owner, FilePickerPurpose.EXPORT_SSHBOSS, SshBossCredentials.exportFilename())
    fun preferencesExport(owner: Window): File? = pick(owner, FilePickerPurpose.EXPORT_PREFERENCES)
    fun encryptedBackup(owner: Window, appendTimestamp: Boolean = true): File? =
        pick(owner, FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP, BackupFileNames.encrypted(Date(), appendTimestamp))
}
