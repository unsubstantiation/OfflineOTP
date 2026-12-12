package com.fairuniversal.offlineotp.ui.vault

/** JVM wording conversion only. Screen and widget assembly belongs to commonMain. */
internal fun vaultCodeAreaStrings(strings: VaultStrings) = SharedCodeAreaStrings(
    codeDescription = strings.codeDescription,
    previousTokenDescription = strings.previousCodeDescription,
    secondsRemaining = strings.secondsRemaining,
    pinRequired = strings.pinRequired
)
