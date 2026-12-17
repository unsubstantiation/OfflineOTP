package com.fairuniversal.offlineotp.ui.portable

/**
 * The one table of card-display defaults every build starts from.
 *
 * The renderer was never duplicated — Android, the desktop and the iPhone all mount the same
 * `SharedVaultEntryCard` — but the *inputs* were. Each host kept its own fallback for the same
 * stored preference, so a vault nobody had configured looked like three different apps:
 *
 * * the phone read `pref_label_size_sp` with `settings_default_label_size = 18` sp, while the
 *   desktop treated an unset `ui_label_size_sp` as "no explicit size" and drew the 20 sp title
 *   over a 13 sp account line;
 * * the phone read a 46 dp thumbnail (`settings_default_thumbnail_size`), the desktop fell back
 *   to `PortableCardLayout.DEFAULT`'s 40 dp;
 * * the phone had per-card countdowns **off** (`pref_show_individual_timeouts`), the desktop had
 *   them **on**, so every TOTP card carried a ring and a seconds label on one build only;
 * * the phone's single tap did **nothing** (`settings_default_tap_single = nothing`), the desktop's
 *   revealed the code (`ui_tap_single` fallback `REVEAL`).
 *
 * These are the phone's shipped values — the product defaults — stated once, in the module every
 * host already depends on. A host still owns *reading* its store; it no longer owns *what an
 * unset value means*. `VaultAppearance.from` (JVM hosts) and `portableCardContent` (Apple host)
 * are the only readers that turn a [PortableCardDisplaySelection] into render inputs.
 *
 * A value of `0` in a stored selection keeps its own meaning — "no explicit size", resolved by the
 * mapper, not a fourth default. [thumbnailSizeDp] is what an unset or `0` thumbnail size draws.
 */
object PortableCardDisplayDefaults {
    /** The card layout a vault uses until the user picks another one. */
    val layout: PortableCardLayout = PortableCardLayout.DEFAULT

    /** Issuer prefixes stay visible until the user hides them. */
    const val hideIssuer: Boolean = false

    /** A revealed card keeps showing the previous step's code. */
    const val showPreviousToken: Boolean = true

    /** Codes are grouped in threes; `0` (ungrouped) and `2` remain explicit choices. */
    const val tokenGroupSize: Int = 3

    /**
     * Standard-step countdowns are **off**. A card still shows one for a non-default token step
     * (a 60 s period keeps its ring), which is the shared rule in `VaultCardPolicy.showCountdown`.
     */
    const val showIndividualCountdowns: Boolean = false

    val labelDisplay: PortableLabelDisplay = PortableLabelDisplay.TRUNCATE

    const val showThumbnails: Boolean = true

    /** SP. The phone's `settings_default_label_size`; the desktop used to draw the theme sizes. */
    const val labelSizeSp: Int = 18

    /** Draw a code in the warning colour in its final seconds. */
    const val highlightExpiringTokens: Boolean = true

    /** A single tap does nothing; revealing is the card's own action row. */
    val tapSingle: PortableTapMode = PortableTapMode.NOTHING

    val tapDouble: PortableTapMode = PortableTapMode.NOTHING

    /** The global 30-second rollover bar stays visible. */
    const val hideGlobalTimeout: Boolean = false

    /** `0` = a revealed card stays revealed until the user hides it. */
    const val tapToRevealTimeoutSeconds: Int = 0

    /** DP. The phone's `settings_default_thumbnail_size`; `0` in a selection resolves to this. */
    const val thumbnailSizeDp: Int = 46

    const val focusSearchOnStart: Boolean = false

    const val minimizeOnCopy: Boolean = false

    /** The stored selection a vault nobody has configured carries. */
    fun selection(): PortableCardDisplaySelection = PortableCardDisplaySelection(
        layout = layout,
        hideIssuer = hideIssuer,
        showPreviousToken = showPreviousToken,
        tokenGroupSize = tokenGroupSize,
        showIndividualCountdowns = showIndividualCountdowns,
        labelDisplay = labelDisplay,
        showThumbnails = showThumbnails,
        labelSizeSp = labelSizeSp,
        highlightExpiringTokens = highlightExpiringTokens,
        tapSingle = tapSingle,
        tapDouble = tapDouble,
        hideGlobalTimeout = hideGlobalTimeout,
        tapToRevealTimeoutSeconds = tapToRevealTimeoutSeconds,
        thumbnailSizeDp = thumbnailSizeDp,
        focusSearchOnStart = focusSearchOnStart,
        minimizeOnCopy = minimizeOnCopy
    )
}
