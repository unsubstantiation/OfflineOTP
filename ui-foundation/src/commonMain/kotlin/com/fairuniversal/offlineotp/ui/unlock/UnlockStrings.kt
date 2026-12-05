package com.fairuniversal.offlineotp.ui.unlock

/**
 * Native-exportable wording; no Entry, Java, storage or host-session dependency.
 *
 * This value already existed for the four strings the screen started with. Chunk 10z added the rest of the
 * screen's chrome here rather than starting a second value beside it: one screen, one value. The first four
 * members keep their order and defaults, so the `:ui` adapter's positional construction still binds correctly.
 *
 * [quickUnlock] is the fallback behind the screen's `quickUnlockLabel` override. A host that names its own key
 * (or deliberately shows no label) still passes one; a host that passes nothing now gets this instead of an
 * English default written into the parameter list.
 */
data class UnlockStrings(
    val appTitle: String = "OfflineOTP",
    val passwordLabel: String = "Vault password",
    val unlockAction: String = "Unlock",
    val unlocking: String = "Unlocking…",
    val createNote: String = "Choose a password for a new vault. It cannot be recovered if you forget it.",
    val confirmPassword: String = "Confirm password",
    val createAction: String = "Create vault",
    val restoreAction: String = "Restore from encrypted backup…",
    val securityKeyUnlockAction: String = "Unlock with enrolled security key…",
    val quickUnlock: String = "Unlock with security key"
)
