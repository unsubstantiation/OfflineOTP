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
        } })
    return VaultCardContent(
        title = card.title, subtitle = card.subtitle, revealed = card.revealed,
        showThumbnail = appearance.showThumbnails && card.detailsVisible,
        thumbnailName = if (appearance.showIssuer || card.revealed) card.thumbnailName else "",
        tileSeed = card.thumbnailName.ifBlank { card.title }, thumbnailSizeDp = appearance.thumbnailSizeDp,
        scrollLabels = appearance.scrollLabels, labelSizeSp = appearance.labelSizeSp, labelMaxLines = appearance.labelMaxLines,
        verticalPaddingDp = appearance.cardVerticalPaddingDp, codeBelowIdentity = appearance.codeBelowIdentity,
        showCodeArea = VaultCardContent.showsCodeArea(
            hasCode = card.token != null, isOtp = card.kind == VaultEntryKind.OTP, revealed = card.revealed,
            pinRequired = card.pinRequired, hasCounter = card.counter != null
        ),

        customPeriodLabel = card.customPeriodSeconds?.takeIf { card.detailsVisible }?.let { strings.customPeriod(it) },
        detailLabel = card.detailLabel?.takeIf { card.detailsVisible }, revealedContent = card.revealedContent?.takeIf { card.detailsVisible },
        isNote = card.kind == VaultEntryKind.NOTES,
        // The render contract conceals a card that is not visible; masking here as well was a second
        // rule with a second character to keep in step.
        token = card.token, tokenVisible = card.tokenVisible,
        expiring = card.showsExpiry, previousToken = card.previousToken,
        showCountdown = card.hasCountdown && card.showCountdown, progress = card.progress ?: 0f, remainingSeconds = card.remainingSeconds ?: 0,
        pinRequired = card.pinRequired, pinRequiredLabel = strings.pinRequired, counterText = card.counter?.let { strings.counterText(it.toString()) },
        noCodeLabel = strings.noCode, onTap = PortableCardCommands.TAP, onDoubleTap = if (actions.onCardDoubleTap != null) PortableCardCommands.DOUBLE_TAP else null, actions = commands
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
