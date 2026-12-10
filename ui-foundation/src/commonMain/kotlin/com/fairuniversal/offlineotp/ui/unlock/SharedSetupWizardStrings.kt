package com.fairuniversal.offlineotp.ui.unlock

/**
 * The wizard's words, in the order a reader meets them.
 *
 * Every field has an English default, so the desktop and the iPhone render the flow without a
 * resource bundle, and Android resolves the same fields from `strings_intro.xml`. A host that adds
 * a sentence adds it here first: there is one wizard, not one per build.
 */
data class SharedSetupWizardStrings(
    val welcomeTitle: String = "Welcome to OfflineOTP",
    val welcomeDescription: String = "This wizard covers the initial setup: a password protects your accounts, and " +
        "a portable backup is the only copy that survives a lost key.\n\nYou can change these options later in Settings.",
    val passwordTitle: String = "Create your vault password",
    val passwordDescription: String = "Password encryption derives the key from your password, and you enter it each " +
        "time OfflineOTP starts. It cannot be recovered if you forget it, so keep a portable backup.",
    val passwordHint: String = "Any characters are allowed: any language, emoji and symbols. " +
        "Text is counted in UTF-16 code units: most characters count as one, emoji as two. " +
        "Half of such a character (an unpaired part) is not allowed.",
    /** A non-empty rooted-device notice prepended to the credential step (Android first run only). */
    val rootWarning: String = "",
    /** Shown when the credential step holds nothing to submit. */
    val validationEmpty: String = "Enter a password.",
    /** The floor is `PortableInputBounds.MIN_PASSWORD_CHARS`, matching every other build. */
    val validationTooShort: String = "Password must be at least 8 characters.",
    /** The ceiling is `PortableInputBounds.MAX_TEXT_CHARS`, shared across the platforms. */
    val validationTooLong: String = "Password is too long.",
    val validationMismatch: String = "The passwords do not match.",
    /** An unpaired UTF-16 surrogate anywhere in the credential (one half of such a character). */
    val validationBrokenCharacter: String = "That password contains a broken character. Please re-type it.",
    val passwordLabel: String = "Password",
    val confirmationLabel: String = "Confirm password",
    val createLabel: String = "Create new vault",
    val restoreLabel: String = "Restore encrypted backup",
    val completionTitle: String = "Create or restore",
    val completionMessage: String = "Create a new vault, or restore one from an encrypted backup.",
    val progressTitle: String = "Please wait",
    val progressMessage: String = "Saving settings and generating the encryption key…",
    val failedTitle: String = "Setup failed",
    val doneTitle: String = "Finished",
    val doneMessage: String = "Settings saved. OfflineOTP is ready to use.",
    val backLabel: String = "Back",
    val nextLabel: String = "Next"
)
