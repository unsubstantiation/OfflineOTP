package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.portable.VaultToolMenu

/** Supply available actions and translated labels; common code orders the shortcuts. */
fun vaultToolGroups(actions: VaultActions, strings: VaultStrings): List<PortableToolGroup> =
    VaultToolMenu.groups(
        VaultTool.available(actions).map { PortableToolItem(it.name, it.label(strings)) },
        strings.importTools, strings.backupTools, strings.settingsTools
    )
