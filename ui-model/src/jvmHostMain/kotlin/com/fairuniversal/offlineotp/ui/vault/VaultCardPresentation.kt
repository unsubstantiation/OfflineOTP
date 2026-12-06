package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableCardCommands
import com.fairuniversal.offlineotp.ui.portable.VaultCardContent
import com.fairuniversal.offlineotp.ui.portable.VaultCardCommand

/** JVM entry/frame adapter only; the renderer consumes no core enum, entry or callback container. */
fun vaultCardContent(card: VaultCardState, strings: VaultStrings, appearance: VaultAppearance, actions: VaultActions): VaultCardContent {
    val commands = ArrayList<VaultCardCommand>()
    fun command(key: String, label: String, enabled: Boolean = true, longPress: String? = null) {
        commands.add(VaultCardCommand(key, label, "$label for ${card.title}", enabled, longPress))
    }
    if (actions.onTogglePrivacy != null) command(PortableCardCommands.PRIVACY, if (card.detailsVisible) strings.privacyHide else strings.privacyReveal)
    if (card.detailsVisible && (card.hasToken || card.copyable)) command(PortableCardCommands.COPY, if (card.hasToken) strings.copyAction else strings.copyContent, card.copyable)
    if (card.detailsVisible && card.canCopyAccount && actions.onCopyAccount != null) command(PortableCardCommands.COPY_ACCOUNT, strings.copyAccount)
    if (card.detailsVisible && card.canCopyPassword && actions.onCopyPassword != null) command(PortableCardCommands.COPY_PASSWORD, strings.copyPassword)
    if (card.detailsVisible && card.pinRequired && actions.onEnterPin != null) command(PortableCardCommands.PIN, strings.enterPin)
    if (card.detailsVisible && card.counter != null && actions.onNextCounter != null) command(PortableCardCommands.STEP, strings.nextCode, longPress = if (actions.onEditCounter != null) PortableCardCommands.COUNTER else null)
    if ((!card.detailsVisible && actions.onTogglePrivacy == null) || (card.detailsVisible && (card.hasToken || card.kind != VaultEntryKind.OTP)))
        command(PortableCardCommands.REVEAL, if (card.revealed) strings.hideAction else strings.revealAction)
    if (card.detailsVisible && card.revealed && card.kind == VaultEntryKind.EMAILS && actions.onViewEmailDetails != null) command(PortableCardCommands.EMAIL_DETAILS, strings.emailDetails)
    if (card.detailsVisible && card.revealed && actions.onEditEntry != null && (card.kind != VaultEntryKind.PASSWORDS || card.canEditPassword)) command(PortableCardCommands.EDIT, strings.editEntry)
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
        tags = if (card.detailsVisible) card.tags else emptyList(),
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
