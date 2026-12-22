package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableCard
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableVaultState
import com.fairuniversal.offlineotp.ui.portable.VaultCardContent
import com.fairuniversal.offlineotp.ui.portable.VaultWordingResolver
import com.fairuniversal.offlineotp.ui.portable.portableCardContent
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Deterministic synthetic fixtures for the two host adapters that feed the shared Compose renderer.
 * Android/desktop use [vaultCardContent]; iOS uses [portableCardContent]. These checks compare the
 * visible card contract, not pixels; platform Compose/device capture remains a separate acceptance step.
 */
class VaultRenderParityTest {
    private data class VisibleCard(
        val title: String,
        val subtitle: String,
        val revealed: Boolean,
        val showThumbnail: Boolean,
        val thumbnailName: String,
        val tileSeed: String,
        val thumbnailSizeDp: Float,
        val scrollLabels: Boolean,
        val labelSizeSp: Int?,
        val labelMaxLines: Int,
        val verticalPaddingDp: Int,
        val outerVerticalPaddingDp: Int,
        val codeBelowIdentity: Boolean,
        val showCodeArea: Boolean,
        val customPeriodLabel: String?,
        val detailLabel: String?,
        val metadataLabel: String?,
        val metadataWarning: Boolean,
        val revealedContent: String?,
        val isNote: Boolean,
        val token: String?,
        val tokenVisible: Boolean,
        val expiring: Boolean,
        val previousToken: String?,
        val showCountdown: Boolean,
        val progress: Float,
        val remainingSeconds: Int,
        val showSecondsText: Boolean,
        val pinRequired: Boolean,
        val pinRequiredLabel: String,
        val counterText: String?,
        val noCodeLabel: String
    )

    private val appearance = VaultAppearance.from(PortableCardDisplayDefaults.selection())
    private val portableState = PortableVaultState.EMPTY.copy(
        highlightExpiringTokens = appearance.expiringSeconds > 0
    )

    private fun visible(content: VaultCardContent) = VisibleCard(
        title = content.title,
        subtitle = content.subtitle,
        revealed = content.revealed,
        showThumbnail = content.showThumbnail,
        thumbnailName = content.thumbnailName,
        tileSeed = content.tileSeed,
        thumbnailSizeDp = content.thumbnailSizeDp,
        scrollLabels = content.scrollLabels,
        labelSizeSp = content.labelSizeSp,
        labelMaxLines = content.labelMaxLines,
        verticalPaddingDp = content.verticalPaddingDp,
        outerVerticalPaddingDp = content.outerVerticalPaddingDp,
        codeBelowIdentity = content.codeBelowIdentity,
        showCodeArea = content.showCodeArea,
        customPeriodLabel = content.customPeriodLabel,
        detailLabel = content.detailLabel,
        metadataLabel = content.metadataLabel,
        metadataWarning = content.metadataWarning,
        revealedContent = content.revealedContent,
        isNote = content.isNote,
        token = content.token,
        tokenVisible = content.tokenVisible,
        expiring = content.expiring,
        previousToken = content.previousToken,
        showCountdown = content.showCountdown,
        progress = content.progress,
        remainingSeconds = content.remainingSeconds,
        showSecondsText = content.showSecondsText,
        pinRequired = content.pinRequired,
        pinRequiredLabel = content.pinRequiredLabel,
        counterText = content.counterText,
        noCodeLabel = content.noCodeLabel
    )

    private fun assertParity(
        name: String,
        jvmCard: VaultCardState,
        portableCard: PortableCard,
        locale: String = "en",
        appearanceOverride: VaultAppearance? = null,
        stateOverride: PortableVaultState? = null,
        cardLayout: PortableCardLayout = PortableCardLayout.DEFAULT
    ) {
        val jvmStrings = SharedVaultStrings.of(locale)
        val portableWords = VaultWordingResolver.of(locale).surface.card
        val jvm = vaultCardContent(jvmCard, jvmStrings, appearanceOverride ?: appearance, VaultActions())
        val portable = portableCardContent(
            portableCard, stateOverride ?: portableState, cardLayout, portableWords
        )
        assertEquals("$name must feed the same visible card values to SharedVaultEntryCard", visible(jvm), visible(portable))
    }

