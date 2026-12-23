package com.fairuniversal.offlineotp.ui.portable

/** Apple/portable frame adapter. No token computation, entry ownership, native service or Compose. */
fun portableCardContent(card: PortableCard, state: PortableVaultState, layout: PortableCardLayout,
                        strings: PortableCardStrings = PortableCardStrings()): VaultCardContent {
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
        word = strings.commandWord, description = strings.commandDescription, specialDescription = { key -> when (key) {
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
    val code = VaultCardCodeProjection.from(VaultCardCodeFacts(
        token = card.code.takeIf { card.hasCode }, previousToken = card.previousCode.takeIf { it.isNotEmpty() },
        revealed = card.revealed, isOtp = card.isOtp, pinRequired = card.pinRequired,
        hasCounter = card.counterLabel.isNotEmpty(),
        countdownEligible = card.hasCode && card.showCountdown && card.secondsLeft > 0,
        progress = card.countdownProgress, remainingSeconds = card.secondsLeft,
        expiring = state.highlightExpiringTokens && card.isExpiring,
        // The JVM adapter passes true (its PIN command is reachable without revealing first);
        // the portable default used to leave the content contract host-dependent. Parity is
        // pinned by VaultRenderParityTest (docs/ui-convergence-plan.md, DV-02).
        pinVisibleWhenConcealed = true
    ))
    return VaultCardRenderProjection.project(
        identity = VaultCardIdentityFacts(
            title = title, subtitle = card.subtitle, revealed = card.revealed,
            showThumbnails = state.showThumbnails, detailsVisible = true,
            hideIssuer = state.hiddenTitleEnabled, mark = card.mark, concealedMark = card.concealedTitle,
            // The JVM adapter seeds a blank mark's tile from the entry title; portable cards used
            // to seed from "", so every unbranded entry shared one tile colour here (DV-01).
            fallbackMark = title, fallbackBlankMark = true
        ),
        layout = VaultCardLayoutFacts(
            thumbnailSizeDp = layout.effectiveThumbnailSizeDp(state.customThumbnailSizeDp),
            scrollLabels = state.labelDisplay.scrollLabels, labelSizeSp = state.labelSizeSp.takeIf { it > 0 },
            labelMaxLines = state.labelDisplay.labelMaxLines(layout), verticalPaddingDp = layout.cardVerticalPaddingDp,
            // SharedVaultList already owns the 4 dp top inset, so cards have no per-host outer inset.
            outerVerticalPaddingDp = 0, codeBelowIdentity = layout.codeBelowIdentity
        ),
        details = VaultCardDetailFacts(
            // Keep shared-host wording in one catalogue; the earlier iOS literal ("60s period")
            // differed from the localized Android/desktop formatter ("60 s").
            customPeriodLabel = card.periodSeconds.takeIf { card.hasCustomPeriod }
                ?.let(strings.customPeriod),
            detailLabel = card.visibleDetailLabel().ifEmpty { null },
            // The shared code area already renders countdown/counter status; a second type/time
            // metadata line existed only on iOS and duplicated those values.
            metadataLabel = null,
            metadataWarning = false,
            revealedContent = card.visibleRevealedContent().ifEmpty { null },
            isNote = card.isNote,
            counterText = card.counterLabel.takeIf { card.revealed && it.isNotEmpty() }
                ?.let { PortableCardText.counter(strings.counter, it) },
            pinRequiredLabel = strings.pinRequired,
            noCodeLabel = strings.noCode
        ),
        code = code,
        interactions = VaultCardInteractionFacts(
            onTap = tap(state.tapSingle), onDoubleTap = tap(state.tapDouble), actions = commands
        )
    )
}
