package com.fairuniversal.offlineotp.ui.portable

/**
 * Every catalogue the contract's surfaces read, in one value.
 *
 * Each surface already accepts its own words through a `var strings` property, and `:ui-contract` builds
 * those surfaces itself — `PortableVaultController` constructs the operation, preference and SSHBoss
 * surfaces twenty times over. So a host could translate a surface it rendered, but not the ones the
 * controller built on its way to handing it a `PortableSurfaceState`, and every dialog fell back to the
 * English default. On a phone whose resources are translated, that is the difference between a German
 * settings dialog and an English one.
 *
 * A host now assigns [PortableVaultController.surfaceStrings] and every surface the controller builds
 * reads from it. The defaults are the English each surface already had, so a host that assigns nothing
 * renders exactly what it rendered before.
 *
 * The iOS and desktop faces are the same shape: one value, assigned once, before the first surface is
 * built. What is not here: the codes, keys and operation names a surface also carries. Those select
 * behaviour and a translated one would stop matching.
 */
data class VaultSurfaceStrings(
    val operations: VaultOperationStrings = VaultOperationStrings(),
    val preferences: VaultPreferenceStrings = VaultPreferenceStrings(),
    val sshBoss: VaultSshBossStrings = VaultSshBossStrings(),
    val hardware: VaultHardwareStrings = VaultHardwareStrings(),
    val exports: VaultExportStrings = VaultExportStrings(),
    /** Read by the settings and automatic-backup surfaces a host builds outside the controller. */
    val settings: VaultSettingsStrings = VaultSettingsStrings(),
    val automaticBackup: PortableAutomaticBackupStrings = PortableAutomaticBackupStrings(),
    /** The card labels and empty-state copy a renderer reads. `PortableCardStrings.current` stays the */
    /** module-scoped switch those stateless helpers use; this is the same value, handed over once. */
    val card: PortableCardStrings = PortableCardStrings(),
    val emptyState: PortableEmptyStateStrings = PortableEmptyStateStrings(),
)
