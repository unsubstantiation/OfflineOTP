package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsSnapshot
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsSurfaces

/**
 * Page rows the portable model knows that no default JVM host acts on as a separate tool: QR image
 * import folds into the one JVM import dialog (`IMPORT_URI`), and quick unlock is not a tools-bar
 * row on the JVM. Desktop opts into its screen-region QR route explicitly; mobile keeps the native
 * scanner behavior. Unavailable rows stay on shared pages and out of the shortcut menu (DV-09/C4).
 */
private val JVM_UNAVAILABLE_TOOL_KEYS = setOf("qrCamera", "qrImageFromTools", "biometricUnlock")

/** This snapshot stated with [keys] added to its unavailable rows; every other fact unchanged. */
private fun VaultSettingsSnapshot.withUnavailable(keys: Set<String>): VaultSettingsSnapshot =
    VaultSettingsSnapshot(
        biometricAvailable = biometricAvailable,
        biometricEnabled = biometricEnabled,
        biometricTitle = biometricTitle,
        inactivitySeconds = inactivitySeconds,
        cardLayout = cardLayout,
        searchFields = searchFields,
        hideIssuer = hideIssuer,
        entryCount = entryCount,
        folderPath = folderPath,
        hardwareUnlockAvailable = hardwareUnlockAvailable,
        message = message,
        themeMode = themeMode,
        revealTimeoutSeconds = revealTimeoutSeconds,
        unavailable = unavailable + keys,
        tapSingle = tapSingle,
        tapDouble = tapDouble
    )

/**
 * The JVM tools menu: the same snapshot projection iOS renders
 * ([VaultSettingsSurfaces.toolGroups]), so keys, order, groups, labels and enablement are one
 * statement on every build (docs/ui-convergence-plan.md, DV-08/DV-09/C4).
 *
 * Hosts supply [snapshot] from the facts they already read for the settings page (and
 * [surfaces] in their locale); unwired callbacks are stated into the snapshot's `unavailable`
 * set either by the host's builder or here, from [actions], so a callback that is not wired can
 * never be advertised. Without a snapshot (previews and tests) the menu is derived from the
 * facts already on screen: the frame's appearance, filter and entry count.
 *
 * [VaultTool] survives only as the dispatch vocabulary: [VaultView] translates a menu item's
 * page key back to its tool key to run it.
 */
fun vaultToolGroups(
    actions: VaultActions,
    appearance: VaultAppearance,
    state: VaultUiState,
    snapshot: VaultSettingsSnapshot? = null,
    surfaces: VaultSettingsSurfaces? = null,
    backupAppendDateTime: Boolean = false
): List<PortableToolGroup> {
    val resolvedSurfaces = surfaces ?: VaultSettingsSurfaces()
    val desktopQrKeys = if (resolvedSurfaces.qrRegionCapture) setOf("qrCamera") else emptySet()
    val unwired = VaultTool.unavailablePageKeys(actions) + JVM_UNAVAILABLE_TOOL_KEYS - desktopQrKeys
    val resolvedSnapshot = snapshot?.withUnavailable(unwired) ?: VaultSettingsSnapshot(
        biometricAvailable = false,
        biometricEnabled = false,
        biometricTitle = "",
        inactivitySeconds = 0,
        cardLayout = appearance.cardLayout.name,
        searchFields = state.filter.searchIncludes.map { it.name },
        hideIssuer = !appearance.showIssuer,
        entryCount = state.totalEntries,
        folderPath = "",
        // Without a host snapshot the wired remove callback is the only enrollment fact there
        // is; a host that knows better supplies the snapshot (and its real enrollment answer).
        hardwareUnlockAvailable = actions.onRemoveHardwareUnlock != null,
        message = "",
        themeMode = com.fairuniversal.offlineotp.ui.portable.PortableAppearance.DEFAULT,
        revealTimeoutSeconds = 0,
        unavailable = unwired
    )
    return resolvedSurfaces.toolGroups(resolvedSnapshot, backupAppendDateTime, resolvedSurfaces.locale)
}
