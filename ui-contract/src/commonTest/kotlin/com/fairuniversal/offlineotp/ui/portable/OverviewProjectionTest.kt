package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class OverviewProjectionTest {
    private fun settings(biometricAvailable: Boolean = true, biometricEnabled: Boolean = false,
                         appearance: String = "system", entries: Int = 23,
                         folder: String = "/vault", revealTimeout: Int = 23) =
        VaultSettingsSnapshot(
            biometricAvailable = biometricAvailable,
            biometricEnabled = biometricEnabled,
            biometricTitle = "Face ID",
            inactivitySeconds = 60,
            cardLayout = "COMPACT",
            searchFields = listOf("LABEL"),
            hideIssuer = false,
            entryCount = entries,
            folderPath = folder,
            hardwareUnlockAvailable = true,
            message = "",
            themeMode = appearance,
            revealTimeoutSeconds = revealTimeout
        )

    private fun orderedKeys(body: VaultPageBody): List<String> = body.sections.flatMap { section ->
        body.rows().filter { it.section == section }.map { it.key }
    }

    @Test fun expandedSettingsUsesCatalogueOrderSectionsAndLocalizedWords() {
        // The projection's words are the assigned catalogue's: a custom catalogue decides every
        // label and derived value this test reads, so a row shown in another word proves drift.
        val words = VaultSettingsStrings(
            timeout = { "duration-localized" },
            layoutDetail = { "card-layout" },
            searchSummary = { "search-localized" },
            hardwareSeedCopy = "localized:hardwareSeedCopy"
        )
        val groups = SettingsOverviewProjection.groups(settings(), "en", words)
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
        val never = SettingsOverviewProjection.groups(settings(revealTimeout = 0), "en", words)
        assertEquals("Stay visible until hidden",
            never.flatMap { it.items }.single { it.key == "revealTimeout" }.value)
        assertEquals("card-layout", rows["cardLayout"]?.value)
        assertEquals("search-localized", rows["searchIncludes"]?.value)
        assertEquals("localized:hardwareSeedCopy", rows["hardwareSeedCopy"]?.label)
    }

    @Test fun everySettingsRowIsDrawnAndEnablementIsTheSnapshotsFact() {
        // One row set on every build: no row ever disappears; what varies is enablement and values.
        val full = SettingsOverviewProjection.groups(settings(), null)
            .flatMap { it.items }.map { it.key }
        assertEquals(orderedKeys(VaultPageBody.SETTINGS), full)
        for (available in listOf(false, true)) {
            val rows = SettingsOverviewProjection.groups(settings(biometricAvailable = available), null)
                .flatMap { it.items }.associateBy { it.key }
            assertEquals(full, rows.keys.toList())
            assertEquals(available, rows["biometricUnlock"]?.enabled)
            assertEquals(true, rows["autoLock"]?.enabled)
        }
    }

    @Test fun theQuickUnlockRowSitsInItsOwnSectionBeforeSecurity() {
        val groups = SettingsOverviewProjection.groups(settings(), "en")
        assertEquals(PortablePageChrome.sectionTitle(VaultSurfaceCatalogue.QUICK_UNLOCK, "en"),
            groups.first().title)
        assertEquals(listOf("biometricUnlock"), groups.first().items.map { it.key })
    }

    @Test fun theInformationalRowsAreDrawnNonInteractive() {
        val rows = SettingsOverviewProjection.groups(settings(), null)
            .flatMap { it.items }.associateBy { it.key }
        assertEquals("23", rows["info"]?.value)
        assertEquals("/vault", rows["info2"]?.label)
        assertEquals(false, rows["info"]?.interactive)
        assertEquals(false, rows["info2"]?.interactive)
        assertEquals(true, rows["about"]?.interactive)
    }

    @Test fun theAppearanceRowCarriesTheStoredValue() {
        val rows = SettingsOverviewProjection.groups(settings(appearance = "black"), null)
            .flatMap { it.items }.associateBy { it.key }
        assertEquals("Black theme", rows["appearance"]?.value)
        assertTrue(rows["appearance"]?.enabled == true)
    }

    @Test fun quickUnlockRowIsLiveWhenAvailableOrEnrolledAndDisabledOtherwise() {
        val without = SettingsOverviewProjection.groups(
            settings(biometricAvailable = false, biometricEnabled = false), "en")
        val withoutRow = without.flatMap { it.items }.single { it.key == "biometricUnlock" }
        assertFalse(withoutRow.enabled)
        assertEquals("Enable quick unlock", withoutRow.label)
        val available = SettingsOverviewProjection.groups(settings(biometricAvailable = true), "en")
        assertTrue(available.flatMap { it.items }.any { it.key == "biometricUnlock" && it.enabled })
        val enrolled = SettingsOverviewProjection.groups(
            settings(biometricAvailable = false, biometricEnabled = true), "en")
        val enrolledRow = enrolled.flatMap { it.items }.single { it.key == "biometricUnlock" }
        assertTrue(enrolledRow.enabled)
        assertEquals("Disable quick unlock", enrolledRow.label)
    }

    @Test fun expandedBackupUsesCatalogueOrderAndAllFourSections() {
        val body = VaultPageBody.BACKUPS
        val localized = VaultSettingsStrings(
            backupExport = "localized:backupExport",
            backupImport = "localized:backupImport",
            automaticBackup = "localized:automaticBackup",
            timestampLabel = { "localized:backupTimestamp" },
            csvExport = "localized:csvExport",
            archiveExport = "localized:archiveExport",
            importPasswordsCsv = "localized:importPasswordsCsv",
            uriImport = "localized:uriImport",
            qrCamera = "localized:qrCamera",
            qrImage = "localized:qrImageFromTools",
            fairEmailExport = "localized:fairEmailExport",
            fairEmailImport = "localized:fairEmailImport",
            thunderbirdExport = "localized:thunderbirdExport",
            thunderbirdImport = "localized:thunderbirdImport",
            sshBossExport = "localized:sshBossExport",
            sshBossImport = "localized:sshBossImport"
        )
        val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(true, true, true), "en", localized)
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
            val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(ready, export, restore), null)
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
