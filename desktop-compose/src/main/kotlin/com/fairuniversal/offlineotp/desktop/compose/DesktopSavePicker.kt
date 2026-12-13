package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.Utilities.BackupFileNames
import com.fairuniversal.offlineotp.domain.ExportFileNames
import java.awt.Dialog
import java.awt.FileDialog
import java.awt.Window
import java.io.File
import java.util.Date

/** Native platform picker, not a Swing widget. The encrypted writer refuses existing files. */
internal object DesktopSavePicker {
    fun archiveExport(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Export plaintext password archive", FileDialog.SAVE)
        return try {
            picker.file = "password-archive.bin"
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun passwordExport(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Export plaintext browser passwords", FileDialog.SAVE)
        return try {
            picker.file = ExportFileNames.BROWSER_PASSWORDS
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun emailExport(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Export plaintext FairEmail accounts", FileDialog.SAVE)
        return try {
            picker.file = ExportFileNames.FAIR_EMAIL_ACCOUNTS
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openThunderbirdCsv(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Open Thunderbird CSV export", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun thunderbirdExport(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Export plaintext Thunderbird CSV", FileDialog.SAVE)
        return try {
            picker.file = ExportFileNames.THUNDERBIRD_CREDENTIALS
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openSshBossBackup(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Open SSHBoss vault, backup or sessions file", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openSshBossKey(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Select SSHBoss sessions.key", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openPreferences(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Import desktop preferences", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openEmailBackup(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Open FairEmail backup", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openPasswordFile(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Open browser password export", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openQrImage(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Open QR image", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun openEncryptedBackup(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Open encrypted backup", FileDialog.LOAD)
        return try {
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }

    fun sshBossExport(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Export SSHBoss Key/Sessions (choose a new filename)", FileDialog.SAVE)
        return try {
            picker.file = com.fairuniversal.offlineotp.Utilities.SshBossCredentials.exportFilename()
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }
    fun preferencesExport(owner: Window): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Export portable preferences (choose a new filename)", FileDialog.SAVE)
        return try {
            picker.file = ExportFileNames.PREFERENCES
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }
    fun encryptedBackup(owner: Window, appendTimestamp: Boolean = true): File? {
        val parent = Dialog(owner)
        val picker = FileDialog(parent, "Save encrypted backup (choose a new filename)", FileDialog.SAVE)
        return try {
            picker.file = BackupFileNames.encrypted(Date(), appendTimestamp)
            picker.isVisible = true
            val name = picker.file ?: return null
            File(picker.directory, name)
        } finally { picker.dispose(); parent.dispose() }
    }
}
