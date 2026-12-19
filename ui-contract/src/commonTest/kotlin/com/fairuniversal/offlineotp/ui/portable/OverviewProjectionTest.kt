package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class OverviewProjectionTest {
    private fun settings(auth: Boolean = true, enc: Boolean = true, password: Boolean = true,
                         special: Boolean = true, biometric: Boolean = true,
                         appearance: String = "system", entries: Int = 23,
                         folder: String = "/vault") =
        SettingsOverviewSnapshot(auth, enc, password, special, "duration-localized", 23,
            "card-layout", "search-localized", biometricEnabled = biometric,
            appearanceValue = appearance, entryCount = entries, entryFolderPath = folder)

    private fun orderedKeys(body: VaultPageBody): List<String> = body.sections.flatMap { section ->
        body.rows().filter { it.section == section }.map { it.key }
    }

    @Test fun expandedSettingsUsesCatalogueOrderSectionsAndExhaustiveLocalizedWords() {
        val words = mutableSetOf<SettingsOverviewWord>()
        val groups = SettingsOverviewProjection.groups(settings(), "en") { words.add(it); "localized:$it" }
        assertEquals(SettingsOverviewWord.entries.toSet(), words)
        val drawn = groups.flatMap { it.items }.map { it.key }
        assertEquals(orderedKeys(VaultPageBody.SETTINGS), drawn)
        assertEquals(
            VaultPageBody.SETTINGS.sections
                .filter { section -> VaultPageBody.SETTINGS.rows().any { it.section == section && it.key in drawn } }
                .map { PortablePageChrome.sectionTitle(it, "en") },
            groups.map { it.title })
        val rows = groups.flatMap { it.items }.associateBy { it.key }
        assertEquals("duration-localized", rows["autoLock"]?.value)
        assertEquals("23 s", rows["revealTimeout"]?.value)
        assertEquals("card-layout", rows["cardLayout"]?.value)
        assertEquals("search-localized", rows["searchIncludes"]?.value)
        assertEquals("localized:COPY", rows["hardwareSeedCopy"]?.label)
    }

    @Test fun everySettingsRowIsDrawnAndEnablementIsTheSnapshotsFact() {
        // One row set on every build: no row ever disappears; what varies is enablement and values.
        val full = SettingsOverviewProjection.groups(settings(), null) { it.name }
            .flatMap { it.items }.map { it.key }
        assertEquals(orderedKeys(VaultPageBody.SETTINGS), full)
        for (auth in listOf(false, true)) for (enc in listOf(false, true))
            for (password in listOf(false, true)) for (special in listOf(false, true))
                for (biometric in listOf(false, true)) {
                    val rows = SettingsOverviewProjection.groups(
                        settings(auth, enc, password, special, biometric), null) { it.name }
                        .flatMap { it.items }.associateBy { it.key }
                    assertEquals(full, rows.keys.toList())
                    assertEquals(auth, rows["autoLock"]?.enabled)
                    assertEquals(enc && password && biometric, rows["biometricUnlock"]?.enabled)
                    assertEquals(special, rows["resetKeyStore"]?.enabled)
                }
    }

    @Test fun theQuickUnlockRowSitsInItsOwnSectionBeforeSecurity() {
        val groups = SettingsOverviewProjection.groups(settings(), "en") { it.name }
        assertEquals(PortablePageChrome.sectionTitle(VaultSurfaceCatalogue.QUICK_UNLOCK, "en"),
            groups.first().title)
        assertEquals(listOf("biometricUnlock"), groups.first().items.map { it.key })
    }

    @Test fun theInformationalRowsAreDrawnNonInteractive() {
        val rows = SettingsOverviewProjection.groups(settings(), null) { it.name }
            .flatMap { it.items }.associateBy { it.key }
        assertEquals("23", rows["info"]?.value)
        assertEquals("/vault", rows["info2"]?.label)
        assertEquals(false, rows["info"]?.interactive)
        assertEquals(false, rows["info2"]?.interactive)
        assertEquals(true, rows["about"]?.interactive)
    }

    @Test fun theAppearanceRowCarriesTheStoredValue() {
        val rows = SettingsOverviewProjection.groups(settings(appearance = "black"), null) { it.name }
            .flatMap { it.items }.associateBy { it.key }
        assertEquals("black", rows["appearance"]?.value)
        assertTrue(rows["appearance"]?.enabled == true)
    }

    @Test fun biometricEnrollmentIsNotASettingsActionButEnrolledUsersCanRevokeIt() {
        val without = SettingsOverviewProjection.groups(settings(biometric = false), "en") { it.name }
        assertTrue(without.flatMap { it.items }.any { it.key == "biometricUnlock" && !it.enabled })
        val with = SettingsOverviewProjection.groups(settings(biometric = true), "en") { it.name }
        assertTrue(with.flatMap { it.items }.any { it.key == "biometricUnlock" && it.enabled })
    }

    @Test fun expandedBackupUsesCatalogueOrderAndAllFourSections() {
        val body = VaultPageBody.BACKUPS
        val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(true, true, true), "en") { "localized:$it" }
        assertEquals(4, groups.size)
        assertEquals(orderedKeys(body), groups.flatMap { it.items }.map { it.key })
        assertEquals(body.sections.map { PortablePageChrome.sectionTitle(it, "en") }, groups.map { it.title })
        for (item in groups.flatMap { it.items }) {
            assertEquals("localized:${item.key}", item.label)
            assertTrue(item.enabled)
        }
    }

    @Test fun expandedBackupReadinessAndEncryptedCapabilitiesCannotBeBypassed() {
        val body = VaultPageBody.BACKUPS
        for (ready in listOf(false, true)) for (export in listOf(false, true)) for (restore in listOf(false, true)) {
            val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(ready, export, restore), null) { it }
            val rows = groups.flatMap { it.items }
            assertEquals(orderedKeys(body), rows.map { it.key })
            for (item in rows) {
                val supported = when (item.key) {
                    "backupExport" -> export
                    "backupImport" -> restore
                    else -> true
                }
                assertEquals(ready && supported, item.enabled)
            }
        }
    }
}
