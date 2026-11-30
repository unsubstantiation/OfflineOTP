package com.fairuniversal.offlineotp.ui.portable

/** Nonsecret settings/capability snapshot. No platform model, credential or filesystem handle. */
class VaultSettingsSnapshot(
    val biometricAvailable: Boolean,
    val biometricEnabled: Boolean,
    val biometricTitle: String,
    val inactivitySeconds: Long,
    val cardLayout: String,
    val searchFields: List<String>,
    val hideIssuer: Boolean,
    val entryCount: Int,
    val folderPath: String,
    val hardwareUnlockAvailable: Boolean,
    val message: String
)

/** Shared menu definitions and capability projection, not a platform menu adapter. */
class VaultSettingsSurfaces {
    fun settings(state: VaultSettingsSnapshot): PortableSurfaceState {
        val quick = if (state.biometricAvailable) listOf(PortableRow("biometric",
            if (state.biometricEnabled) "Disable quick unlock" else "Enable quick unlock",
            detail = "Unlock with ${state.biometricTitle} on this device.")) else emptyList()
        val seconds = state.inactivitySeconds
        val timeout = when {
            seconds <= 0 -> "Disabled"
            seconds == 60L -> "Currently 1 minute"
            seconds % 60 == 0L -> "Currently ${seconds / 60} minutes"
            else -> "Currently $seconds seconds"
        }
        val search = listOf("LABEL" to "Account", "ISSUER" to "Issuer", "TAGS" to "Tags")
            .filter { it.first in state.searchFields }.joinToString(", ") { it.second }
        val layout = state.cardLayout.lowercase().replaceFirstChar { it.uppercase() }
        return PortableSurfaceState("settings", "Settings", listOf(
            PortableSection("Quick unlock", quick),
            PortableSection("Security", listOf(
                PortableRow("autoLock", "Auto-lock after inactivity", detail = timeout),
                PortableRow("passwordChange", "Change vault password"))),
            PortableSection("Vault", listOf(
                PortableRow("cardLayout", "Card layout", detail = "Currently $layout"),
                PortableRow("searchIncludes", "Search fields", detail = search),
                PortableRow("hideIssuer", if (state.hideIssuer) "Show issuer while concealed" else "Hide issuer while concealed",
                    detail = if (state.hideIssuer) "Hidden until revealed" else "Shown while concealed"),
                PortableRow("info", "Entries", value = state.entryCount.toString(), kind = PortableRow.KIND_INFO),
                PortableRow("info2", state.folderPath, kind = PortableRow.KIND_INFO),
                PortableRow("storageLocation", "Storage location…"))),
            PortableSection("Hardware", listOf(
                PortableRow("hardwareOath", "Security-key OATH accounts…", detail = "NFC / USB-C OATH read and explicit calculation; compatible keys only"),
                PortableRow("hardwareSeedCopy", "Copy vault OTP account to security key…"),
                PortableRow("hardwareEnroll", "Enroll / replace hardware vault unlock…"),
                PortableRow("hardwareRemove", "Remove local hardware unlock…", enabled = state.hardwareUnlockAvailable))),
            PortableSection("Preferences", listOf(PortableRow("prefsExport", "Export preferences…"), PortableRow("prefsImport", "Import preferences…"))),
            PortableSection("About", listOf(PortableRow("about", "About OfflineOTP")))
        ), confirmLabel = "Done", dismissLabel = "Close", showConfirm = false, message = state.message)
    }

    fun backups(appendDateTime: Boolean, message: String): PortableSurfaceState = PortableSurfaceState(
        "backups", "Backups and links", listOf(
            PortableSection("Encrypted backup", listOf(
                PortableRow("backupExport", "Export encrypted backup…", detail = "Argon2id + AES-256-GCM"),
                PortableRow("backupImport", "Import encrypted backup…"),
                PortableRow("automaticBackup", "Automatic encrypted backups…", detail = "Foreground unlocked-session scheduling, separate password and retention"),
                PortableRow("backupTimestamp", "Timestamp backup filenames: ${if (appendDateTime) "On" else "Off"}",
                    detail = if (appendDateTime) "Appends YYYY-MM-DD_HH-mm-ss to exported backup filenames"
                        else "Uses fixed otp_accounts.json.aes filename"))),
            PortableSection("Other formats", listOf(
                PortableRow("csvExport", "Export passwords as browser CSV…"),
                PortableRow("archiveExport", "Export password archive…"),
                PortableRow("importPasswordsCsv", "Import browser passwords…"),
                PortableRow("uriImport", "Import an otpauth:// link…"),
                PortableRow("qrCamera", "Scan an otpauth:// QR code…"),
                PortableRow("qrImageFromTools", "Import QR image…"))),
            PortableSection("Email clients", listOf(
                PortableRow("fairEmailExport", "Export FairEmail backup…"), PortableRow("fairEmailImport", "Import FairEmail backup…"),
                PortableRow("thunderbirdExport", "Export Thunderbird CSV…"), PortableRow("thunderbirdImport", "Import Thunderbird CSV…"))),
            PortableSection("OfflineOTP links", listOf(
                PortableRow("linScpExport", "Export to LinSCP vault…"), PortableRow("linScpImport", "Import from LinSCP vault…")))
        ), confirmLabel = "Done", dismissLabel = "Close", showConfirm = false, message = message
    )

    fun toolGroups(state: VaultSettingsSnapshot, appendDateTime: Boolean): List<PortableToolGroup> =
        (backups(appendDateTime, state.message).sections + settings(state).sections)
            .filter { it.rows.isNotEmpty() }.map { section ->
                PortableToolGroup(section.title, section.rows.map { row ->
                    PortableToolItem(key = row.key, label = row.title, detail = row.detail, value = row.value,
                        enabled = row.enabled, interactive = row.kind != PortableRow.KIND_INFO)
                })
            }
}
