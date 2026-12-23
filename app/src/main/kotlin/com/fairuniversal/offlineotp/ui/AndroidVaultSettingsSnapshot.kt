package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.BiometricKeyStore
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockStore
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.getPortableAppearanceTheme
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsSnapshot

/**
 * The Android face of the shared settings snapshot: the one assembly of the facts the tools
 * menu and the settings page both read (docs/ui-convergence-plan.md, DV-15/C4).
 *
 * The main screen's tools menu derives from this snapshot through the same projection iOS
 * renders, and `SettingsActivity` builds its overview snapshot's shared facts from it too; the
 * page keeps only the facts a portable snapshot cannot carry (the auth method, the encryption
 * type, special features, and the platform-plural auto-lock label). [unavailable] is stated by
 * the caller for the surface it feeds — the menu's is derived from its unwired callbacks; the
 * page acts on every row it draws, so it passes none.
 *
 * [biometricTitle] is empty: the JVM menu strips row details, and the Android settings page
 * does not render this snapshot's surfaces. A host that renders the shared settings surface
 * supplies its own title.
 */
internal object AndroidVaultSettingsSnapshot {

    fun of(
        context: Context,
        settings: Settings,
        entryCount: Int,
        folderPath: String,
        unavailable: Set<String> = emptySet()
    ): VaultSettingsSnapshot {
        val display = settings.currentCardDisplaySelection(context)
        return VaultSettingsSnapshot(
            biometricAvailable = BiometricKeyStore.availability(context).isAvailable,
            biometricEnabled = BiometricKeyStore.isEnabled(context) && BiometricKeyStore.hasStoredKey(context),
            biometricTitle = "",
            inactivitySeconds = settings.currentAutoLockSeconds().toLong(),
            cardLayout = display.layout.name,
            searchFields = settings.getSearchValues().map { it.name },
            hideIssuer = display.hideIssuer,
            entryCount = entryCount,
            folderPath = folderPath,
            hardwareUnlockAvailable = HardwareUnlockStore.read(context) != null,
            message = "",
            themeMode = settings.getPortableAppearanceTheme(context),
            revealTimeoutSeconds = settings.getTapToRevealTimeout(),
            unavailable = unavailable
        )
    }
}