    @Test
    fun customPeriodOtpMatchesForRevealedAndUnrevealedCards() {
        val jvmCard = VaultCardState(
            id = 41L,
            kind = VaultEntryKind.OTP,
            issuer = "Example",
            label = "alice",
            thumbnailName = "Example",
            token = "123 456",
            previousToken = "654 321",
            remainingSeconds = 5,
            progress = 5f / 60f,
            expiring = true,
            revealed = true,
            detailsVisible = true,
            detailLabel = "Account details",
            showCountdown = true,
            customPeriodSeconds = 60
        )
        val portableCard = PortableCard(
            index = 0,
            title = "Example",
            subtitle = "alice",
            concealedTitle = "alice",
            code = "123 456",
            previousCode = "654 321",
            metadata = "TOTP",
            secondsLeft = 5,
            revealed = true,
            canStep = false,
            hasCode = true,
            mark = "Example",
            detailLabel = "Account details",
            periodSeconds = 60,
            showCountdown = true,
            isOtp = true
        )

        assertParity("Revealed 60-second TOTP", jvmCard, portableCard)
        assertParity("Unrevealed 60-second TOTP", jvmCard.copy(revealed = false), portableCard.copy(revealed = false))
        assertParity("German custom-period wording", jvmCard, portableCard, locale = "de-DE")
        assertParity("English fallback custom-period wording", jvmCard, portableCard, locale = "zz-ZZ")
    }

    @Test
    fun everyLayoutAndLabelModeFeedsTheSameVisibleCardGeometry() {
        val jvm = VaultCardState(
            id = 44L, kind = VaultEntryKind.OTP, issuer = "Example", label = "a deliberately long synthetic account label",
            thumbnailName = "Example", token = "123 456", revealed = true, showCountdown = true,
            remainingSeconds = 12, progress = 0.4f
        )
        val portable = PortableCard(
            index = 0, title = "Example", subtitle = "a deliberately long synthetic account label",
            concealedTitle = "a deliberately long synthetic account label", code = "123 456", previousCode = "",
            metadata = "TOTP", secondsLeft = 12, revealed = true, canStep = false, hasCode = true,
            mark = "Example", isOtp = true, showCountdown = true
        )

        for (layout in PortableCardLayout.values()) {
            for (labelDisplay in PortableLabelDisplay.values()) {
                val selection = PortableCardDisplayDefaults.selection().copy(
                    layout = layout,
                    labelDisplay = labelDisplay,
                    labelSizeSp = 22,
                    thumbnailSizeDp = 48
                )
                val mappedAppearance = VaultAppearance.from(selection)
                val mappedState = portableState.copy(
                    labelDisplayName = labelDisplay.name,
                    labelSizeSp = 22,
                    customThumbnailSizeDp = 48
                )
                assertParity(
                    "${layout.name}/${labelDisplay.name}", jvm, portable,
                    appearanceOverride = mappedAppearance,
                    stateOverride = mappedState,
                    cardLayout = layout
                )
            }
        }
    }

    @Test
    fun revealedHotpCounterMatchesOnBothAdapters() {
        val jvm = VaultCardState(
            id = 42L, kind = VaultEntryKind.OTP, issuer = "Example", label = "alice",
            thumbnailName = "Example", token = "123 456", counter = 42L, revealed = true,
            copyable = true, showCountdown = false
        )
        val portable = PortableCard(
            index = 0, title = "Example", subtitle = "alice", concealedTitle = "alice",
            code = "123 456", previousCode = "", metadata = "HOTP", secondsLeft = 0,
            revealed = true, canStep = true, hasCode = true, mark = "Example",
            counterLabel = "42", isOtp = true
        )

        assertParity("Revealed HOTP counter", jvm, portable)
        assertParity("Unrevealed HOTP counter", jvm.copy(revealed = false), portable.copy(revealed = false))
    }

    @Test
    fun revealedAndConcealedNoteContentMatchesOnBothAdapters() {
        val jvm = VaultCardState(
            id = 43L, kind = VaultEntryKind.NOTES, issuer = "Example", label = "alice",
            thumbnailName = "Example", revealed = true, revealedContent = "Synthetic note body",
            copyable = true
        )
        val portable = PortableCard(
            index = 0, title = "Example", subtitle = "alice", concealedTitle = "alice",
            code = "", previousCode = "", metadata = "NOTE", secondsLeft = 0,
            revealed = true, canStep = false, hasCode = false, mark = "Example",
            revealedContent = "Synthetic note body", isNote = true, isOtp = false
        )

        assertParity("Revealed note", jvm, portable)
        assertParity("Concealed note", jvm.copy(revealed = false), portable.copy(revealed = false))
    }
}
