package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.Constants.CardLayouts
import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopLayoutSettingsTest {
    private fun state() = DesktopVaultState(SecretKeySpec(ByteArray(32) { 1 }, "AES"))
    private fun selection(layout: CardLayouts = CardLayouts.DEFAULT) = PortableCardDisplaySelection(
        PortableCardLayout.valueOf(layout.name), false, true, null, true, PortableLabelDisplay.TRUNCATE,
        true, 0, true, PortableTapMode.REVEAL, PortableTapMode.NOTHING)
    @Test fun completePortableDisplayProjectionPreservesEveryFieldAndEnumVariant() {
        val state = state()
        val dir = Files.createTempDirectory("display-projection-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        try {
            for (layout in CardLayouts.values()) for (label in com.fairuniversal.offlineotp.Utilities.Constants.LabelDisplay.values()) {
                val stored = selection(layout).copy(hideIssuer = true, showPreviousToken = false, tokenGroupSize = 2,
                    showIndividualCountdowns = false, labelDisplay = PortableLabelDisplay.valueOf(label.name),
                    showThumbnails = false, labelSizeSp = 20, highlightExpiringTokens = false,
                    tapSingle = PortableTapMode.COPY, tapDouble = PortableTapMode.REVEAL,
                    hideGlobalTimeout = true, tapToRevealTimeoutSeconds = 30, thumbnailSizeDp = 64,
                    focusSearchOnStart = true, minimizeOnCopy = true)
                assertTrue(controller.trySaveCardDisplaySelection(stored))
                val settings = DesktopLayoutSettings.from(state, controller)
                settings.open()
                val projected = settings.pending!!.displaySelection
                assertEquals(layout.name, projected.layout.name)
                assertEquals(label.name, projected.labelDisplay.name)
                assertTrue(projected.hideIssuer); assertFalse(projected.showPreviousToken)
                assertEquals(2, projected.tokenGroupSize); assertFalse(projected.showIndividualCountdowns)
                assertFalse(projected.showThumbnails); assertEquals(20, projected.labelSizeSp)
                assertFalse(projected.highlightExpiringTokens)
                assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY, projected.tapSingle)
                assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL, projected.tapDouble)
                assertTrue(projected.hideGlobalTimeout); assertEquals(30, projected.tapToRevealTimeoutSeconds)
                assertEquals(64, projected.thumbnailSizeDp); assertTrue(projected.focusSearchOnStart)
                assertTrue(projected.minimizeOnCopy)
                settings.close()
            }
        } finally { state.lock(); dir.deleteRecursively() }
    }

    @Test fun saveAppliesOnlyAfterPersistenceAndCancelDoesNotWrite() {
        val state = state(); var writes = 0; var stored = selection(); var live = stored
        val settings = DesktopLayoutSettings(state, { stored }, { stored = it; writes++; true })
        try {
            settings.open(); settings.dismiss(settings.pending!!); assertEquals(0, writes)
            settings.open(); val request = settings.pending!!
            assertTrue(settings.submit(request, selection(CardLayouts.FULL), { true }) { assertEquals(it, stored); live = it })
            assertEquals(PortableCardLayout.FULL, live.layout); assertEquals(1, writes)
            assertFalse(settings.submit(request, selection(CardLayouts.COMPACT), { true }) { live = it })
        } finally { settings.close(); state.lock() }
    }
    @Test fun failedExpiredStaleAndLockedRequestsDoNotApply() {
        val state = state(); var active = true; var apply = 0; var fail = true
        val settings = DesktopLayoutSettings(state, { selection() }, {
            if (fail) false else { active = false; true }
        })
        try {
            settings.open(); val old = settings.pending!!; settings.open(); val request = settings.pending!!
            assertFalse(settings.submit(old, selection(CardLayouts.FULL), { true }) { apply++ })
            assertFalse(settings.submit(request, selection(CardLayouts.FULL), { active }) { apply++ })
            assertTrue(request.failed)
            fail = false
            assertFalse(settings.submit(request, selection(CardLayouts.FULL), { active }) { apply++ })
            assertEquals(0, apply)
            state.lock()
            assertFalse(settings.submit(request, selection(CardLayouts.FULL), { true }) { apply++ })
            settings.close(); settings.open(); assertTrue(settings.pending == null)
        } finally { settings.close(); state.lock() }
    }
    @Test fun replacingTheKeyBeforeOrAfterLazyFlowCreationRevokesTheOpenRequest() {
        for (createFlowFirst in listOf(false, true)) {
            val state = state(); var writes = 0; var applies = 0
            val settings = DesktopLayoutSettings(state, { selection() }, { writes++; true })
            try {
                settings.open(); val request = settings.pending!!
                if (createFlowFirst) settings.flow(request) { true }
                state.updateKey(SecretKeySpec(ByteArray(32) { 2 }, "AES"))
                assertFalse(settings.submit(request, selection(CardLayouts.FULL), { true }) { applies++ })
                assertEquals(0, writes); assertEquals(0, applies)
                assertFalse(request.failed)
                settings.open()
                assertTrue(settings.submit(settings.pending!!, selection(CardLayouts.COMPACT), { true }) { applies++ })
                assertEquals(1, writes); assertEquals(1, applies)
            } finally { settings.close(); state.lock() }
        }
    }

    @Test fun controllerReopensSavedLayoutDefaultsInvalidAndRollsBackFailedWrite() {
        val dir = Files.createTempDirectory("compose-layout-").toFile()
        val storage = DesktopStorage.open(dir)
        val controller = VaultController(storage)
        try {
            assertEquals(CardLayouts.DEFAULT, controller.savedCardLayout())
            assertTrue(controller.trySaveCardLayout(CardLayouts.COMPACT))
            assertEquals(CardLayouts.COMPACT, VaultController(DesktopStorage.open(dir)).savedCardLayout())
            storage.preferences.putString(PreferencesExport.UI_CARD_LAYOUT, "unknown")
            assertEquals(CardLayouts.DEFAULT, controller.savedCardLayout())
            assertTrue(controller.trySaveCardLayout(CardLayouts.FULL))
            dir.deleteRecursively(); dir.writeText("not a directory")
            assertFalse(controller.trySaveCardLayout(CardLayouts.COMPACT))
            assertEquals(CardLayouts.FULL, controller.savedCardLayout())
        } finally { dir.deleteRecursively() }
    }

    @Test fun hideIssuerPersistsAndAppliesTogetherWithCardLayout() {
        val dir = Files.createTempDirectory("compose-hide-issuer-").toFile()
        val storage = DesktopStorage.open(dir)
        val controller = VaultController(storage)
        val state = state()
        try {
            assertFalse(controller.savedHideIssuer())
            val settings = DesktopLayoutSettings.from(state, controller)
            settings.open()
            val req = settings.pending!!
            assertFalse(req.displaySelection.hideIssuer)
            var appliedLayout = CardLayouts.DEFAULT
            var appliedHide = false
            assertTrue(settings.submit(req, req.displaySelection.copy(layout = PortableCardLayout.COMPACT, hideIssuer = true), { true }) { saved ->
                appliedLayout = CardLayouts.valueOf(saved.layout.name)
                appliedHide = saved.hideIssuer
            })
            assertEquals(CardLayouts.COMPACT, appliedLayout)
            assertTrue(appliedHide)
            val reopened = VaultController(DesktopStorage.open(dir))
            assertEquals(CardLayouts.COMPACT, reopened.savedCardLayout())
            assertTrue(reopened.savedHideIssuer())
            storage.preferences.putString(PreferencesExport.UI_HIDE_ISSUER, "invalid")
            assertFalse(controller.savedHideIssuer())
            settings.close()
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

    @Test fun displayAndSearchSettingsPersistAndRoundTrip() {
        val dir = Files.createTempDirectory("compose-display-search-").toFile()
        val storage = DesktopStorage.open(dir)
        val controller = VaultController(storage)
        val state = state()
        try {
            assertTrue(controller.savedShowPreviousToken())
            assertEquals(null, controller.savedTokenGroupSize())
            assertEquals(
                com.fairuniversal.offlineotp.Utilities.Constants.SearchIncludes.values().toList(),
                controller.savedSearchIncludes()
            )
            assertFalse(controller.trySaveSearchIncludes(emptyList()))
            assertTrue(
                controller.trySaveSearchIncludes(
                    listOf(
                        com.fairuniversal.offlineotp.Utilities.Constants.SearchIncludes.LABEL,
                        com.fairuniversal.offlineotp.Utilities.Constants.SearchIncludes.ISSUER
                    )
                )
            )
            val settings = DesktopLayoutSettings.from(state, controller)
            assertTrue(controller.savedShowIndividualTimeouts())
            assertEquals(com.fairuniversal.offlineotp.Utilities.Constants.LabelDisplay.TRUNCATE, controller.savedLabelDisplay())
            assertTrue(controller.savedShowThumbnails())
            assertEquals(0, controller.savedLabelSizeSp())
            assertTrue(controller.savedHighlightToken())
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL, controller.savedTapSingle())
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.NOTHING, controller.savedTapDouble())
            assertFalse(controller.trySaveLabelSizeSp(99))
            settings.open()
            val req = settings.pending!!
            assertTrue(req.displaySelection.showIndividualCountdowns)
            assertEquals(PortableLabelDisplay.TRUNCATE, req.displaySelection.labelDisplay)
            assertTrue(req.displaySelection.showThumbnails)
            assertEquals(0, req.displaySelection.labelSizeSp)
            assertTrue(req.displaySelection.highlightExpiringTokens)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL, req.displaySelection.tapSingle)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.NOTHING, req.displaySelection.tapDouble)
            var appliedPrev = true
            var appliedGroup: Int? = 99
            var appliedIndividual = true
            var appliedLabel = com.fairuniversal.offlineotp.Utilities.Constants.LabelDisplay.TRUNCATE
            var appliedThumbs = true
            var appliedSize = 0
            var appliedHighlight = true
            var appliedSingle = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL
            var appliedDouble = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.NOTHING
            assertTrue(
                settings.submit(req, req.displaySelection.copy(
                    layout = PortableCardLayout.FULL, hideIssuer = true, showPreviousToken = false,
                    tokenGroupSize = 2, showIndividualCountdowns = false, labelDisplay = PortableLabelDisplay.SCROLL,
                    showThumbnails = false, labelSizeSp = 18, highlightExpiringTokens = false,
                    tapSingle = PortableTapMode.COPY, tapDouble = PortableTapMode.REVEAL), { true }
                ) { saved ->
                    val showPrev = saved.showPreviousToken
                    val groupSize = saved.tokenGroupSize
                    val showInd = saved.showIndividualCountdowns
                    val labelMode = com.fairuniversal.offlineotp.Utilities.Constants.LabelDisplay.valueOf(saved.labelDisplay.name)
                    val showThumbs = saved.showThumbnails
                    val sizeSp = saved.labelSizeSp
                    val highlight = saved.highlightExpiringTokens
                    val tapSingle = saved.tapSingle
                    val tapDouble = saved.tapDouble
                    appliedPrev = showPrev
                    appliedGroup = groupSize
                    appliedIndividual = showInd
                    appliedLabel = labelMode
                    appliedThumbs = showThumbs
                    appliedSize = sizeSp
                    appliedHighlight = highlight
                    appliedSingle = tapSingle
                    appliedDouble = tapDouble
                }
            )
            assertFalse(appliedPrev)
            assertEquals(2, appliedGroup)
            assertFalse(appliedIndividual)
            assertEquals(com.fairuniversal.offlineotp.Utilities.Constants.LabelDisplay.SCROLL, appliedLabel)
            assertFalse(appliedThumbs)
            assertEquals(18, appliedSize)
            assertFalse(appliedHighlight)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY, appliedSingle)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL, appliedDouble)

            val reopened = VaultController(DesktopStorage.open(dir))
            assertEquals(CardLayouts.FULL, reopened.savedCardLayout())
            assertTrue(reopened.savedHideIssuer())
            assertFalse(reopened.savedShowPreviousToken())
            assertFalse(reopened.savedShowIndividualTimeouts())
            assertEquals(com.fairuniversal.offlineotp.Utilities.Constants.LabelDisplay.SCROLL, reopened.savedLabelDisplay())
            assertFalse(reopened.savedShowThumbnails())
            assertEquals(18, reopened.savedLabelSizeSp())
            assertFalse(reopened.savedHighlightToken())
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY, reopened.savedTapSingle())
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL, reopened.savedTapDouble())
            assertEquals(2, reopened.savedTokenGroupSize())
            assertEquals(
                listOf(
                    com.fairuniversal.offlineotp.Utilities.Constants.SearchIncludes.LABEL,
                    com.fairuniversal.offlineotp.Utilities.Constants.SearchIncludes.ISSUER
                ),
                reopened.savedSearchIncludes()
            )
            assertTrue(reopened.trySaveTokenGroupSize(null))
            assertEquals(null, reopened.savedTokenGroupSize())
            settings.close()
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }
}
