package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue

/**
 * A secondary page a Compose vault host shows over its main screen.
 *
 * The rows, their sections and their order come from `VaultSurfaceCatalogue`, the words from
 * [VaultSettingsStrings], and the dispatch from [VaultActions]. Nothing here lists a row: a row the
 * inventory gives this host appears once the host supplies its callback, and a row it cannot
 * dispatch is dropped by `VaultTool.available` rather than drawn disabled.
 *
 * Which sections the page draws is [VaultPageBody]'s answer, in the contract, so this enum holds no
 * second list of them: the desktop, Android and the guards read the same statement.
 */
enum class VaultSecondaryPage(val body: VaultPageBody) {
    SETTINGS(VaultPageBody.SETTINGS_DESKTOP),
    BACKUPS(VaultPageBody.BACKUPS_DESKTOP);

    /** The `VaultSurfaceCatalogue` sections this page draws, in page order. */
    val sections: List<String> get() = body.sections
}

/** The page heading. */
fun vaultSecondaryTitle(page: VaultSecondaryPage, words: VaultSettingsStrings): String = when (page) {
    VaultSecondaryPage.SETTINGS -> words.title
    VaultSecondaryPage.BACKUPS -> words.backupsTitle
}

/** The sentence under the heading. */
fun vaultSecondaryDescription(page: VaultSecondaryPage, words: VaultSettingsStrings): String = when (page) {
    VaultSecondaryPage.SETTINGS -> words.description
    VaultSecondaryPage.BACKUPS -> words.backupsDescription
}

/** The heading a page draws above a section. */
fun vaultSecondarySectionTitle(section: String, words: VaultSettingsStrings): String = when (section) {
    VaultSurfaceCatalogue.SECURITY -> words.securitySection
    VaultSurfaceCatalogue.VAULT -> words.vaultSection
    VaultSurfaceCatalogue.HARDWARE -> words.hardwareSection
    VaultSurfaceCatalogue.BACKUP_POLICY -> words.backupPolicySection
    VaultSurfaceCatalogue.PREFERENCES -> words.preferencesSection
    VaultSurfaceCatalogue.BACKUP -> words.encryptedBackupSection
    VaultSurfaceCatalogue.TRANSFER -> words.otherFormatsSection
    VaultSurfaceCatalogue.IMPORT_EXPORT -> words.importExportSection
    VaultSurfaceCatalogue.EMAIL_CLIENTS -> words.emailClientsSection
    VaultSurfaceCatalogue.LINKS -> words.linksSection
    else -> ""
}

/** [page]'s rows for this host, grouped by inventory section and in inventory order. */
fun vaultSecondaryGroups(
    page: VaultSecondaryPage,
    actions: VaultActions,
    strings: VaultStrings,
    words: VaultSettingsStrings = VaultSettingsStrings()
): List<PortableToolGroup> {
    val available = VaultTool.available(actions)
    return page.sections.mapNotNull { section ->
        val items = page.body.rows().filter { it.section == section }
            .mapNotNull { row -> available.firstOrNull { tool -> tool.name == row.key } }
            .map { tool -> PortableToolItem(key = tool.name, label = tool.label(strings)) }
        if (items.isEmpty()) null else PortableToolGroup(vaultSecondarySectionTitle(section, words), items)
    }
}

/** The shared page body for [page], with the shared navigation back to the vault. */
@Composable
fun VaultSecondaryScreen(
    page: VaultSecondaryPage,
    actions: VaultActions,
    strings: VaultStrings,
    onBack: () -> Unit,
    words: VaultSettingsStrings = VaultSettingsStrings()
) {
    SharedVaultToolsScreen(
        title = vaultSecondaryTitle(page, words),
        description = vaultSecondaryDescription(page, words),
        groups = vaultSecondaryGroups(page, actions, strings, words),
        warning = "",
        busy = false,
        onSelectTool = { key -> VaultTool.values().firstOrNull { it.name == key }?.invoke(actions) },
        onBack = onBack
    )
}
