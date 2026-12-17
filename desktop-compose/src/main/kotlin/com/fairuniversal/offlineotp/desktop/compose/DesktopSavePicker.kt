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

    private fun pick(owner: Window, request: FilePickerRequest): File? =
        pick(owner, request, initialFolder = null, directoryMode = false)

    private fun pick(
        owner: Window,
        request: FilePickerRequest,
        initialFolder: File?,
        directoryMode: Boolean
    ): File? {
        val parent = Dialog(owner)
        var picker: FileDialog? = null
        try {
            val native = FileDialog(parent, request.title, if (request.saving) FileDialog.SAVE else FileDialog.LOAD)
            picker = native
            request.suggestedFilename?.let { native.file = it }
            if (initialFolder != null && initialFolder.isDirectory) native.directory = initialFolder.absolutePath
            native.isVisible = true
            val directory = native.directory ?: return null
            val name = native.file
            if (directoryMode) {
                val chosen = if (name.isNullOrEmpty()) File(directory) else File(directory, name)
                return if (chosen.isDirectory) chosen else chosen.parentFile
            }
            if (name.isNullOrEmpty()) return null
            return File(directory, name)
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

    /** The encrypted-backup file a remembered destination folder implies, without asking again. */
    fun encryptedBackupFile(folder: File, appendTimestamp: Boolean = true): File =
        File(folder, BackupFileNames.encrypted(Date(), appendTimestamp))

    /**
     * Asks for an existing directory (the automatic-backup destination), or null when canceled.
     * AWT has no directory mode, so the load dialog stands in: picking a folder yields that
     * folder, picking a file inside one yields its parent — both name the destination folder.
     */
    fun chooseFolder(owner: Window, initialFolder: File?): File? =
        pick(owner, FilePickerRequest("Choose backup folder", saving = false, suggestedFilename = null),
            initialFolder = initialFolder, directoryMode = true)
}
