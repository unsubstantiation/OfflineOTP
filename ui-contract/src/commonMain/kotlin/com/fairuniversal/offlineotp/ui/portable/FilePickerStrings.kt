package com.fairuniversal.offlineotp.ui.portable

/** OS-picker titles and failure sentences; a host maps each to its own catalogue. */
class FilePickerStrings(
    val archive: String = "Export plaintext password archive",
    val passwords: String = "Export plaintext browser passwords",
    val email: String = "Export plaintext FairEmail accounts",
    val thunderbird: String = "Export plaintext Thunderbird CSV",
    val openThunderbird: String = "Open Thunderbird CSV export",
    val openSshBoss: String = "Open SSHBoss vault, backup or sessions file",
    val openSshBossKey: String = "Select SSHBoss sessions.key",
    val openPreferences: String = "Import portable preferences",
    val openEmail: String = "Open FairEmail backup",
    val openPasswords: String = "Open browser password export",
    val openQrImage: String = "Open QR image",
    val openEncryptedBackup: String = "Open encrypted backup",
    val sshBoss: String = "Export SSHBoss Key/Sessions (choose a new filename)",
    val preferences: String = "Export portable preferences (choose a new filename)",
    val encryptedBackup: String = "Save encrypted backup (choose a new filename)"
)

class FilePickerFailureStrings(
    val selectionFailed: String = "The selected file could not be used. No operation was retried.",
    val backupDestination: String = "The backup destination could not be selected.",
    val backupSource: String = "The backup source could not be selected.",
    val passwordsSource: String = "The password file could not be selected.",
    val emailSource: String = "The FairEmail backup could not be selected.",
    val thunderbirdSource: String = "The Thunderbird CSV file could not be selected.",
    val sshBossSource: String = "The SSHBoss file could not be selected.",
    val sshBossKey: String = "The session key file could not be selected.",
    val preferencesSource: String = "The preferences file could not be selected.",
    val qrImage: String = "The QR image could not be selected.",
    val passwordsDestination: String = "The password export destination could not be selected.",
    val emailDestination: String = "The email export destination could not be selected.",
    val thunderbirdDestination: String = "The Thunderbird export destination could not be selected.",
    val preferencesDestination: String = "The preferences destination could not be selected."
)
