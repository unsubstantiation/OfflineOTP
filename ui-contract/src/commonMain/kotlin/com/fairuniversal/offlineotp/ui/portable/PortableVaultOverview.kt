package com.fairuniversal.offlineotp.ui.portable

/**
 * The settings page's facts for a vault whose store is the portable one — the desktop's and the iPhone's
 * `ui_*` keys inside the vault file.
 *
 * The phone's projection is the reference and answers each fact from its own environment: `AuthMethod` for
 * authentication, `EncryptionType` for encryption, `Build.VERSION.SDK_INT` for the automatic theme, the
 * keystore for quick unlock, and `pref_theme_mode` for the mode. A portable vault is password-authenticated
 * and password-encrypted by construction (that is the only kind it can be), it renders its own theme and so
 * always supports the automatic one, and it has no platform biometric enrolment — so those four answers are
 * fixed, and the remaining ones are the host's real state. Stating them here, once, is what stops the desktop
 * from writing its own `SettingsOverviewSnapshot` with four literal `true`s that would outlive a change to the
 * vault's kind; the mode is [PortableAppearance]'s rule, not a host's `if`.
 *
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
        capabilities: Set<SettingsCapability> = SettingsCapability.settingsPage()
    ): SettingsOverviewSnapshot = SettingsOverviewSnapshot(
        // A portable vault cannot be created without a password, and that password is its key.
        authenticationRequired = true,
        passwordEncryption = true,
        passwordAuthentication = true,
        // The theme is this build's own, not the OS's, so the automatic choice always exists.
        automaticThemeSupported = true,
        themeMode = PortableAppearance.mode(appearance),
        specialFeaturesEnabled = specialFeaturesEnabled,
        autoLockLabel = autoLockLabel,
        revealTimeoutSeconds = revealTimeoutSeconds,
        cardLayout = cardLayout,
        searchFieldsLabel = searchFieldsLabel,
        capabilities = capabilities
    )
}
