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
        // A projection cannot invent, drop or reorder a row: what it draws is the body's order with
        // the rows it does not answer left out, and the sections keep the body's order too.
        val drawn = groups.flatMap { it.items }.map { it.key }
        assertEquals(orderedKeys(VaultPageBody.SETTINGS).filter { it in drawn.toSet() }, drawn)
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

    @Test fun expandedSettingsAdmissionMatrixKeepsCapabilitiesIndependent() {
        // The row set no longer changes with the engine's state — only values and enablement do —
        // so the expectation is the projection's own full order, minus the row whose state is absent.
        val fullKeys = SettingsOverviewProjection.groups(settings(), null) { it.name }
            .flatMap { it.items }.map { it.key }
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
                    assertEquals(fullKeys.filter { auth || it != "autoLock" }, rows.keys.toList())
                }
    }

    @Test fun aCapabilityIsTheOnlyReasonASettingsRowDisappears() {
        // Directive: one row set for every build. A host states which capabilities it has; each one
        // it lacks removes exactly the rows that need it, and nothing else changes.
        val body = VaultPageBody.SETTINGS
        val everything = SettingsCapability.all()
        for (capability in everything) {
            val fewer = SettingsOverviewProjection.groups(settings().copy(capabilities = everything - capability), null) { it.name }
                .flatMap { it.items }.map { it.key }
            val all = SettingsOverviewProjection.groups(settings(), null) { it.name }
                .flatMap { it.items }.map { it.key }
            assertTrue(fewer.size < all.size, "losing $capability removed no row, so it gates nothing")
            assertEquals(all.filter { it !in fewer.toSet() }.toSet().size, all.size - fewer.size)
            assertEquals(fewer, all.filter { it in fewer.toSet() }, "losing $capability reordered the page")
            assertTrue(all.all { key -> body.rows().any { it.key == key } }, "a capability invented a row")
        }
        val none = SettingsOverviewProjection.groups(settings().copy(capabilities = emptySet()), null) { it.name }
        assertTrue(none.isEmpty(), "a page with no capabilities still drew a row")
    }

    @Test fun biometricEnrollmentIsNotASettingsActionButEnrolledUsersCanRevokeIt() {
        val without = SettingsOverviewProjection.groups(settings(biometric = false), "en") { it.name }
        assertFalse(without.flatMap { it.items }.any { it.key == "biometricUnlock" })
        val with = SettingsOverviewProjection.groups(settings(biometric = true), "en") { it.name }
        assertTrue(with.flatMap { it.items }.any { it.key == "biometricUnlock" && it.enabled })
    }

    @Test fun expandedBackupUsesRealToolsCatalogueAndAllFourSections() {
        val body = VaultPageBody.BACKUPS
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
        val all = VaultPageBody.BACKUPS.rows().map { it.key }.toSet()
        val alwaysStated = setOf("EXPORT_ENCRYPTED", "RESTORE_ENCRYPTED")
        for (ready in listOf(false, true)) for (export in listOf(false, true))
            for (restore in listOf(false, true)) for (handoff in listOf(emptySet(), all)) {
                val groups = BackupOverviewProjection.groups(BackupOverviewSnapshot(ready, export, restore, handoff), null) { it }
                val rows = groups.flatMap { it.items }
                // The page's own two actions are always stated; every other row needs the host to
                // answer it, and a capability is never granted by being dropped from the snapshot.
                assertEquals(
                    orderedKeys(VaultPageBody.BACKUPS).filter { it in alwaysStated || it in handoff },
                    rows.map { it.key })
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
