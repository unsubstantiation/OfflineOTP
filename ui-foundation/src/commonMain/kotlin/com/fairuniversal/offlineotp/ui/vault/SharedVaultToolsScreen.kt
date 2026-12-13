package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortablePageChrome
import com.fairuniversal.offlineotp.ui.portable.SurfacePage
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.ui.portable.PortableRow
import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceKeys

/**
 * Shared full-page grouped settings/tools surface; format and platform policy stay in the host.
 *
 * A host that shows this page *over* its main screen supplies [onBack] and gets the shared page
 * navigation above the body; a host that reaches the page some other way leaves it null and the page
 * has no Back control, as before.
 */
@Composable
fun SharedVaultToolsScreen(
    title: String,
    description: String,
    groups: List<PortableToolGroup>,
    warning: String,
    busy: Boolean,
    onSelectTool: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    navigation: SharedNavigationStrings = SharedNavigationStrings()
) {
    SharedSurfacePage(
        title = title,
        description = description,
        sections = groups.filter { it.items.isNotEmpty() }.map { group ->
            SurfaceSection(group.title, group.items.map { it.asSurfaceRow() })
        },
        warning = warning,
        busy = busy,
        onAction = onSelectTool,
        onBack = onBack,
        navigation = navigation
    )
}

/**
 * The catalogue's own sentence under a page's title.
 *
 * The words a page opens with are the contract's, so a host that draws the page asks for them by key
 * instead of holding its own copy. Android passes its Android-specific wording (its page has extra
 * rows) through the same `description` parameter; every other build reads this.
 */
fun sharedToolsDescription(key: String, strings: VaultSettingsStrings = VaultSettingsStrings()): String =
    when (key) {
        VaultSurfaceKeys.SETTINGS -> strings.description
        VaultSurfaceKeys.BACKUPS -> strings.backupsDescription
        else -> ""
    }

/**
 * A surface's sections as the page's groups.
 *
 * This used to be written out in the iOS host, which meant the iPhone converted the same rows to the
 * same shape on its own. A surface's info rows stay non-interactive wherever it is drawn.
 */
fun PortableSurfaceState.asToolGroups(): List<PortableToolGroup> = sections.map { section ->
    PortableToolGroup(
        title = section.title,
        items = section.rows.map { row ->
            PortableToolItem(
                key = row.key,
                label = row.title,
                detail = row.detail,
                value = row.value,
                enabled = row.enabled,
                interactive = row.kind != PortableRow.KIND_INFO
            )
        }
    )
}

/** The heading a page draws. */
fun vaultSecondaryTitle(body: VaultPageBody, words: VaultSettingsStrings): String =
    if (body.page == SurfacePage.SETTINGS) words.title else words.backupsTitle

/** The sentence under the heading. */
fun vaultSecondaryDescription(body: VaultPageBody, words: VaultSettingsStrings): String =
    if (body.page == SurfacePage.SETTINGS) words.description else words.backupsDescription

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
    SharedVaultToolsScreen(
        title = vaultSecondaryTitle(body, words),
        description = vaultSecondaryDescription(body, words),
        groups = groups,
        warning = "",
        busy = busy,
        onSelectTool = onSelectTool,
        onBack = onBack,
        navigation = SharedNavigationStrings(
            back = PortablePageChrome.navigationBack(locale)
        )
    )
}
