package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableCard
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.portable.PortableCardCommands
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.ui.portable.PortableVaultState
import com.fairuniversal.offlineotp.ui.portable.VaultCardContent
import com.fairuniversal.offlineotp.ui.portable.VaultCardTapProjection
import com.fairuniversal.offlineotp.ui.portable.VaultWordingResolver
import com.fairuniversal.offlineotp.ui.portable.portableCardContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun blankMarkSeedsTheTileFromTheTitleOnBothAdapters() {
        // DV-01: an entry with no artwork mark used to seed its letter tile from "" on iOS and
        // from the entry title on the JVM hosts, so unbranded entries shared one tile colour
        // on the phone and carried per-entry colours elsewhere.
        val jvm = VaultCardState(
            id = 45L, kind = VaultEntryKind.OTP, issuer = "Example", label = "alice",
            thumbnailName = "", token = "123 456", revealed = true
        )
        val portable = PortableCard(
            index = 0, title = "Example", subtitle = "alice", concealedTitle = "alice",
            code = "123 456", previousCode = "", metadata = "TOTP", secondsLeft = 0,
            revealed = true, canStep = false, hasCode = true, mark = "", isOtp = true
        )

        assertParity("Blank mark revealed", jvm, portable)
        assertParity("Blank mark concealed", jvm.copy(revealed = false), portable.copy(revealed = false))
    }

    @Test
    fun motpPinHintMatchesWhenConcealedAndRevealed() {
        // DV-02: the JVM adapter exposed the PIN hint independently of reveal
        // (pinVisibleWhenConcealed); the portable adapter used the default false, so the
        // shared content contract carried a different pinRequired flag per build.
        val jvm = VaultCardState(
            id = 46L, kind = VaultEntryKind.OTP, issuer = "Example", label = "alice",
            thumbnailName = "Example", token = null, pinRequired = true, revealed = false
        )
        val portable = PortableCard(
            index = 0, title = "Example", subtitle = "alice", concealedTitle = "alice",
            code = "", previousCode = "", metadata = "MOTP", secondsLeft = 0,
            revealed = false, canStep = false, hasCode = false, mark = "Example",
            pinRequired = true, isOtp = true
        )

        assertParity("mOTP concealed", jvm, portable)
        assertParity("mOTP revealed", jvm.copy(revealed = true), portable.copy(revealed = true))
    }

    private data class VisibleCommand(
        val key: String, val label: String, val description: String, val enabled: Boolean
    )

    /**
     * Commands every host offers through the shared projection. PRIVACY is JVM-only (Android's
     * per-entry concealment) and MOVE_UP/MOVE_DOWN are portable-only (the JVM hosts reorder with
     * drag handles): recorded as DV-06 in docs/ui-convergence-plan.md, so they are scoped out
     * here explicitly instead of the whole action list being ignored.
     */
    private val hostSpecificCommands = setOf(
        PortableCardCommands.PRIVACY, PortableCardCommands.MOVE_UP, PortableCardCommands.MOVE_DOWN
    )

    private fun visibleCommands(content: VaultCardContent): List<VisibleCommand> =
        content.actions.filterNot { it.key in hostSpecificCommands }
            .map { VisibleCommand(it.key, it.label, it.description, it.enabled) }

    @Test
    fun cardCommandsMatchForEquivalentCapabilities() {
        // DV-03/DV-04: with the same capabilities wired, both adapters must offer the same
        // commands with the same words — in English and in a translated locale.
        val actions = VaultActions(
            onCopyAccount = {}, onCopyPassword = {}, onEnterPin = {}, onNextCounter = {},
            onEditCounter = {}, onViewEmailDetails = {}, onEditEntry = {}
        )
        fun assertCommands(name: String, jvmCard: VaultCardState, portableCard: PortableCard, locale: String = "en") {
            val jvm = vaultCardContent(jvmCard, SharedVaultStrings.of(locale), appearance, actions)
            val portable = portableCardContent(
                portableCard, portableState, PortableCardLayout.DEFAULT,
                VaultWordingResolver.of(locale).surface.card
            )
            assertEquals("$name commands must match on both adapters", visibleCommands(jvm), visibleCommands(portable))
        }

        val jvmOtp = VaultCardState(
            id = 47L, kind = VaultEntryKind.OTP, issuer = "Example", label = "alice",
            thumbnailName = "Example", token = "123 456", revealed = true, copyable = true,
            canCopyAccount = true, canCopyPassword = true
        )
        val portableOtp = PortableCard(
            index = 0, title = "Example", subtitle = "alice", concealedTitle = "alice",
            code = "123 456", previousCode = "", metadata = "TOTP", secondsLeft = 0,
            revealed = true, canStep = false, hasCode = true, mark = "Example",
            canCopy = true, canCopyAccount = true, canCopyPassword = true, isOtp = true
        )
        assertCommands("Revealed OTP", jvmOtp, portableOtp)
        assertCommands("Revealed OTP (de)", jvmOtp, portableOtp, locale = "de")
        assertCommands(
            "Concealed OTP", jvmOtp.copy(revealed = false),
            portableOtp.copy(revealed = false)
        )

        val jvmEmail = VaultCardState(
            id = 48L, kind = VaultEntryKind.EMAILS, issuer = "Example", label = "alice@example.com",
            thumbnailName = "Example", revealed = true, revealedContent = "alice@example.com",
            copyable = true, canCopyAccount = true
        )
        val portableEmail = PortableCard(
            index = 0, title = "Example", subtitle = "alice@example.com",
            concealedTitle = "alice@example.com", code = "", previousCode = "", metadata = "EMAIL",
            secondsLeft = 0, revealed = true, canStep = false, hasCode = false, mark = "Example",
            canCopy = true, canCopyAccount = true, revealedContent = "alice@example.com",
            isEmail = true
        )
        assertCommands("Revealed email", jvmEmail, portableEmail)
        assertCommands("Revealed email (de)", jvmEmail, portableEmail, locale = "de")
    }

    @Test
    fun cardTapPresenceMatchesForEquivalentModes() {
        // DV-05: whether a tap exists is the shared projection's rule on both adapters. The
        // JVM hosts keep tap/doubleTap transport keys (their dispatch re-reads the mode
        // inside the host guard, DV-16); portable hosts emit the semantic key. Presence and
        // the semantic mapping must agree for every mode and copyable state.
        val actions = VaultActions(onCardDoubleTap = {})
        fun assertTapParity(name: String, mode: PortableTapMode, jvmCard: VaultCardState, portableCard: PortableCard) {
            val appearanceForMode = VaultAppearance.from(
                PortableCardDisplayDefaults.selection().copy(tapSingle = mode, tapDouble = mode)
            )
            val jvm = vaultCardContent(jvmCard, SharedVaultStrings.of("en"), appearanceForMode, actions)
            val portable = portableCardContent(
                portableCard,
                portableState.copy(tapSingleName = mode.name, tapDoubleName = mode.name),
                PortableCardLayout.DEFAULT, VaultWordingResolver.of("en").surface.card
            )
            assertEquals("$name single-tap presence", portable.onTap != null, jvm.onTap != null)
            assertEquals("$name double-tap presence", portable.onDoubleTap != null, jvm.onDoubleTap != null)
            if (jvm.onTap != null) assertEquals("$name JVM tap transport key", PortableCardCommands.TAP, jvm.onTap)
            if (jvm.onDoubleTap != null) {
                assertEquals("$name JVM double-tap transport key", PortableCardCommands.DOUBLE_TAP, jvm.onDoubleTap)
            }
            assertEquals(
                "$name portable tap key", VaultCardTapProjection.command(mode, portableCard.canCopy),
                portable.onTap
            )
        }

        val copyableJvm = VaultCardState(
            id = 49L, kind = VaultEntryKind.OTP, issuer = "Example", label = "alice",
            thumbnailName = "Example", token = "123 456", revealed = true, copyable = true
        )
        val copyablePortable = PortableCard(
            index = 0, title = "Example", subtitle = "alice", concealedTitle = "alice",
            code = "123 456", previousCode = "", metadata = "TOTP", secondsLeft = 0,
            revealed = true, canStep = false, hasCode = true, mark = "Example",
            canCopy = true, isOtp = true
        )
        for (mode in PortableTapMode.values()) {
            assertTapParity("copyable $mode", mode, copyableJvm, copyablePortable)
            assertTapParity(
                "uncopyable $mode", mode, copyableJvm.copy(copyable = false),
                copyablePortable.copy(canCopy = false)
            )
        }

        // The transport key still lands on the host's reveal callback in REVEAL mode, via the
        // presenter's no-double-tap fallback (onCardTap null -> onToggleReveal).
        var toggled = false
        dispatchVaultCardCommand(
            copyableJvm, PortableCardCommands.TAP,
            VaultActions(onToggleReveal = { toggled = true })
        )
        assertTrue("JVM tap transport reaches the reveal callback", toggled)
    }
}
