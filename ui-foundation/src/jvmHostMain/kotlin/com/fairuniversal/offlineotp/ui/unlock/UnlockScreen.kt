package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.vault.VaultStrings

/**
 * Pure JVM wording/effect projection shared by direct and routed startup.
 *
 * The unlock screen's words come from `UnlockStrings`, not from the vault screen's value: the heading
 * (`title`) and the line under it (`message`) were host parameters with no shared default, so the desktop
 * showed the app name where the phone showed "Authenticate" and showed no line at all. The value now
 * starts from the locale's resolved face (`UnlockWordingResolver`, chunk C8), so the heading and message
 * are the phone's translated words too; only the three words this adapter is given are overridden from
 * the vault value, whose own catalogue faces they already are. A null [locale] keeps the value's
 * English defaults, which are the phone's shipped English.
 */
fun unlockPresentation(strings: VaultStrings, onSubmit: (String) -> Unit, modifier: Modifier = Modifier,
                       error: String? = null, busy: Boolean = false, hint: String? = null,
                       onHardwareUnlock: (() -> Unit)? = null,
                       hostCanSubmit: Boolean = true,
                       locale: String? = null,
                       quickUnlockLabel: String? = null,
                       onBiometric: (() -> Unit)? = null,
                       biometricLabel: String? = null): StartupSurface.Unlock = StartupSurface.Unlock(
    UnlockWordingResolver.of(locale).copy(passwordLabel = strings.passwordLabel,
        unlockAction = strings.unlockAction, unlocking = strings.unlocking),
    onSubmit, modifier, error, busy, hint, onHardwareUnlock, quickUnlockLabel = quickUnlockLabel,
    onBiometric = onBiometric, biometricLabel = biometricLabel,
    hostCanSubmit = hostCanSubmit)
