package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem

/** Shared ordered, capability-filtered groups for embedded and Android dialog hosts. */
fun vaultToolGroups(actions: VaultActions, strings: VaultStrings): List<PortableToolGroup> {
    val tools = VaultTool.available(actions)
    return VaultTool.Group.values().mapNotNull { group ->
        val members = tools.filter { it.group == group }
        if (members.isEmpty()) null else PortableToolGroup(
            title = when (group) {
                VaultTool.Group.IMPORT -> strings.importTools
                VaultTool.Group.BACKUP -> strings.backupTools
                VaultTool.Group.SETTINGS -> strings.settingsTools
            },
            items = members.map { tool ->
                PortableToolItem(key = tool.name, label = tool.label(strings))
            }
        )
    }
}
