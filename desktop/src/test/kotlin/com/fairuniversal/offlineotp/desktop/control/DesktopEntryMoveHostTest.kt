package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The move as the desktop host performs it: its own presenter, selection and bound rows. */
class DesktopEntryMoveHostTest {
    private fun entry(label: String) = ManualEntryInput(label = label, secret = "JBSWY3DPEHPK3PXP").build()

    private fun note(label: String) = ManualEntryInput(
        type = com.fairuniversal.offlineotp.Database.Entry.OTPType.NOTE, label = label, secret = "note body").build()

    @Test fun aPressThatOutlivesItsFrameIsReplannedInsteadOfRefused() {
        val dir = Files.createTempDirectory("compose-move-replan-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            listOf(entry("a"), entry("b"), entry("c")).forEach { assertTrue(state.addSaved(controller, it)) }
            val presenter = state.host(VaultFilter(
                searchIncludes = controller.savedSearchIncludes(),
                category = EntryListPresentation.Category.OTP))
            val frame = presenter.frame(0L)
            val mover = DesktopEntryMove(state, EntryEditor(controller, state)::move)
            val bound = mover.bind(frame.cards)
            assertEquals(DesktopEntryMove.Outcome.MOVED, mover.moveOutcome(bound, frame.cards[0], 1))
            // A second press arrives before the next frame: the bound row is one swap behind.
            assertEquals(DesktopEntryMove.Outcome.POSITION_CHANGED,
                mover.moveOutcome(bound, frame.cards[0], 1))
            // What the host does next: re-plan the same swap against the live rows, carrying the
            // row the press holds, so the user's press is not lost to a frame it outlived.
            val next = presenter.frame(0L)
            assertEquals(DesktopEntryMove.Outcome.MOVED,
                mover.moveOutcome(mover.bind(next.cards, frame.cards[0]), frame.cards[0], 1))
            assertEquals(listOf("b", "c", "a"), state.entries().map { it.getLabel() })
            val reopened = controller.openVault("test-password") as VaultController.Session.Loaded
            val check = DesktopVaultState(reopened.key)
            check.load(reopened.entries)
            try { assertEquals(listOf("b", "c", "a"), check.entries().map { it.getLabel() }) }
            finally { check.lock() }
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

    @Test fun aRowThePressOutlivedKeepsItsIdentityInTheReplannedFrame() {
        val dir = Files.createTempDirectory("compose-move-identity-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            listOf(entry("a"), entry("b")).forEach { assertTrue(state.addSaved(controller, it)) }
            val presenter = state.host(VaultFilter(
                searchIncludes = controller.savedSearchIncludes(),
                category = EntryListPresentation.Category.OTP))
            val pressed = presenter.frame(0L).cards.first()
            // The next frame carries new instances for the same rows; the press must still name its
            // row, because a detached/removed row would silently move a different account.
            val next = presenter.frame(1L)
            assertFalse(next.cards.first() === pressed)
            val mover = DesktopEntryMove(state, EntryEditor(controller, state)::move)
            assertEquals(DesktopEntryMove.Outcome.MOVED,
                mover.moveOutcome(mover.bind(next.cards, pressed), pressed, 1))
            assertEquals(listOf("b", "a"), state.entries().map { it.getLabel() })
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

    /**
     * A view that may not be reordered is not a press that arrived late. The two used to share one
     * sentence ("its position or filter changed"), which is how a filtered list was reported as a
     * stale position; the shared rule answers `canMove` before the frame is consulted, so the host
     * words the two differently.
     */
    @Test fun aFilteredViewIsNotWordedAsAPressThatArrivedLate() {
        val dir = Files.createTempDirectory("compose-move-filtered-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            listOf(entry("alpha"), entry("beta"), entry("gamma")).forEach { assertTrue(state.addSaved(controller, it)) }
            val presenter = state.host(VaultFilter(
                query = "a", searchIncludes = controller.savedSearchIncludes(),
                category = EntryListPresentation.Category.OTP))
            val frame = presenter.frame(0L)
            val mover = DesktopEntryMove(state, EntryEditor(controller, state)::move)
            val bound = mover.bind(frame.cards)
            assertTrue("a filtered view binds no move target", bound.targets.isEmpty())
            assertEquals(DesktopEntryMove.Outcome.NOT_ALLOWED, mover.moveOutcome(bound, frame.cards[0], 1))
            assertEquals(listOf("alpha", "beta", "gamma"), state.entries().map { it.getLabel() })
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

    @Test fun movingTheRowsTheOtpTabShowsIsPersisted() {
        val dir = Files.createTempDirectory("compose-move-host-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            listOf(entry("a"), entry("b"), entry("c")).forEach {
                assertTrue(state.addSaved(controller, it))
            }
            val presenter = state.host(VaultFilter(
                searchIncludes = controller.savedSearchIncludes(),
                category = EntryListPresentation.Category.OTP))
            val frame = presenter.frame(0L)
            val mover = DesktopEntryMove(state, EntryEditor(controller, state)::move)
            val moveFrame = mover.bind(frame.cards)
            println("plain OTP: canDrag=${state.presentation.canDrag()} cards=${frame.cards.size} targets=${moveFrame.targets.size}")
            assertEquals(3, moveFrame.targets.size)
            assertTrue(mover.move(moveFrame, frame.cards[0], 1))
            assertEquals(listOf("b", "a", "c"), state.entries().map { it.getLabel() })
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

    @Test fun movingOtpRowsInAVaultThatAlsoHasNotesPasswordsAndMail() {
        val dir = Files.createTempDirectory("compose-move-mixed-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            listOf(entry("a"), entry("b"), entry("c"), note("n1"), note("n2"))
                .forEach { assertTrue(state.addSaved(controller, it)) }
            val presenter = state.host(VaultFilter(
                searchIncludes = controller.savedSearchIncludes(),
                category = EntryListPresentation.Category.OTP))
            val frame = presenter.frame(0L)
            val mover = DesktopEntryMove(state, EntryEditor(controller, state)::move)
            val moveFrame = mover.bind(frame.cards)
            println("mixed OTP: canDrag=${state.presentation.canDrag()} cards=${frame.cards.size} targets=${moveFrame.targets.size}")
            assertEquals(3, moveFrame.targets.size)
            assertTrue(mover.move(moveFrame, frame.cards[0], 1))
            assertEquals(listOf("b", "a", "c", "n1", "n2"), state.entries().map { it.getLabel() })
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

    @Test fun movingNoteRowsInTheNotesTab() {
        val dir = Files.createTempDirectory("compose-move-notes-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            listOf(entry("a"), note("n1"), note("n2"), note("n3"))
                .forEach { assertTrue(state.addSaved(controller, it)) }
            val presenter = state.host(VaultFilter(
                searchIncludes = controller.savedSearchIncludes(),
                category = EntryListPresentation.Category.NOTES))
            val frame = presenter.frame(0L)
            val mover = DesktopEntryMove(state, EntryEditor(controller, state)::move)
            val moveFrame = mover.bind(frame.cards)
            println("notes tab: canDrag=${state.presentation.canDrag()} cards=${frame.cards.size} targets=${moveFrame.targets.size}")
            assertEquals(3, moveFrame.targets.size)
            println("move result=" + mover.move(moveFrame, frame.cards[0], 1))
            println("after=" + state.entries().map { it.getLabel() })
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }
}
