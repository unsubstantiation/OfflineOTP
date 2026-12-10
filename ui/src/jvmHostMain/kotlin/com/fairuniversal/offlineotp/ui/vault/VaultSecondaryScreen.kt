package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortablePageChrome
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.portable.SurfacePage
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue
import com.fairuniversal.offlineotp.ui.portable.sharedPageGroups

/**
 * Which page the desktop's frame shows; the rows it draws are the contract body's, not this enum's.
 */
enum class VaultSecondaryPage(val body: VaultPageBody) {
    SETTINGS(VaultPageBody.SETTINGS_DESKTOP),
    BACKUPS(VaultPageBody.BACKUPS_DESKTOP);

    /** The `VaultSurfaceCatalogue` sections this page draws, in page order. */
    val sections: List<String> get() = body.sections
}

/** The heading a page draws. */
fun vaultSecondaryTitle(body: VaultPageBody, words: VaultSettingsStrings): String =
    if (body.page == SurfacePage.SETTINGS) words.title else words.backupsTitle

/** The sentence under the heading. */
fun vaultSecondaryDescription(body: VaultPageBody, words: VaultSettingsStrings): String =
    if (body.page == SurfacePage.SETTINGS) words.description else words.backupsDescription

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

/** The shared page body for [body], with the shared navigation back to the vault. */
@Composable
fun VaultSecondaryScreen(
    body: VaultPageBody,
    actions: VaultActions,
    strings: VaultStrings,
    onBack: () -> Unit,
    words: VaultSettingsStrings = VaultSettingsStrings(),
    locale: String? = null
) {
    VaultSecondaryPageContent(
        body = body,
        groups = vaultSecondaryGroups(body, actions, strings, words, locale),
        onSelectTool = { key -> VaultTool.values().firstOrNull { it.name == key }?.invoke(actions) },
        onBack = onBack,
        words = words,
        locale = locale
    )
}

/** The shared page itself, for a host that builds its own rows map instead of the tools vocabulary. */
@Composable
fun VaultSecondaryPageContent(
    body: VaultPageBody,
    groups: List<PortableToolGroup>,
    onSelectTool: (String) -> Unit,
    onBack: () -> Unit,
    words: VaultSettingsStrings,
    busy: Boolean = false,
    locale: String? = null
) {
    com.fairuniversal.offlineotp.ui.vault.SharedVaultToolsScreen(
        title = vaultSecondaryTitle(body, words),
        description = vaultSecondaryDescription(body, words),
        groups = groups,
        warning = "",
        busy = busy,
        onSelectTool = onSelectTool,
        onBack = onBack,
        navigation = com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings(
            back = PortablePageChrome.navigationBack(locale)
        )
    )
}
