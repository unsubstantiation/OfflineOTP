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

    @Test fun shortcutsKeepNativeCapabilitiesButDoNotExposePageOnlyData() {
        val state = VaultSettingsSnapshot(true, false, "unlock", 0, "DEFAULT", emptyList(), false,
            42, "private folder", false, "")
        val tools = VaultSettingsSurfaces().toolGroups(state, false).flatMap { it.items }
        assertTrue(tools.none { it.key == "info" || it.key == "info2" })
        assertTrue(tools.all { it.detail.isEmpty() && it.value.isEmpty() })
        assertTrue(!tools.single { it.key == "hardwareRemove" }.enabled)
        for (key in listOf("qrCamera", "qrImageFromTools", "biometricUnlock", "settings", "backups")) {
            assertTrue(tools.single { it.key == key }.interactive)
        }
    }
}
