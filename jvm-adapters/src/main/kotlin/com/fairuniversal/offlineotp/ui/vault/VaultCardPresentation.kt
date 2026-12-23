package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.ui.portable.VaultCardContent
import com.fairuniversal.offlineotp.ui.portable.VaultCardCommand

/** JVM entry/frame adapter only; the renderer consumes no core enum, entry or callback container. */
fun vaultCardContent(card: VaultCardState, strings: VaultStrings, appearance: VaultAppearance, actions: VaultActions): VaultCardContent {
    val capabilities = buildSet {
        add(PortableCardCommands.COPY); add(PortableCardCommands.REVEAL)
        if (actions.onTogglePrivacy != null) add(PortableCardCommands.PRIVACY)
        if (actions.onCopyAccount != null) add(PortableCardCommands.COPY_ACCOUNT)
        if (actions.onCopyPassword != null) add(PortableCardCommands.COPY_PASSWORD)
        if (actions.onEnterPin != null) add(PortableCardCommands.PIN)
        if (actions.onNextCounter != null) add(PortableCardCommands.STEP)
        if (actions.onEditCounter != null) add(PortableCardCommands.COUNTER)
        if (actions.onViewEmailDetails != null) add(PortableCardCommands.EMAIL_DETAILS)
        if (actions.onEditEntry != null) add(PortableCardCommands.EDIT)
    }
    val commands = VaultCardCommandProjection.commands(VaultCardCommandFacts(
        detailsVisible = card.detailsVisible, revealed = card.revealed, isOtp = card.kind == VaultEntryKind.OTP,
        hasCode = card.hasToken, copyable = card.copyable, account = card.canCopyAccount, password = card.canCopyPassword,
        pin = card.pinRequired, counter = card.counter != null, email = card.kind == VaultEntryKind.EMAILS,
        editable = card.kind != VaultEntryKind.PASSWORDS || card.canEditPassword), capabilities, card.title,
        word = { word -> when (word) {
            VaultCardCommandWord.PRIVACY_HIDE -> strings.privacyHide
            VaultCardCommandWord.PRIVACY_REVEAL -> strings.privacyReveal
            VaultCardCommandWord.COPY_TOKEN -> strings.copyAction
            VaultCardCommandWord.COPY_CONTENT -> strings.copyContent
            VaultCardCommandWord.COPY_ACCOUNT -> strings.copyAccount
            VaultCardCommandWord.COPY_PASSWORD -> strings.copyPassword
            VaultCardCommandWord.PIN -> strings.enterPin
            VaultCardCommandWord.STEP -> strings.nextCode
            VaultCardCommandWord.HIDE -> strings.hideAction
            VaultCardCommandWord.REVEAL -> strings.revealAction
            VaultCardCommandWord.EMAIL_DETAILS -> strings.emailDetails
            VaultCardCommandWord.EDIT -> strings.editEntry
            VaultCardCommandWord.MOVE_UP, VaultCardCommandWord.MOVE_DOWN -> word.fallback
        } },
        // The portable adapter already special-cases this description; the JVM default was the
        // generic "label for title" sentence, so the same button was announced differently
        // per build (DV-04).
        specialDescription = { key ->
            if (key == PortableCardCommands.REVEAL) strings.revealDescription(card.title) else null
        })
    val code = VaultCardCodeProjection.from(VaultCardCodeFacts(
        token = card.token, previousToken = card.previousToken, revealed = card.revealed,
        isOtp = card.kind == VaultEntryKind.OTP, pinRequired = card.pinRequired,
        hasCounter = card.counter != null, countdownEligible = card.hasCountdown && card.showCountdown,
        progress = card.progress ?: 0f, remainingSeconds = card.remainingSeconds ?: 0,
        expiring = card.showsExpiry, pinVisibleWhenConcealed = true
    ))
    return VaultCardRenderProjection.project(
        identity = VaultCardIdentityFacts(
            title = card.title, subtitle = card.subtitle, revealed = card.revealed,
            showThumbnails = appearance.showThumbnails, detailsVisible = card.detailsVisible,
            hideIssuer = !appearance.showIssuer, mark = card.thumbnailName,
            concealedMark = PortableVaultWording.concealedTitle(card.label),
            fallbackMark = card.title, fallbackBlankMark = true
        ),
        layout = VaultCardLayoutFacts(
            thumbnailSizeDp = appearance.thumbnailSizeDp, scrollLabels = appearance.scrollLabels,
            labelSizeSp = appearance.labelSizeSp, labelMaxLines = appearance.labelMaxLines,
            verticalPaddingDp = appearance.cardVerticalPaddingDp, codeBelowIdentity = appearance.codeBelowIdentity
        ),
        details = VaultCardDetailFacts(
            customPeriodLabel = card.customPeriodSeconds?.takeIf { card.detailsVisible }?.let { strings.customPeriod(it) },
            detailLabel = card.detailLabel?.takeIf { card.detailsVisible },
            revealedContent = card.revealedContent?.takeIf { card.detailsVisible },
            isNote = card.kind == VaultEntryKind.NOTES, pinRequiredLabel = strings.pinRequired,
            counterText = card.counter?.let { strings.counterText(it.toString()) }, noCodeLabel = strings.noCode
        ),
        code = code,
        interactions = VaultCardInteractionFacts(
            // Transport keys stay tap/doubleTap: JVM dispatch re-reads the mode inside the host's
            // guard (Android also performs its specialised copy gestures there, DV-16). Whether a
            // tap exists at all is the shared projection's rule, so NOTHING-mode cards are not
            // clickable on any build (DV-05).
            onTap = if (VaultCardTapProjection.isActive(appearance.tapSingle, card.copyable))
                PortableCardCommands.TAP else null,
            onDoubleTap = if (actions.onCardDoubleTap != null &&
                VaultCardTapProjection.isActive(appearance.tapDouble, card.copyable))
                PortableCardCommands.DOUBLE_TAP else null,
            actions = commands
        )
    )
}

fun dispatchVaultCardCommand(card: VaultCardState, key: String, actions: VaultActions) {
    when (key) {
        PortableCardCommands.TAP -> (actions.onCardTap ?: actions.onToggleReveal)(card)
        PortableCardCommands.DOUBLE_TAP -> actions.onCardDoubleTap?.invoke(card)
        PortableCardCommands.PRIVACY -> actions.onTogglePrivacy?.invoke(card)
        PortableCardCommands.COPY -> actions.onCopyToken(card)
        PortableCardCommands.COPY_ACCOUNT -> actions.onCopyAccount?.invoke(card)
        PortableCardCommands.COPY_PASSWORD -> actions.onCopyPassword?.invoke(card)
        PortableCardCommands.PIN -> actions.onEnterPin?.invoke(card)
        PortableCardCommands.STEP -> actions.onNextCounter?.invoke(card)
        PortableCardCommands.COUNTER -> actions.onEditCounter?.invoke(card)
        PortableCardCommands.REVEAL -> actions.onToggleReveal(card)
        PortableCardCommands.EMAIL_DETAILS -> actions.onViewEmailDetails?.invoke(card)
        PortableCardCommands.EDIT -> actions.onEditEntry?.invoke(card)
    }
}
