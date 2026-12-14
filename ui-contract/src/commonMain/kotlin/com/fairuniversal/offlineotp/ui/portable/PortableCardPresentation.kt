package com.fairuniversal.offlineotp.ui.portable

/** Apple/portable frame adapter. No token computation, entry ownership, native service or Compose. */
fun portableCardContent(card: PortableCard, state: PortableVaultState, layout: PortableCardLayout,
                        strings: PortableCardStrings = PortableCardStrings.current): VaultCardContent {
    val title = card.visibleTitle(state.hiddenTitleEnabled)
    val capabilities = buildSet {
        addAll(setOf(PortableCardCommands.COPY, PortableCardCommands.COPY_ACCOUNT, PortableCardCommands.COPY_PASSWORD,
            PortableCardCommands.PIN, PortableCardCommands.STEP, PortableCardCommands.COUNTER,
            PortableCardCommands.REVEAL, PortableCardCommands.EMAIL_DETAILS, PortableCardCommands.EDIT))
        if (card.canReorder) { add(PortableCardCommands.MOVE_UP); add(PortableCardCommands.MOVE_DOWN) }
    }
    val commands = VaultCardCommandProjection.commands(VaultCardCommandFacts(
        revealed = card.revealed, isOtp = card.isOtp, hasCode = card.hasCode, copyable = card.canCopy,
        account = card.canCopyAccount, password = card.canCopyPassword, pin = card.pinRequired,
        counter = card.canStep, email = card.isEmail, editable = card.canEdit), capabilities, title,
        description = strings.commandDescription, specialDescription = { key -> when (key) {
            PortableCardCommands.MOVE_UP -> strings.moveUp(title)
            PortableCardCommands.MOVE_DOWN -> strings.moveDown(title)
            PortableCardCommands.REVEAL -> strings.revealDescription(title)
            else -> null
        } })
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
        customPeriodLabel = card.customPeriodLabel.ifEmpty { null },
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
