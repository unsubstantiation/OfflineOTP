package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.VaultSettingsSnapshot
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsSurfaces
import com.fairuniversal.offlineotp.ui.portable.VaultToolHeadings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultToolsTest {
    private fun actions(calls: MutableList<String>) = VaultActions(
        onEnrollHardwareUnlock = { calls.add("hardware-enroll") },
        onRemoveHardwareUnlock = { calls.add("hardware-remove") },
        onHardwareCopy = { calls.add("hardware-copy") },
        onHardwareOath = { calls.add("hardware") },
        onStorageLocation = { calls.add("storage") },
        onChangePassword = { calls.add("rekey") },
        onExportArchives = { calls.add("archive-export") },
        onExportPasswords = { calls.add("password-export") },
        onExportEmail = { calls.add("email-export") },
        onExportThunderbird = { calls.add("thunderbird-export") },
        onAddEntry = { calls.add("add") },
        onImportUri = { calls.add("uri") }, onScanQr = { calls.add("scan-qr") }, onImportQrImage = { calls.add("qr-image") }, onImportPasswords = { calls.add("passwords") },
        onImportEmail = { calls.add("email") }, onImportThunderbird = { calls.add("thunderbird") }, onImportSshBoss = { calls.add("sshboss") },
        onImportPreferences = { calls.add("preferences-import") }, onExportPreferences = { calls.add("preferences") }, onExportSshBoss = { calls.add("sshboss-export") }, onExportEncrypted = { calls.add("export") }, onRestoreEncrypted = { calls.add("restore") },
        onConfigureLayout = { calls.add("layout") }, onConfigureSearchFields = { calls.add("search-fields") },
        onToggleHideIssuer = { calls.add("hide-issuer") }, onQuickUnlock = { calls.add("quick-unlock") }, onConfigureAutoLock = { calls.add("lock") },
        onAutomaticBackup = { calls.add("automatic-backup") },
        onToggleBackupTimestamp = { calls.add("backup-timestamp") }, onConfigureAppearance = { calls.add("appearance") }, onConfigureLanguage = { calls.add("language") }, onOpenSettings = { calls.add("settings") },
            onOpenBackups = { calls.add("backups") },
            onOpenAbout = { calls.add("about") })

    @Test fun unwiredCallbacksBecomeUnavailablePageKeys() {
        // Availability is snapshot state now (DV-09/C4): a tool whose callback a host did not
        // wire is stated by its page key, and the shared projection keeps it out of the menu.
        assertEquals(VaultTool.values().map { it.pageKey() }.toSet(), VaultTool.unavailablePageKeys(VaultActions()))
        assertTrue(VaultTool.unavailablePageKeys(VaultActions(onAddEntry = {})).contains("settings"))
        val partial = VaultTool.unavailablePageKeys(VaultActions(onOpenSettings = {}, onConfigureAutoLock = {}))
        assertTrue(!partial.contains("settings"))
        assertTrue(!partial.contains("autoLock"))
        assertTrue(partial.contains("backups"))
        assertTrue(partial.contains("about"))
        assertEquals("settings", VaultTool.SETTINGS.pageKey())
    }
    @Test fun everyToolRoutesOnceInStableGroupedOrderWithoutInvokingAdd() {
        val calls = ArrayList<String>()
        val actions = actions(calls)
        val tools = VaultTool.values().toList()
        tools.forEach { it.invoke(actions) }
        assertEquals(listOf("backups", "scan-qr", "qr-image", "passwords", "email", "thunderbird", "sshboss", "automatic-backup", "archive-export", "password-export", "email-export", "thunderbird-export", "export", "restore", "sshboss-export", "hardware-enroll", "hardware-remove", "hardware-copy", "hardware", "storage", "rekey", "layout", "search-fields", "hide-issuer", "quick-unlock", "lock", "backup-timestamp", "preferences", "preferences-import", "appearance", "language", "settings", "about"), calls)
    }
    @Test fun storedToolIdsDoNotRetainCallbacksAndRespectTerminalGuards() {
        val old = ArrayList<String>(); val current = ArrayList<String>(); var active = true
        val ids = VaultTool.values().toList()
        val guarded = actions(current).guarded { active }
        ids.forEach { it.invoke(guarded) }
        assertEquals(33, current.size); assertTrue(old.isEmpty())
        active = false
        ids.forEach { it.invoke(guarded) }
        assertEquals(33, current.size)
        ids.forEach { it.invoke(VaultActions()) }
    }
    @Test fun menuProjectionMatchesThePortableSurfacesForEquivalentSnapshots() {
        // DV-08/DV-09/C4 parity: the JVM menu is the portable surfaces' projection. For an
        // equivalent snapshot the keys, order, groups and labels are the projection's, and an
        // unwired callback (stated as its page key) is exactly what leaves the menu. The
        // otpauth:// link is no longer a tools-bar row: it is a backups-page surface only.
        val partial = VaultActions(onOpenSettings = {}, onOpenBackups = {}, onAutomaticBackup = {})
        val snapshot = VaultSettingsSnapshot(
            biometricAvailable = false, biometricEnabled = false, biometricTitle = "", inactivitySeconds = 60,
            cardLayout = "DEFAULT", searchFields = listOf("LABEL"), hideIssuer = false, entryCount = 3,
            folderPath = "", hardwareUnlockAvailable = true, message = "", themeMode = "system",
            revealTimeoutSeconds = 0,
            unavailable = VaultTool.unavailablePageKeys(partial) + setOf("qrCamera", "qrImageFromTools", "biometricUnlock")
        )
        val groups = VaultSettingsSurfaces().toolGroups(snapshot, false)
        val menuKeys = groups.flatMap { it.items }.map { it.key }
        // Only the wired tools stay; the unwired ones are stated unavailable and leave the menu,
        // and the otpauth:// link is not a tools row at all.
        assertTrue("expected settings/backups/automaticBackup in $menuKeys",
                   menuKeys.containsAll(listOf("settings", "backups", "automaticBackup")))
        assertTrue("the otpauth:// link is not a tools-bar row", !menuKeys.contains("uriImport"))
        assertTrue(groups.flatMap { it.items }.all { it.label.isNotBlank() })

        // With every callback wired the menu carries the portable catalogue's own words — the
        // one English default per item, timestamp state included.
        val calls = ArrayList<String>()
        val full = VaultSettingsSnapshot(
            biometricAvailable = false, biometricEnabled = false, biometricTitle = "", inactivitySeconds = 60,
            cardLayout = "DEFAULT", searchFields = listOf("LABEL"), hideIssuer = false, entryCount = 3,
            folderPath = "", hardwareUnlockAvailable = true, message = "", themeMode = "system",
            revealTimeoutSeconds = 0,
            unavailable = setOf("qrCamera", "qrImageFromTools", "biometricUnlock")
        )
        val items = VaultSettingsSurfaces().toolGroups(full, true).flatMap { it.items }.associateBy { it.key }
        assertEquals(VaultSettingsStrings().csvExport, "Export passwords as browser CSV…")
        assertEquals(VaultSettingsStrings().csvExport, items.getValue("csvExport").label)
        assertEquals(VaultSettingsStrings().timestampLabel(true), items.getValue("backupTimestamp").label)
        // Every tool key is in the menu except the three this snapshot states as unavailable:
        // the QR imports and quick unlock leave it exactly as an unwired callback does.
        assertEquals(VaultTool.values().map { it.pageKey() }.toSet() + setOf("backups") -
            setOf("qrCamera", "qrImageFromTools", "biometricUnlock"), items.keys)
        assertTrue(VaultTool.unavailablePageKeys(actions(calls)).isEmpty())
    }
}
