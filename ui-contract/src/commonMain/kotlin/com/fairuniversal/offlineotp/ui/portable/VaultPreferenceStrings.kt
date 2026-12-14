package com.fairuniversal.offlineotp.ui.portable

/**
 * Wording for the settings-preference screens: card layout, auto-lock, About, the password-import
 * chooser, the token-usage notice, search fields and sort order.
 *
 * Every word on those screens used to be written here, in `:ui-contract` — the layer the prose census
 * does not scan — so a translated host could not exist. A host now assigns
 * [VaultPreferenceSurfaces.strings]; the defaults are the English these screens shipped with, so a host
 * that assigns nothing renders what it rendered before.
 *
 * Two formatters stay formatters rather than templates: [sortSelected] marks the current sort order (some
 * languages put the marker before the word, some after, some use another glyph) and the card-field titles
 * are separate values rather than one joined sentence, because a language reorders the row labels freely.
 */
data class VaultPreferenceStrings(
    val cardLayoutTitle: String = "Card layout",
    val cardLayout: String = "Card layout",
    val labelDisplay: String = "Label display",
    val labelSize: String = "Label size",
    val hideIssuer: String = "Hide issuer",
    val issuerHidden: String = "Issuer titles hidden while concealed.",
    val issuerShown: String = "Issuer titles shown while concealed.",
    val backupTimestampIncluded: String = "Backup filenames will include timestamps.",
    val backupTimestampOmitted: String = "Backup filenames will omit timestamps.",
    val showPreviousToken: String = "Show previous code",
    val showIndividualTimeouts: String = "Show individual countdown timers",
    val showThumbnails: String = "Show entry thumbnails",
    val thumbnailSize: String = "Thumbnail size",
    val highlightToken: String = "Highlight expiring tokens",
    val tapSingle: String = "Single-tap action",
    val tapDouble: String = "Double-tap action",
    val hideGlobalTimeout: String = "Hide global timeout bar",
    val tapToRevealTimeout: String = "Auto-hide revealed codes",
    val tokenGroupSize: String = "Token grouping",
    val focusSearchOnStart: String = "Focus search on start",

    val autoLockTitle: String = "Auto-lock after inactivity",
    val secondsSection: String = "Seconds (0 disables auto-lock)",
    val inactivityDelay: String = "Inactivity delay",
    val relock: String = "Lock immediately when backgrounded",

    val appearanceTitle: String = "Appearance",

    val aboutTitle: String = "About OfflineOTP",
    val aboutIntro: String = "Offline authenticator and encrypted credential vault",
    val version: String = "Version",
    val build: String = "Build",
    val buildUnavailable: String = "Build version unavailable",
    val sourceAndChangelog: String = "Source and changelog",
    val reportProblem: String = "Report a problem",

    val passwordImportTitle: String = "Import passwords",
    val passwordImportIntro: String = "Choose how to store this file",
    val importIndividual: String = "Individual credentials (browser CSV)",
    val importArchive: String = "Keep original file as archive",
    val items: String = "Items",
    val importConfirm: String = "Import",

    val tokenUsageTitle: String = "Token usage",
    val dontShowAgain: String = "Don't show this message again",
    val tokenUsageMessage: String = "OfflineOTP records token usage (revealing or copying a token) so " +
        "entries can be sorted by \"Most used\" or \"Last used\".",

    val searchTitle: String = "Search fields",
    val searchIntro: String = "Choose which entry fields match when searching the vault.",
    val searchAccount: String = "Account",
    val searchIssuer: String = "Issuer",
    val searchSelectionError: String = "Select at least one search field.",
    val searchSavedMessage: String = "Search fields updated.",
    /** The one failure sentence every preference write shows when the setting could not be persisted. */
    val settingSaveFailed: String = "Could not save settings. Please try again.",

    val sortTitle: String = "Sort entries",
    val sortSection: String = "Order",
    val sortUnsorted: String = "Unsorted",
    val sortIssuer: String = "Issuer",
    val sortLabel: String = "Account",
    val sortLastUsed: String = "Last used",
    val sortMostUsed: String = "Most used",
    val sortSelected: (String) -> String = { title -> "✓ $title" },
    val sortSaved: (String) -> String = { title -> "Sorted by ${title.lowercase()}" },

    val done: String = "Done",
    val close: String = "Close",
    val ok: String = "OK"
)
