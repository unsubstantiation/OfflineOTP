package com.fairuniversal.offlineotp.ui.portable

/** Apple/portable frame adapter. No token computation, entry ownership, native service or Compose. */
fun portableCardContent(card: PortableCard, state: PortableVaultState, layout: PortableCardLayout,
                        strings: PortableCardStrings = PortableCardStrings.current): VaultCardContent {
    val title = card.visibleTitle(state.hiddenTitleEnabled)
    val commands = ArrayList<VaultCardCommand>()
    fun command(key: String, label: String, description: String = strings.commandDescription(label, title), longPress: String? = null) {
        commands.add(VaultCardCommand(key, label, description, longPress = longPress))
    }
    // The row is in the order the phone and the desktop already draw it: the actions that hand over
    // the entry's secrets first, then the step, then the reveal toggle, then the editor. This list
    // used to be built in the mirror order, so an iPhone card offered Reveal where the other two
    // hosts offered Copy.
    // The Apple card has no drag handle, so its reorder pair leads the row in place of one.
    if (card.canReorder) { command(PortableCardCommands.MOVE_UP, "Move up", strings.moveUp(title)); command(PortableCardCommands.MOVE_DOWN, "Move down", strings.moveDown(title)) }
    if (card.canCopy) command(PortableCardCommands.COPY, if (card.hasCode) "Copy Token" else "Copy")
    if (card.canCopyAccount) command(PortableCardCommands.COPY_ACCOUNT, "Copy Account")
    if (card.canCopyPassword) command(PortableCardCommands.COPY_PASSWORD, "Copy Password")
    if (card.pinRequired) command(PortableCardCommands.PIN, "Enter PIN")
    if (card.canStep) command(PortableCardCommands.STEP, "Next code", longPress = PortableCardCommands.COUNTER)
    command(PortableCardCommands.REVEAL, if (card.revealed) "Hide" else "Reveal", strings.revealDescription(title))
    if (card.isEmail && card.revealed) command(PortableCardCommands.EMAIL_DETAILS, "Connection details")
    if (card.revealed) command(PortableCardCommands.EDIT, "Edit")
    fun tap(mode: PortableTapMode): String? = when (mode) {
        PortableTapMode.REVEAL -> PortableCardCommands.REVEAL
        PortableTapMode.COPY -> if (card.canCopy) PortableCardCommands.COPY else null
        PortableTapMode.NOTHING -> null
    }
    return VaultCardContent(
        title = title, subtitle = card.subtitle, revealed = card.revealed,
        showThumbnail = state.showThumbnails,
        thumbnailName = if (card.revealed || !state.hiddenTitleEnabled) card.mark else "",
        tileSeed = card.visibleMark(state.hiddenTitleEnabled), thumbnailSizeDp = layout.effectiveThumbnailSizeDp(state.customThumbnailSizeDp),
        scrollLabels = state.labelDisplay.scrollLabels, labelSizeSp = state.labelSizeSp.takeIf { it > 0 },
        labelMaxLines = state.labelDisplay.labelMaxLines(layout), verticalPaddingDp = layout.cardVerticalPaddingDp,
        outerVerticalPaddingDp = 4, codeBelowIdentity = layout.codeBelowIdentity,
        showCodeArea = VaultCardContent.showsCodeArea(
            hasCode = card.hasCode, isOtp = card.isOtp, revealed = card.revealed,
            pinRequired = card.pinRequired, hasCounter = card.counterLabel.isNotEmpty()
        ),
        tags = if (card.revealed) card.tags else emptyList(), customPeriodLabel = card.customPeriodLabel.ifEmpty { null },
        detailLabel = card.visibleDetailLabel().ifEmpty { null }, metadataLabel = card.metadata,
        metadataWarning = state.highlightExpiringTokens && card.isExpiring && card.revealed,
        revealedContent = card.visibleRevealedContent().ifEmpty { null }, isNote = card.isNote,
        // The code is passed whether or not it is revealed: `VaultCardContent` conceals it, and a
        // fixed placeholder here drew six dots for every code shape there is.
        token = card.code.takeIf { card.hasCode },
        tokenVisible = card.revealed && card.hasCode, expiring = state.highlightExpiringTokens && card.isExpiring,
        previousToken = card.previousCode.takeIf { card.revealed && card.hasCode && it.isNotEmpty() },
        showCountdown = card.hasCode && card.showCountdown && card.secondsLeft > 0,
        progress = card.countdownProgress, remainingSeconds = card.secondsLeft,
        pinRequired = card.pinRequired && card.revealed,
        // `counterLabel` is the counter's own text; the line's wording and format are shared.
        counterText = card.counterLabel.takeIf { card.revealed && it.isNotEmpty() }
            ?.let { PortableCardText.counter(PortableCardText.COUNTER, it) },
        onTap = tap(state.tapSingle), onDoubleTap = tap(state.tapDouble), actions = commands
    )
}
