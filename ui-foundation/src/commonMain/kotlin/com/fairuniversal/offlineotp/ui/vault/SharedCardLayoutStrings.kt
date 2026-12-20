package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared card-layout settings dialog.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages sit beside the dialog with the English text as the default, and a host that has translations
 * resolves them. Android renders its own settings screens, so the desktop (no resource bundle) and the
 * Kotlin/Native host render these defaults.
 *
 * Option words are shared on purpose. `Default` labels the layout, the label size and the token grouping;
 * `Nothing`, `Reveal or hide` and `Copy token` label both the single- and the double-tap lists. One field
 * each, because a translator should not be asked for four copies of the same word and be free to make
 * them disagree.
 *
 * Two labels are composed here rather than taken from the `ui-contract` helpers
 * (`PortableCardLayout.thumbnailSizeLabel`, `PortableTapMode.revealTimeoutLabel`): those helpers answer
 * with English of their own (`Default`, `18 dp`, `Stay visible until hidden`, `12s`), which no value in
 * this module can reach. The dialog keeps using the helpers' normalisation and composes the words here,
 * so the default strings are unchanged and the wording is translatable. The helpers themselves still
 * serve other callers with their English and are recorded as remaining work, not migrated by this value.
 */
data class SharedCardLayoutStrings(
    val title: String = "Card layout",
    val note: String = "Choose the Compose vault card layout. Saving keeps your current filter and revealed entries.",

    // Section headings.
    val labelDisplay: String = "Label display",
    val labelSize: String = "Label size",
    val tokenGrouping: String = "Token grouping",
    val singleTap: String = "Single tap on card",
    val doubleTap: String = "Double tap on card",
    val autoHide: String = "Auto-hide revealed codes",
    val thumbnailSize: String = "Thumbnail size",

    // Shared option words.
    val defaultOption: String = "Default",
    val compact: String = "Compact",
    val full: String = "Full",
    val truncate: String = "Truncate",
    val scroll: String = "Scroll",
    val multiline: String = "Multiline",
    val nothing: String = "Nothing",
    val revealOrHide: String = "Reveal or hide",
    val copyToken: String = "Copy token",
    val dontSplit: String = "Don't split",
    val afterTwo: String = "After two characters",
    val afterThree: String = "After three characters",
    val stayVisible: String = "Stay visible until hidden",

    /** @param value the label size in scale-independent pixels. */
    val sp: (Int) -> String = { value -> "$value sp" },
    /** @param value the thumbnail edge in density-independent pixels. */
    val dp: (Int) -> String = { value -> "$value dp" },
    /** @param value the auto-hide delay in seconds. */
    val seconds: (Int) -> String = { value -> "${value}s" },

    // Toggles.
    val hideIssuer: String = "Hide issuer label on cards",
    val showPrevious: String = "Show previous code when revealed",
    val individualCountdowns: String = "Show individual countdown timers",
    val showThumbnails: String = "Show entry thumbnails",
    val highlightExpiring: String = "Highlight expiring codes",
    val hideGlobalBar: String = "Hide global timeout bar",
    val focusSearch: String = "Focus search on unlock",
    val minimizeOnCopy: String = "Minimize window after copying",

    // Status and buttons.
    /** @param label the option's own label, already resolved. */
    val selected: (String) -> String = { label -> "Selected: $label" },
    val saveFailed: String = "Could not save the layout. The current layout has not changed.",
    val saving: String = "Saving…",
    val save: String = "Save",
    val cancel: String = "Cancel"
)
