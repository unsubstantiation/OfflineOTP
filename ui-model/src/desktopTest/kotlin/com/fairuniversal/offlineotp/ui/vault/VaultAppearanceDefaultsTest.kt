package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.domain.OtpTiming
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The convergence guard for the two JVM hosts.
 *
 * Android (`AndroidVaultController.composeAppearance`) and the desktop (`ComposeMain`'s presenter
 * seed) both start a session with `VaultAppearance.from(<the stored selection>)`. Each host still
 * owns its store — `Settings.currentCardDisplaySelection` on the phone, `VaultController.saved*()` on
 * the desktop — so the two can only stay equal if every stored fallback is
 * [PortableCardDisplayDefaults] and the mapper reads nothing else. These assertions fail the moment
 * one host grows a default of its own again: a fresh vault would draw another app's card.
 */
class VaultAppearanceDefaultsTest {
    @Test
    fun aFreshAppearanceIsTheSharedTable() {
        val fresh = VaultAppearance()
        assertTrue(fresh.showThumbnails)
        assertEquals(PortableCardDisplayDefaults.labelSizeSp, fresh.labelSizeSp)
        assertEquals(PortableCardDisplayDefaults.thumbnailSizeDp.toFloat(), fresh.thumbnailSizeDp, 0f)
        assertEquals(Constants.CardLayouts.DEFAULT, fresh.cardLayout)
        assertEquals(Constants.LabelDisplay.TRUNCATE, fresh.labelDisplay)
        assertEquals(PortableCardDisplayDefaults.tokenGroupSize, fresh.tokenGroupSize)
        assertTrue(fresh.groupTokens)
        assertTrue(fresh.showIssuer)
        assertTrue(fresh.showPreviousToken)
        assertFalse(fresh.showIndividualCountdowns)
        assertFalse("standard-step countdowns are off by default", fresh.showIndividualCountdowns)
        assertFalse(fresh.hideGlobalTimeout)
        assertFalse(fresh.focusSearchOnStart)
        assertFalse("a tap-to-reveal vault is the user's choice, not the default", fresh.hideCountdownWhenMasked)
        assertEquals(OtpTiming.EXPIRY_WARNING_SECONDS, fresh.expiringSeconds)
        // The phone has no toolbar migration switch; the vault screen's chrome is always on.
        assertTrue(fresh.showControls)
    }

    @Test
    fun theMapperOfTheSharedSelectionIsTheAppearanceDefault() {
        // Both hosts pass the stored selection through the mapper, and a vault nobody configured
        // carries exactly this selection. Mapping it must reproduce the default the other host draws.
        assertEquals(VaultAppearance(), VaultAppearance.from(PortableCardDisplayDefaults.selection()))
    }

    @Test
    fun aZeroInTheSelectionKeepsTheStoredMeaningRatherThanBecomingAFourthDefault() {
        val defaults = PortableCardDisplayDefaults.selection()
        // The phone sends `0` for "no explicit label size" (`normalizeLabelSizeSp`), which is the
        // theme's sizes; the desktop's controller does the same. It is not 18 taken as a floor.
        assertNull(VaultAppearance.from(defaults.copy(labelSizeSp = 0)).labelSizeSp)
        assertEquals(18, VaultAppearance.from(defaults.copy(labelSizeSp = 18)).labelSizeSp)
        // The phone sends `0` when the stored thumbnail is its own default; both hosts then draw the
        // product default rather than the layout's private geometry.
        assertEquals(
            PortableCardDisplayDefaults.thumbnailSizeDp.toFloat(),
            VaultAppearance.from(defaults.copy(thumbnailSizeDp = 0)).thumbnailSizeDp,
            0f
        )
        assertEquals(48f, VaultAppearance.from(defaults.copy(thumbnailSizeDp = 48)).thumbnailSizeDp, 0f)
    }

    @Test
    fun theMapperOwnsTheFieldsTheHostsUsedToForget() {
        val defaults = PortableCardDisplayDefaults.selection()
        // Tap-to-reveal masks the countdown: the phone always passed this, the desktop host never did.
        assertTrue(VaultAppearance.from(defaults.copy(tapSingle = PortableTapMode.REVEAL)).hideCountdownWhenMasked)
        assertTrue(VaultAppearance.from(defaults.copy(tapDouble = PortableTapMode.REVEAL)).hideCountdownWhenMasked)
        assertFalse(VaultAppearance.from(defaults.copy(tapSingle = PortableTapMode.COPY)).hideCountdownWhenMasked)
        // Highlighting off is the -1 window the engine and the iPhone also read.
        assertEquals(-1, VaultAppearance.from(defaults.copy(highlightExpiringTokens = false)).expiringSeconds)
        // A stored `null` group size and the default three group the same way.
        assertEquals(
            PortableCardDisplayDefaults.tokenGroupSize,
            VaultAppearance.from(defaults.copy(tokenGroupSize = null)).tokenGroupSize
        )
        assertFalse(VaultAppearance.from(defaults.copy(tokenGroupSize = 0)).groupTokens)
        // The renderer geometry follows the selection's layout and label display, not a host default.
        val full = VaultAppearance.from(
            defaults.copy(layout = PortableCardLayout.FULL, labelDisplay = PortableLabelDisplay.MULTILINE)
        )
        assertEquals(Constants.CardLayouts.FULL, full.cardLayout)
        assertTrue(full.codeBelowIdentity)
        assertEquals(10, full.labelMaxLines)
    }
}
