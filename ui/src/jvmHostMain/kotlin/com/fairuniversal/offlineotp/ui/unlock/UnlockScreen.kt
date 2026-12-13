package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.vault.VaultStrings

/** Pure JVM wording/effect projection shared by direct and routed startup. */
fun unlockPresentation(strings: VaultStrings, onSubmit: (String) -> Unit, modifier: Modifier = Modifier,
                       error: String? = null, busy: Boolean = false, hint: String? = null,
                       onHardwareUnlock: (() -> Unit)? = null): StartupSurface.Unlock = StartupSurface.Unlock(
    UnlockStrings(strings.appTitle, strings.passwordLabel, strings.unlockAction, strings.unlocking),
    onSubmit, modifier, error, busy, hint, onHardwareUnlock)
