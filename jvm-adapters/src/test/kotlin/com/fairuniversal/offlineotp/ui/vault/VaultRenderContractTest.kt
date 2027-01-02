package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRenderContractTest {
    private fun card() = VaultCardState(7, VaultEntryKind.OTP, "Brand", "account", "thumb", token = "123 456", previousToken = "654 321")
    @Test fun concealedJvmFramesContainNoRawCurrentPreviousOrProtectedDetailText() {
        val input = card().copy(revealed = false, detailLabel = "connection", revealedContent = null)
        val content = vaultCardContent(input, VaultStrings.English, VaultAppearance(), VaultActions())
        assertEquals("••• •••", content.token); assertFalse(content.tokenVisible); assertNull(content.previousToken)
        assertFalse(content.toString().contains("123")); assertEquals("VaultCardContent(redacted)", content.toString())
    }
    @Test fun commonRendererContractMasksMalformedConcealedAdapterValuesToo() {
        val content = VaultCardContent("title", token = "123 456", previousToken = "654 321", tokenVisible = false)
        assertEquals("••• •••", content.token); assertNull(content.previousToken)
    }
    @Test fun nativeCardAdapterPreservesPrivacyCopyAndOptionalCommands() {
        val input = card().copy(revealed = false, canCopyAccount = true, canCopyPassword = true, pinRequired = true)
        val actions = VaultActions(onCopyAccount = {}, onCopyPassword = {}, onEnterPin = {})
        val content = vaultCardContent(input, VaultStrings.English, VaultAppearance(), actions)
        assertTrue(content.showCodeArea); assertTrue(content.showThumbnail)
        assertFalse(content.pinRequired)
        assertEquals(listOf("reveal"), content.actions.map { it.key })
        val normal = vaultCardContent(input.copy(revealed = true), VaultStrings.English, VaultAppearance(), actions)
        assertTrue(normal.actions.map { it.key }.containsAll(listOf("copyAccount", "copyPassword", "pin")))
    }
    @Test fun bothAdaptersReserveTheCodeRowForTheSameCards() {
        // A card with a code keeps the row while collapsed (it shows the mask); a card with nothing to
        // mask gets it only when revealed, and then for a reason.
        val actions = VaultActions()
        fun jvm(hasCode: Boolean, isOtp: Boolean, revealed: Boolean, pinRequired: Boolean, hasCounter: Boolean) =
            vaultCardContent(VaultCardState(1, if (isOtp) VaultEntryKind.OTP else VaultEntryKind.NOTES,
                "Brand", "account", "thumb",
                token = if (hasCode) "123 456" else null,
                counter = if (hasCounter) 4L else null,
                pinRequired = pinRequired, revealed = revealed),
                VaultStrings.English, VaultAppearance(), actions).showCodeArea
        fun apple(hasCode: Boolean, isOtp: Boolean, revealed: Boolean, pinRequired: Boolean, hasCounter: Boolean) =
            portableCardContent(PortableCard(index = 1, title = "Brand", subtitle = "account",
                concealedTitle = "account", code = "123 456", previousCode = "",
                secondsLeft = 20, revealed = revealed, canStep = false, hasCode = hasCode, mark = "Brand", canReorder = false, canCopy = false, canCopyAccount = false,
                canCopyPassword = false, detailLabel = "", revealedContent = "", isNote = !isOtp,
                pinRequired = pinRequired, isOtp = isOtp),
                PortableVaultState(tabs = emptyList(), query = "", cards = emptyList(), toast = ""),
                PortableCardLayout.DEFAULT).showCodeArea
        data class Case(val what: String, val hasCode: Boolean, val isOtp: Boolean, val revealed: Boolean,
                        val pin: Boolean, val counter: Boolean, val shown: Boolean)
        for (case in listOf(
            Case("a collapsed card with a code shows the mask", true, true, false, false, false, true),
            Case("a revealed code", true, true, true, false, false, true),
            Case("a revealed OTP entry with no code yet", false, true, true, false, false, true),
            Case("a revealed mOTP entry waiting for its PIN", false, true, true, true, false, true),
            Case("a revealed HOTP counter", false, true, true, false, true, true),
            Case("a collapsed OTP entry with no code yet", false, true, false, false, false, false),
            Case("a collapsed mOTP entry waiting for its PIN", false, true, false, true, false, false),
            Case("a row that is not an OTP card", false, false, true, false, false, false)
        )) {
            val jvmShown = jvm(case.hasCode, case.isOtp, case.revealed, case.pin, case.counter)
            val appleShown = apple(case.hasCode, case.isOtp, case.revealed, case.pin, case.counter)
            assertEquals(case.what, case.shown, jvmShown)
            assertEquals(case.what, case.shown, appleShown)
            assertEquals(case.what, VaultCardContent.showsCodeArea(case.hasCode, case.isOtp, case.revealed,
                case.pin, case.counter), jvmShown)
        }
    }

    @Test fun editCommandsRequireRevealAndStructuredPasswordSupport() {
        val actions = VaultActions(onEditEntry = {}, onViewEmailDetails = {})
        val input = card().copy(kind = VaultEntryKind.PASSWORDS, revealed = true)
        assertFalse(vaultCardContent(input, VaultStrings.English, VaultAppearance(), actions).actions.any { it.key == "edit" })
        assertTrue(vaultCardContent(input.copy(canEditPassword = true), VaultStrings.English, VaultAppearance(), actions).actions.any { it.key == "edit" })
        val email = input.copy(kind = VaultEntryKind.EMAILS)
        assertTrue(vaultCardContent(email, VaultStrings.English, VaultAppearance(), actions).actions.any { it.key == "emailDetails" })
        assertFalse(vaultCardContent(email.copy(revealed = false), VaultStrings.English, VaultAppearance(), actions).actions.any { it.key == "emailDetails" })
    }
    @Test fun counterLongPressAndCustomPeriodLabelsSurviveTheAdapter() {
        val input = card().copy(counter = 42, revealed = true, customPeriodSeconds = 60)
        val strings = VaultStrings.English.copy(customPeriod = { "period:$it" })
        val content = vaultCardContent(input, strings, VaultAppearance(), VaultActions(onNextCounter = {}, onEditCounter = {}))
        assertEquals("counter", content.actions.single { it.key == "step" }.longPress)
        assertEquals("period:60", content.customPeriodLabel)
        assertEquals("123 456", content.token); assertEquals("654 321", content.previousToken)
    }
    @Test fun portableAndJvmFramesUseTheSameRenderedCodeAndCommandContract() {
        val legacy = PortableCard(0, "Brand", "account", "Concealed", "123 456", "654 321", 15,
            true, false, true, "thumb")
        val portable = portableCardContent(legacy, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT)
        val jvm = vaultCardContent(card().copy(revealed = true, copyable = true), VaultStrings.English, VaultAppearance(), VaultActions())
        assertEquals(jvm.token, portable.token); assertEquals(jvm.previousToken, portable.previousToken)
        // Same order, not the mirror of it: the two hosts used to draw the shared row backwards.
        assertEquals(jvm.actions.map { it.key }, portable.actions.filter { it.key != "edit" }.map { it.key })
    }
    @Test fun hiddenIssuerNeverLeaksThroughTheArtworkTileOnEitherAdapter() {
        val jvm = vaultCardContent(card().copy(issuer = "", label = "account", thumbnailName = "Secret Brand"),
            VaultStrings.English, VaultAppearance(showIssuer = false), VaultActions())
        val apple = portableCardContent(PortableCard(0, "Secret Brand", "account", "account", "123 456", "",
            15, false, false, true, "Secret Brand"),
            PortableVaultState.EMPTY.copy(hiddenTitleEnabled = true), PortableCardLayout.DEFAULT)
        assertEquals("", jvm.thumbnailName); assertEquals("", apple.thumbnailName)
        assertEquals("account", jvm.tileSeed); assertEquals(jvm.tileSeed, apple.tileSeed)
        val revealed = vaultCardContent(card().copy(revealed = true, thumbnailName = "Secret Brand"),
            VaultStrings.English, VaultAppearance(showIssuer = false), VaultActions())
        assertEquals("Secret Brand", revealed.thumbnailName)
        assertEquals("Secret Brand", revealed.tileSeed)
    }

    @Test fun portableConcealmentStripsPreviousCodesAndProtectedBodiesAtTheRenderBoundary() {
        val input = PortableCard(0, "Secret Brand", "", "Concealed", "123456", "654321", 15,
            false, false, true, "thumb", detailLabel = "private", revealedContent = "body")
        val content = portableCardContent(input, PortableVaultState.EMPTY.copy(hiddenTitleEnabled = true), PortableCardLayout.FULL)
        assertEquals("Concealed", content.title); assertEquals("", content.thumbnailName)
        assertNull(content.previousToken); assertNull(content.revealedContent); assertNull(content.detailLabel)
        assertFalse(content.token!!.contains("123"))
    }
    @Test fun aConcealedCardIsMaskedAtTheShapeOfItsOwnCode() {
        // The Apple adapter used to substitute the fixed string "••• •••" for every code, so a
        // concealed 8-digit code read six dots there and `•• ••• •••` on the JVM hosts.
        fun hidden(code: String) = PortableCard(0, "Brand", "account", "Concealed", code, "", 15,
            false, false, true, "thumb")
        // The mask keeps whatever grouping the host handed over, so its shape is the code's shape.
        for ((code, mask) in listOf("123 456" to "••• •••", "18 948 850" to "•• ••• •••",
                                    "7B CDF" to "•• •••", "12345678" to "••••••••")) {
            val content = portableCardContent(hidden(code), PortableVaultState.EMPTY, PortableCardLayout.DEFAULT)
            assertEquals(mask, content.token)
            assertFalse(content.tokenVisible)
            assertFalse(content.token!!.any { it in '0'..'9' || it in 'A'..'Z' })
        }
    }

    @Test fun theFramesCarryTheCodeAndOnlyTheContractMasksIt() {
        // One masker, not two: the JVM adapter passes the digits and the visibility flag through.
        val state = card().copy(revealed = false)
        assertEquals("123 456", state.token)
        val content = vaultCardContent(state, VaultStrings.English, VaultAppearance(), VaultActions())
        assertEquals("••• •••", content.token)
        val shown = vaultCardContent(state.copy(revealed = true),
            VaultStrings.English, VaultAppearance(), VaultActions())
        assertEquals("123 456", shown.token)
        assertEquals(VaultCardContent.MASK_CHARACTER, '•')
    }

    @Test fun theCardsOwnWordsAreTheSameOnEveryHost() {
        // The Apple host built its counter line in Swift ("Counter: 42") and fell back to an em dash
        // where the phone said "No code yet".
        val hotp = PortableCard(index = 0, title = "Brand", subtitle = "account",
            concealedTitle = "Concealed", code = "123 456", previousCode = "",
            secondsLeft = 0, revealed = true, canStep = true, hasCode = true, mark = "thumb", counterLabel = "42")
        val portable = portableCardContent(hotp, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT)
        assertEquals("Counter 42", portable.counterText)
        assertEquals(PortableCardText.NO_CODE, portable.noCodeLabel)
        assertEquals(PortableCardText.PIN_REQUIRED, portable.pinRequiredLabel)
        val jvm = vaultCardContent(card().copy(kind = VaultEntryKind.OTP, revealed = true, counter = 42),
            VaultStrings.English, VaultAppearance(), VaultActions())
        assertEquals("Counter 42", jvm.counterText)
        assertEquals(jvm.noCodeLabel, portable.noCodeLabel)
        assertEquals(jvm.pinRequiredLabel, portable.pinRequiredLabel)
        assertNull(portableCardContent(hotp.copy(revealed = false), PortableVaultState.EMPTY,
            PortableCardLayout.DEFAULT).counterText)
    }

    @Test fun theCardActionRowIsInOneOrderOnEveryHost() {
        // The Apple row used to be built in the mirror order, so Reveal came first there and Copy
        // came first on the phone and the desktop.
        val full = PortableCard(index = 0, title = "Brand", subtitle = "account",
            concealedTitle = "Concealed", code = "123 456", previousCode = "",
            secondsLeft = 15, revealed = true, canStep = true, hasCode = true, mark = "thumb", canReorder = true, canCopyAccount = true, canCopyPassword = true,
            pinRequired = true, isEmail = true)
        val portable = portableCardContent(full, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT)
        assertEquals(listOf("moveUp", "moveDown", "copy", "copyAccount", "copyPassword", "pin",
            "step", "reveal", "emailDetails", "edit"), portable.actions.map { it.key })
        val jvm = vaultCardContent(card().copy(kind = VaultEntryKind.EMAILS, revealed = true, counter = 7,
            pinRequired = true, canCopyAccount = true, canCopyPassword = true),
            VaultStrings.English, VaultAppearance(),
            VaultActions(onCopyAccount = {}, onCopyPassword = {}, onEnterPin = {}, onNextCounter = {},
                onEditEntry = {}, onViewEmailDetails = {}))
        assertEquals(listOf("copy", "copyAccount", "copyPassword", "pin", "step", "reveal",
            "emailDetails", "edit"), jvm.actions.map { it.key })
    }

    @Test fun aPortableCardNeverPrintsItsCode() {
        val frame = PortableCard(0, "Brand", "account", "Concealed", "123456", "654321", 15,
            false, false, true, "thumb")
        assertFalse(frame.toString().contains("123456"))
        assertFalse(frame.toString().contains("654321"))
        assertTrue(frame.toString().startsWith("PortableCard(index=0"))
    }

    @Test fun dragWaitsForExactlyOneHostAdoptionAndKeepsTheSameIdentity() {
        val drag = VaultDragSession()
        assertTrue(drag.start(7, listOf(7, 8, 9)))
        assertTrue(drag.request(1, listOf(7, 8, 9))); assertTrue(drag.waiting)
        assertFalse(drag.request(1, listOf(7, 8, 9)))
        assertTrue(drag.adopt(listOf(8, 7, 9))); assertFalse(drag.waiting); assertEquals(7L, drag.held)
        assertTrue(drag.request(1, listOf(8, 7, 9)))
        assertTrue(drag.adopt(listOf(8, 9, 7)))
        assertFalse(drag.request(1, listOf(8, 9, 7)))
    }
    @Test fun aDragCarriedPastSeveralMidpointsMovesTheRowOnePlacePerCrossing() {
        // Models the renderer's onDrag loop: adopt the host's current order, compute the direction from
        // the lifted card's centre against the neighbours' midpoints, and commit one swap per non-zero
        // direction. A drag carried past two midpoints moves the row two places. The settle gate that
        // required the card to return to its own band between swaps capped this at a single place — the
        // card was drawn at the finger but the list reordered only one row, so releasing it lost the
        // position it appeared to reach.
        val heights = 60f; val step = 68f
        var order = listOf(10L, 20L, 30L, 40L)
        fun visible() = order.mapIndexed { i, id -> PortableEntryDragBounds(id, i * step, heights) }
        val drag = VaultDragSession()
        assertTrue(drag.start(20L, order))
        // Cross the midpoints of the two rows below the held card, one swap per crossing.
        for (row in 2..3) {
            val pointerY = row * step + heights / 2f + 1f
            assertTrue(drag.adopt(order)) // the host has applied the previous swap
            val dir = portableEntryDragDirection(20L, pointerY, order, visible())
            assertEquals("crossing row $row should request a down swap", 1, dir)
            assertTrue(drag.request(dir, order))
            val index = order.indexOf(20L)
            order = order.toMutableList().also { it[index] = order[index + 1]; it[index + 1] = order[index] }
        }
        assertEquals(listOf(10L, 30L, 40L, 20L), order)
        assertEquals(3, order.indexOf(20L))
    }
    @Test fun layoutMatchesOrderAcceptsConsistentAndRejectsStaleGeometry() {
        val heights = 60f; val step = 68f
        fun bounds(ids: List<Long>) = ids.mapIndexed { i, id -> PortableEntryDragBounds(id, i * step, heights) }
        // Empty and consistent layouts agree with the order.
        assertTrue(layoutMatchesOrder(emptyList(), listOf(1L, 2L)))
        assertTrue(layoutMatchesOrder(bounds(listOf(1L, 2L, 3L)), listOf(1L, 2L, 3L)))
        // A partial visible window agrees when its rows appear in the order in the same order.
        assertTrue(layoutMatchesOrder(bounds(listOf(2L, 3L)), listOf(1L, 2L, 3L, 4L)))
        // Stale geometry: the order has swapped two rows but the laid-out offsets have not re-laid out,
        // so the rows still appear in the previous order. The gate must reject this and hold the swap.
        assertFalse(layoutMatchesOrder(bounds(listOf(1L, 2L, 3L)), listOf(1L, 3L, 2L)))
        // The same rows offset by a leading item still agree once they match the order.
        assertTrue(layoutMatchesOrder(bounds(listOf(3L, 1L, 2L)), listOf(3L, 1L, 2L)))
    }
    @Test fun firstEntryMovedDownOneSpaceStopsAtOneSwapInsteadOfCycling() {
        // The reported bug: moving the FIRST entry down one space scrolls infinitely. After the renderer
        // fires the down-swap and the host adopts it, the column re-composes with the new order but has not
        // re-laid out yet — the rows still sit at their previous offsets. Computing a direction against that
        // stale geometry can drive a reverse swap that undoes the move, and because the finger still sits past
        // the midpoint the pair swaps back and forth forever. The consistency gate must skip direction
        // computation on the stale frame, so the move stops at exactly one swap.
        val heights = 60f; val step = 68f
        // The first entry (id 10) was dragged down one space; the host adopted [20,10,30,40]. The layout is
        // still stale at the previous offsets [10@0, 20@step, 30@2step, 40@3step].
        val order = listOf(20L, 10L, 30L, 40L)
        val staleVisible = listOf(
            PortableEntryDragBounds(10L, 0f, heights),
            PortableEntryDragBounds(20L, step, heights),
            PortableEntryDragBounds(30L, 2f * step, heights),
            PortableEntryDragBounds(40L, 3f * step, heights),
        )
        // The gate rejects the stale geometry: no direction may drive a swap until the layout re-lays out.
        assertFalse(layoutMatchesOrder(staleVisible, order))
        // The renderer's down-swap was the one the host adopted; the session has now landed it.
        val drag = VaultDragSession()
        assertTrue(drag.start(10L, listOf(10L, 20L, 30L, 40L)))
        assertTrue(drag.request(1, listOf(10L, 20L, 30L, 40L)))
        assertTrue(drag.adopt(order))
        // The column then re-lays out to the new order. The lifted first entry's centre, one row down, sits
        // within its own row, so no direction is produced and the move settles at a single swap.
        val heldCenterY = step + heights / 2f // the lifted first entry's centre, one row down
        val freshVisible = order.mapIndexed { i, id -> PortableEntryDragBounds(id, i * step, heights) }
        assertTrue(layoutMatchesOrder(freshVisible, order))
        assertEquals("a settled first entry one row down must not re-cross a midpoint", 0,
            portableEntryDragDirection(10L, heldCenterY, order, freshVisible))
    }
    @Test fun unexpectedOrdersDuplicatesDeletionAndCanceledGesturesCannotIssueMoves() {
        val drag = VaultDragSession()
        assertFalse(drag.start(7, listOf(7, 7)))
        assertTrue(drag.start(7, listOf(7, 8))); assertTrue(drag.request(1, listOf(7, 8)))
        assertFalse(drag.adopt(listOf(9, 7, 8))); assertNull(drag.held)
        drag.start(7, listOf(7, 8)); assertFalse(drag.adopt(listOf(8))); assertNull(drag.held)
        drag.start(7, listOf(7, 8)); drag.cancel(); assertFalse(drag.request(1, listOf(7, 8)))
    }
    @Test fun replacingAnIndexAddressedFrameRejectsStaleCallbacksAndCloseIsTerminal() {
        val delivery = VaultFrameDelivery()
        assertFalse(delivery.current(0))
        val first = delivery.publish(); assertTrue(delivery.current(first))
        val second = delivery.publish(); assertFalse(delivery.current(first)); assertTrue(delivery.current(second))
        delivery.invalidate(); assertFalse(delivery.current(second))
        val resumed = delivery.publish(); assertTrue(delivery.current(resumed))
        delivery.close(); assertFalse(delivery.current(resumed)); assertFalse(delivery.current(delivery.publish()))
    }
}
