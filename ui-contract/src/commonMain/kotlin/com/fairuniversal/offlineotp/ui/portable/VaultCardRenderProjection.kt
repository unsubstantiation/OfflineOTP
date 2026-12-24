package com.fairuniversal.offlineotp.ui.portable

/** Ephemeral inputs to the common card renderer. Host adapters resolve model types and capabilities;
 * they must not persist these values or use them as vault authority. Strings cannot be zeroized.
 */
class VaultCardIdentityFacts(
    val title: String, val subtitle: String, val revealed: Boolean,
    val showThumbnails: Boolean, val hideIssuer: Boolean,
    val mark: String, val concealedMark: String,
    /** JVM cards use the title as their fallback for empty marks; portable cards supply their own. */
    val fallbackMark: String = "", val fallbackBlankMark: Boolean = false
) {
    override fun toString() = "VaultCardIdentityFacts(redacted)"
}

class VaultCardLayoutFacts(
    val thumbnailSizeDp: Float, val scrollLabels: Boolean, val labelSizeSp: Int?,
    val labelMaxLines: Int, val verticalPaddingDp: Int, val outerVerticalPaddingDp: Int = 0,
    val codeBelowIdentity: Boolean
)

class VaultCardDetailFacts(
    val customPeriodLabel: String? = null, val detailLabel: String? = null,
    val revealedContent: String? = null, val isNote: Boolean = false,
    val counterText: String? = null,
    val pinRequiredLabel: String = PortableCardText.PIN_REQUIRED,
    val noCodeLabel: String = PortableCardText.NO_CODE
) {
    override fun toString() = "VaultCardDetailFacts(redacted)"
}

class VaultCardInteractionFacts(
    val onTap: String?, val onDoubleTap: String?, val actions: List<VaultCardCommand>
)

/**
 * One render-contract assembly for both model adapters.
 *
 * A concealed card shows its name, its account, its artwork and the mask of its code. Everything else
 * it could print waits until the user reveals it. "Hide issuer" additionally withholds the brand from
 * a concealed card, including the fallback tile seed: a hidden brand must not remain visible through
 * its deterministic tile color.
 */
object VaultCardRenderProjection {
    fun project(identity: VaultCardIdentityFacts, layout: VaultCardLayoutFacts,
                details: VaultCardDetailFacts, code: VaultCardCodeProjection,
                interactions: VaultCardInteractionFacts): VaultCardContent {
        val hideMark = identity.hideIssuer && !identity.revealed
        val visibleMark = if (hideMark) identity.concealedMark else identity.mark
        return VaultCardContent(
            // An account name the title already shows is not printed twice.
            title = identity.title, subtitle = identity.subtitle.takeIf { it != identity.title }.orEmpty(),
            revealed = identity.revealed,
            showThumbnail = identity.showThumbnails,
            thumbnailName = if (hideMark) "" else identity.mark,
            tileSeed = if (identity.fallbackBlankMark && visibleMark.isBlank()) identity.fallbackMark else visibleMark,
            thumbnailSizeDp = layout.thumbnailSizeDp, scrollLabels = layout.scrollLabels,
            labelSizeSp = layout.labelSizeSp, labelMaxLines = layout.labelMaxLines,
            verticalPaddingDp = layout.verticalPaddingDp, outerVerticalPaddingDp = layout.outerVerticalPaddingDp,
            codeBelowIdentity = layout.codeBelowIdentity, showCodeArea = code.showCodeArea,
            customPeriodLabel = details.customPeriodLabel.takeIf { identity.revealed },
            detailLabel = details.detailLabel.takeIf { identity.revealed },
            revealedContent = details.revealedContent.takeIf { identity.revealed },
            isNote = details.isNote,
            token = code.token, tokenVisible = code.tokenVisible, expiring = code.expiring,
            previousToken = code.previousToken, showCountdown = code.showCountdown,
            progress = code.progress, remainingSeconds = code.remainingSeconds,
            pinRequired = code.pinRequired, pinRequiredLabel = details.pinRequiredLabel,
            counterText = details.counterText.takeIf { identity.revealed },
            noCodeLabel = details.noCodeLabel,
            onTap = interactions.onTap, onDoubleTap = interactions.onDoubleTap, actions = interactions.actions
        )
    }
}
