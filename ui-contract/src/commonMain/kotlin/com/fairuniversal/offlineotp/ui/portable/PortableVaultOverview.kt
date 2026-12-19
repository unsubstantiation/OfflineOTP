package com.fairuniversal.offlineotp.ui.portable

/**
 * The settings page's facts for a vault whose store is the portable one — the desktop's and the iPhone's
 * `ui_*` keys inside the vault file.
 *
 * A portable vault is password-authenticated and password-encrypted by construction (that is the only kind
 * it can be) and it has no platform biometric enrolment of its own, so those answers are fixed, and the
 * remaining ones are the host's real state. Stating them here, once, is what stops the desktop from writing
 * its own `SettingsOverviewSnapshot` with literal answers that would outlive a change to the vault's kind.
 * The phone does not use this: it has facts of its own (a vault with no authentication, a non-password
 * encryption type, an OS dark-mode ceiling) that a portable vault cannot have.
 */
object PortableVaultOverview {
    /** The page's snapshot for a portable vault at [appearance], its stored `ui_theme` value. */
    fun snapshot(
        appearance: String,
        specialFeaturesEnabled: Boolean,
        autoLockLabel: String,
        revealTimeoutSeconds: Int,
        cardLayout: String,
        searchFieldsLabel: String,
        biometricEnabled: Boolean = false,
        entryCount: Int = 0,
        entryFolderPath: String = ""
    ): SettingsOverviewSnapshot = SettingsOverviewSnapshot(
        // A portable vault cannot be created without a password, and that password is its key.
        authenticationRequired = true,
        passwordEncryption = true,
        passwordAuthentication = true,
        specialFeaturesEnabled = specialFeaturesEnabled,
        autoLockLabel = autoLockLabel,
        revealTimeoutSeconds = revealTimeoutSeconds,
        cardLayout = cardLayout,
        searchFieldsLabel = searchFieldsLabel,
        biometricEnabled = biometricEnabled,
        appearanceValue = appearance,
        entryCount = entryCount,
        entryFolderPath = entryFolderPath
    )
}
