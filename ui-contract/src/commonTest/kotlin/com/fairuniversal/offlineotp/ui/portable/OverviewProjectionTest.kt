package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class OverviewProjectionTest {
    private fun settings(auth: Boolean = true, enc: Boolean = true, password: Boolean = true,
                         automatic: Boolean = true, theme: String = "auto", special: Boolean = true,
                         biometric: Boolean = true) =
        SettingsOverviewSnapshot(auth, enc, password, automatic, theme, special, "duration-localized", 23,
            "card-layout", "search-localized", biometricEnabled = biometric)

    private fun orderedKeys(body: VaultPageBody): List<String> = body.sections.flatMap { section ->
        body.rows().filter { it.section == section }.map { it.key }
    }

    @Test fun expandedSettingsUsesCatalogueOrderSectionsAndExhaustiveLocalizedWords() {
        val words = mutableSetOf<SettingsOverviewWord>()
        val groups = SettingsOverviewProjection.groups(settings(), "en") { words.add(it); "localized:$it" }
        assertEquals(SettingsOverviewWord.entries.toSet(), words)
        assertEquals(orderedKeys(VaultPageBody.SETTINGS_ANDROID), groups.flatMap { it.items }.map { it.key })
        assertEquals(VaultPageBody.SETTINGS_ANDROID.sections.map { PortablePageChrome.sectionTitle(it, "en") }, groups.map { it.title })
        val rows = groups.flatMap { it.items }.associateBy { it.key }
        assertEquals("duration-localized", rows["autoLock"]?.value)
        assertEquals("23 s", rows["revealTimeout"]?.value)
        assertEquals("card-layout", rows["cardLayout"]?.value)
        assertEquals("search-localized", rows["searchIncludes"]?.value)
        assertEquals("localized:COPY", rows["hardwareSeedCopy"]?.label)
    }

    @Test fun expandedSettingsAdmissionMatrixKeepsCapabilitiesIndependent() {
        for (auth in listOf(false, true)) for (enc in listOf(false, true))
            for (password in listOf(false, true)) for (automatic in listOf(false, true))
                for (theme in listOf("auto", "dark", "light", "unknown")) for (special in listOf(false, true)) {
                    val rows = SettingsOverviewProjection.groups(settings(auth, enc, password, automatic, theme, special), null) { it.name }
                        .flatMap { it.items }.associateBy { it.key }
                    assertEquals(auth, "autoLock" in rows)
                    assertEquals(enc && password, rows["biometricUnlock"]?.enabled)
                    assertEquals(automatic, rows["themeMode"]?.enabled)
                    assertEquals(automatic && theme == "auto", rows["blackAuto"]?.enabled)
                    assertEquals(!automatic || theme != "auto", rows["theme"]?.enabled)
                    assertEquals(special, rows["resetKeyStore"]?.enabled)
                    assertEquals(orderedKeys(VaultPageBody.SETTINGS_ANDROID).filter { auth || it != "autoLock" }, rows.keys.toList())
                }
    }

    @Test fun biometricEnrollmentIsNotASettingsActionButEnrolledUsersCanRevokeIt() {
        val without = SettingsOverviewProjection.groups(settings(biometric = false), "en") { it.name }
        assertFalse(without.flatMap { it.items }.any { it.key == "biometricUnlock" })
        val with = SettingsOverviewProjection.groups(settings(biometric = true), "en") { it.name }
        assertTrue(with.flatMap { it.items }.any { it.key == "biometricUnlock" && it.enabled })
    }

    @Test fun expandedBackupUsesRealToolsCatalogueAndAllFourSections() {
        val body = VaultPageBody.BACKUPS_ANDROID
        val handedOff = body.rows().map { it.key }.toSet()
        val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(true, true, true, handedOff), "en") { "localized:$it" }
        assertEquals(4, groups.size)
        assertEquals(orderedKeys(body), groups.flatMap { it.items }.map { it.key })
        assertEquals(body.sections.map { PortablePageChrome.sectionTitle(it, "en") }, groups.map { it.title })
        for (item in groups.flatMap { it.items }) {
            assertEquals("localized:${item.key}", item.label)
            assertTrue(item.enabled)
        }
    }

    @Test fun expandedBackupReadinessAndEncryptedCapabilitiesCannotBeBypassedByHandoff() {
        val all = VaultPageBody.BACKUPS_ANDROID.rows().map { it.key }.toSet()
        for (ready in listOf(false, true)) for (export in listOf(false, true))
            for (restore in listOf(false, true)) for (handoff in listOf(emptySet(), all)) {
                val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(ready, export, restore, handoff), null) { it }
                val rows = groups.flatMap { it.items }
                assertEquals(orderedKeys(VaultPageBody.BACKUPS_ANDROID), rows.map { it.key })
                for (item in rows) {
                    val supported = when (item.key) {
                        "EXPORT_ENCRYPTED" -> export
                        "RESTORE_ENCRYPTED" -> restore
                        else -> item.key in handoff
                    }
                    assertEquals(ready && supported, item.enabled)
                }
            }
    }

    @Test fun expandedBackupCapabilitiesAreSnapshottedAndUnknownKeysNeverCreateRows() {
        val input = mutableSetOf("IMPORT_URI", "invented")
        val snapshot = BackupOverviewSnapshot(true, false, false, input)
        input.clear()
        val rows = BackupOverviewProjection.groups(snapshot, null) { it }.flatMap { it.items }
        assertTrue(rows.first { it.key == "IMPORT_URI" }.enabled)
        assertFalse(rows.any { it.key == "invented" })
        assertEquals(1, rows.count { it.enabled })
    }
}
