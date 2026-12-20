package com.fairuniversal.offlineotp.ui.vault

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
        onImportUri = { calls.add("uri") }, onImportPasswords = { calls.add("passwords") },
        onImportEmail = { calls.add("email") }, onImportThunderbird = { calls.add("thunderbird") }, onImportSshBoss = { calls.add("sshboss") },
        onImportPreferences = { calls.add("preferences-import") }, onExportPreferences = { calls.add("preferences") }, onExportSshBoss = { calls.add("sshboss-export") }, onExportEncrypted = { calls.add("export") }, onRestoreEncrypted = { calls.add("restore") },
        onConfigureLayout = { calls.add("layout") }, onConfigureSearchFields = { calls.add("search-fields") },
        onToggleHideIssuer = { calls.add("hide-issuer") }, onConfigureAutoLock = { calls.add("lock") },
        onAutomaticBackup = { calls.add("automatic-backup") },
        onToggleBackupTimestamp = { calls.add("backup-timestamp") }, onConfigureAppearance = { calls.add("appearance") }, onConfigureLanguage = { calls.add("language") }, onOpenSettings = { calls.add("settings") },
            onOpenBackups = { calls.add("backups") },
            onOpenAbout = { calls.add("about") })

    @Test fun unavailableToolsAndEmptyGroupsAreAbsent() {
        assertTrue(VaultTool.available(VaultActions()).isEmpty())
        assertTrue(VaultTool.available(VaultActions(onAddEntry = {})).isEmpty())
        val tools = VaultTool.available(VaultActions(onImportUri = {}, onConfigureAutoLock = {}))
        assertEquals(listOf(VaultTool.IMPORT_URI, VaultTool.AUTO_LOCK), tools)
        assertEquals(listOf(VaultTool.Group.IMPORT, VaultTool.Group.SETTINGS), tools.map { it.group })
    }
    @Test fun everyToolRoutesOnceInStableGroupedOrderWithoutInvokingAdd() {
        val calls = ArrayList<String>()
        val actions = actions(calls)
        val tools = VaultTool.available(actions)
        assertEquals(VaultTool.values().toList(), tools)
        tools.forEach { it.invoke(actions) }
        assertEquals(listOf("backups", "uri", "passwords", "email", "thunderbird", "sshboss", "automatic-backup", "archive-export", "password-export", "email-export", "thunderbird-export", "export", "restore", "sshboss-export", "hardware-enroll", "hardware-remove", "hardware-copy", "hardware", "storage", "rekey", "layout", "search-fields", "hide-issuer", "lock", "backup-timestamp", "preferences", "preferences-import", "appearance", "language", "settings", "about"), calls)
        assertTrue(tools.all { it.label(VaultStrings.English).isNotBlank() })
    }
    @Test fun storedToolIdsDoNotRetainCallbacksAndRespectTerminalGuards() {
        val old = ArrayList<String>(); val current = ArrayList<String>(); var active = true
        val ids = VaultTool.available(actions(old))
        val guarded = actions(current).guarded { active }
        ids.forEach { it.invoke(guarded) }
        assertEquals(31, current.size); assertTrue(old.isEmpty())
        active = false
        ids.forEach { it.invoke(guarded) }
        assertEquals(31, current.size)
        ids.forEach { it.invoke(VaultActions()) }
    }
    @Test fun labelsUseHostSuppliedStrings() {
        val strings = VaultStrings(tools = "Menu", importUri = "URI", cardLayout = "Layout")
        assertEquals("URI", VaultTool.IMPORT_URI.label(strings))
        assertEquals("Layout", VaultTool.CARD_LAYOUT.label(strings))
    }
}
