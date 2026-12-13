package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortablePageChrome
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.sharedPageGroups

/**
 * [body]'s rows for the desktop, keyed by the tools vocabulary, grouped by the inventory's sections.
 *
 * A row the host cannot dispatch is dropped by `VaultTool.available` rather than drawn disabled, and
 * the grouping/order rule is the shared one every page uses.
 */
fun vaultSecondaryGroups(
    body: VaultPageBody,
    actions: VaultActions,
    strings: VaultStrings,
    words: VaultSettingsStrings = VaultSettingsStrings(),
    locale: String? = null
): List<PortableToolGroup> {
    val available = VaultTool.available(actions)
    val items = available.associate { tool ->
        PortableToolItem(key = tool.name, label = tool.label(strings)).let { it.key to it }
    }
    return sharedPageGroups(body, items) { section -> PortablePageChrome.sectionTitle(section, locale) }
}

/** Pure engine-action/wording projection for the common workspace owner. */
fun vaultSecondaryPresentation(
    body: VaultPageBody,
    actions: VaultActions,
    strings: VaultStrings,
    onBack: () -> Unit,
    words: VaultSettingsStrings = VaultSettingsStrings(),
    locale: String? = null
): VaultSecondaryPresentation = VaultSecondaryPresentation(
    body = body,
    groups = vaultSecondaryGroups(body, actions, strings, words, locale),
    onSelectTool = { key -> VaultTool.values().firstOrNull { it.name == key }?.invoke(actions) },
    onBack = onBack,
    words = words,
    locale = locale
)
