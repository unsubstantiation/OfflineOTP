package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VaultToolMenuTest {
    @Test fun bothVocabulariesProduceIdenticalGroupsWithOriginalDispatchKeys() {
        val aliases = VaultSurfaceCatalogue.FEATURES + mapOf(
            "ABOUT" to "about", "BACKUPS" to "backups", "SETTINGS" to "settings")
        fun groups(keys: List<String>) = VaultToolMenu.groups(
            keys.map { PortableToolItem(it, it) }, "import", "backup", "settings")
        val jvm = groups(VaultSurfaceCatalogue.rows(SurfacePage.TOOLS).map { it.key })
        val portable = groups(aliases.values.toList().reversed())
        assertEquals(listOf("import", "backup", "settings"), jvm.map { it.title })
        assertEquals(aliases.keys.sorted(), jvm.flatMap { it.items }.map { it.key }.sorted())
        assertEquals(jvm.map { group -> group.items.map { aliases[it.key] } },
            portable.map { group -> group.items.map { it.key } })
        assertTrue(groups(emptyList()).isEmpty())
    }

    @Test fun unavailableRowsLeaveTheMenuOnBothPagesButStayDrawnOnTheirPage() {
        // DV-09/C4: `unavailable` is the one availability statement — backups rows and the
        // settings/backups page entries leave the shortcut menu with the settings rows, while
        // the pages still draw every row (disabled where the host cannot act).
        val state = VaultSettingsSnapshot(true, false, "unlock", 0, "DEFAULT", emptyList(), false,
            42, "private folder", true, "",
            unavailable = setOf("csvExport", "language", "settings", "backups", "about", "qrCamera"))
        val surfaces = VaultSettingsSurfaces()
        val keys = surfaces.toolGroups(state, false).flatMap { it.items }.map { it.key }
        for (key in listOf("csvExport", "language", "settings", "backups", "about", "qrCamera")) {
            assertTrue(key !in keys, keys.toString())
        }
        val pageRows = surfaces.settings(state).sections.flatMap { it.rows }.associateBy { it.key }
        assertTrue(!pageRows.getValue("language").enabled)
        // The backups page's own row labels are the menu's label source (DV-08/C4): derive them
        // from the page surface the way a host drawing the page reads them.
        fun backupLabels(appendDateTime: Boolean) = surfaces.backups(appendDateTime, "")
            .sections.flatMap { it.rows }.associate { it.key to it.title }
        val labels = backupLabels(false)
        assertEquals(VaultSurfaceCatalogue.keys(SurfacePage.BACKUPS).toSet(), labels.keys)
        assertEquals(VaultSettingsStrings().timestampLabel(false), labels.getValue("backupTimestamp"))
        assertEquals(VaultSettingsStrings().csvExport, labels.getValue("csvExport"))
        assertEquals(VaultSettingsStrings().timestampLabel(true),
            backupLabels(true).getValue("backupTimestamp"))
    }

    @Test fun shortcutsKeepNativeCapabilitiesButDoNotExposePageOnlyData() {
        val state = VaultSettingsSnapshot(true, false, "unlock", 0, "DEFAULT", emptyList(), false,
            42, "private folder", false, "")
        val tools = VaultSettingsSurfaces().toolGroups(state, false).flatMap { it.items }
        assertTrue(tools.none { it.key == "info" || it.key == "info2" })
        assertTrue(tools.all { it.detail.isEmpty() && it.value.isEmpty() })
        assertTrue(!tools.single { it.key == "hardwareRemove" }.enabled)
        assertTrue(tools.none { it.key == "qrCamera" || it.key == "qrImageFromTools" })
        for (key in listOf("biometricUnlock", "settings", "backups")) {
            assertTrue(tools.single { it.key == key }.interactive)
        }
    }
}
