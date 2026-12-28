package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryListPolicy
import com.fairuniversal.offlineotp.domain.EntryListRow
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMetadata
import com.fairuniversal.offlineotp.domain.EntryMoveDecision
import com.fairuniversal.offlineotp.domain.EntryMovePolicy
import com.fairuniversal.offlineotp.domain.EntryMoveRequest
import com.fairuniversal.offlineotp.domain.EntryMoveRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one manual-move rule every client runs. A refusal has to be refused on all of them for the
 * same reason, so this suite asserts the reasons and — crucially — that the two shapes hosts use it
 * in (a two-position swap, and the iPhone's destination permutation) are the same rule.
 */
class EntryMovePolicyTest {
    // The shipping text policy, not a stand-in: the vault has one search rule left.
    private val list = EntryListPolicy(TextCollation.entryTextPolicy())
    private fun selection(category: String? = "OTP", text: String = "") =
        EntryListSelection(category, text, listOf("LABEL", "ISSUER"))

    /** A vault whose tabs interleave, so a displayed slot is almost never its source position. */
    private val stored = listOf(
        row(1, "TOTP"), row(2, "NOTE"), row(3, "TOTP"), row(4, "SSH_KEY"), row(5, "TOTP"), row(6, "HOTP")
    )
    private fun row(id: Long, kind: String) = EntryMoveRow(id, kind)
    private fun displayed(category: String? = "OTP") = EntryMovePolicy.visibleIds(stored, selection(category))

    private fun plan(pressed: Long, direction: Int, neighbour: Long? = null, text: String = "",
                     category: String? = "OTP", shown: List<Long> = displayed(category)) =
        EntryMovePolicy.plan(stored, shown, selection(category, text), EntryMoveRequest(pressed, direction, neighbour))

    @Test fun theOtpTabShowsTheOtpRowsInTheVaultsOwnOrder() {
        assertEquals(listOf(1L, 3L, 5L, 6L), displayed())
        assertEquals(listOf(2L), displayed("NOTES"))
        assertEquals(stored.map { it.id }, displayed(null))
        assertTrue(EntryMovePolicy.showsStoredOrder(stored, displayed(), selection()))
        // The note sits between the first two OTP rows in the vault, so the swap is not a neighbour
        // in the source list: the shared rule hands back source positions, not screen slots.
        assertEquals(EntryMoveDecision.Swap(0, 1, 0, 2), plan(1, 1))
        assertEquals(EntryMoveDecision.Swap(3, 2, 5, 4), plan(6, -1))
    }

    @Test fun theArrowsAHostDrawsAndTheMoveItAcceptsAreOnePredicate() {
        // The frame asks `canMove` before it draws an arrow; the press asks `plan`. They must never
        // answer differently, or a host offers a move another host refuses (the desktop-only bug).
        assertTrue(EntryMovePolicy.canMove(stored, displayed(), selection()))
        for (row in displayed()) {
            for (direction in listOf(-1, 1)) {
                val decision = plan(row, direction)
                val allowed = decision is EntryMoveDecision.Swap
                if (allowed) assertTrue("row $row/$direction", EntryMovePolicy.canMove(stored, displayed(), selection()))
            }
        }
        // A query, or a screen order that is not the vault's, is refused by both.
        assertFalse(EntryMovePolicy.canMove(stored, displayed(), selection("OTP", text = "git")))
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.FILTERED), plan(1, 1, text = "git"))
        val reordered = displayed().reversed()
        assertFalse(EntryMovePolicy.canMove(stored, reordered, selection()))
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.STALE_VIEW), plan(1, 1, shown = reordered))
    }

    @Test fun everyRefusalHasOneReasonAndEveryReasonIsReachable() {
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE), plan(1, -1))
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE), plan(6, 1))
        // A direction that is not one row is not a move; the drag session never sends one.
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE), plan(1, 0))
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE), plan(1, 2))
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.MISSING), plan(99, 1))
        // A query narrows the list, so the rule refuses before anything else is considered.
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.FILTERED), plan(1, 1, text = "a"))
        // The screen is showing a slice the vault does not have (a mutation nothing re-applied).
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.STALE_VIEW),
            plan(1, 1, shown = listOf(5L, 3L, 1L, 6L)))
        // The row the press was drawn with is no longer the one next to it.
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.POSITION_CHANGED), plan(1, 1, neighbour = 5))
        assertEquals(EntryMoveDecision.Swap(0, 1, 0, 2), plan(1, 1, neighbour = 3))
    }

    @Test fun aWhitespaceOnlyQueryMovesLikeNoQueryAtAll() {
        assertEquals(EntryMoveDecision.Swap(0, 1, 0, 2), plan(1, 1, text = " \t\n"))
        assertTrue(EntryListPolicy.canReorderSelection(selection(text = " \t\n")))
    }

    @Test fun aRowOutsideTheTabKeepsItsSourcePositionAndNoTabMovesIt() {
        // The single note has no neighbour inside its own tab, so the Notes view refuses.
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE), plan(2, 1, category = "NOTES"))
        assertEquals(EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE), plan(2, -1, category = "NOTES"))
        // The untabbed view sees the whole vault, where the note does have a neighbour: the move is
        // still in source positions, so it swaps slots 1 and 2 and leaves every other row alone.
        assertEquals(EntryMoveDecision.Swap(1, 2, 1, 2), plan(2, 1, category = null))
        assertEquals(EntryMoveDecision.Swap(1, 0, 1, 0), plan(2, -1, category = null))
    }

    /**
     * The iPhone commits a destination permutation (`EntryListPolicy.reorderedIndices`) and the
     * desktop and Android swap two source positions. If those two ever disagreed, one device would
     * move a row the others would not — so the suite executes both and compares them row by row.
     */
    @Test fun theFlatAnswerTheIPhoneReadsIsTheSameRule() {
        // `EntryMovePolicy.answer` is `plan` flattened for a host that cannot cast a sealed
        // interface (the Swift store); it may never become a second opinion.
        for (row in displayed()) {
            for (direction in listOf(-1, 1)) {
                val request = EntryMoveRequest(row, direction)
                val decision = EntryMovePolicy.plan(stored, displayed(), selection(), request)
                val answer = EntryMovePolicy.answer(stored, displayed(), selection(), request)
                when (decision) {
                    is EntryMoveDecision.Swap -> {
                        assertTrue("row $row/$direction", answer.moved)
                        assertEquals(decision.fromSource, answer.fromSource)
                        assertEquals(decision.toSource, answer.toSource)
                    }
                    is EntryMoveDecision.Refused -> {
                        assertFalse("row $row/$direction", answer.moved)
                        assertEquals(-1, answer.fromSource)
                        assertEquals(-1, answer.toSource)
                    }
                }
            }
        }
        // Every refusal reason flattens to "not moved", never to a swap.
        val refusals = listOf(
            EntryMoveRequest(1, 1) to selection("OTP", text = "git"),
            EntryMoveRequest(1, -1) to selection(),
            EntryMoveRequest(99, 1) to selection(),
            EntryMoveRequest(6, 1) to selection()
        )
        for ((request, current) in refusals) {
            val answer = EntryMovePolicy.answer(stored, displayed(current.category), current, request)
            assertFalse(request.toString(), answer.moved)
        }
        assertEquals(false, EntryMovePolicy.answer(stored, displayed().reversed(), selection(),
            EntryMoveRequest(1, 1)).moved)
    }

    @Test fun thePermutationAndTheSwapAreTheSameRule() {
        val rows = stored.map { EntryListRow(it.kind, EntryMetadata("issuer", "label", "", 0, 0, false)) }
        for (category in listOf("OTP", "NOTES", "SSH_KEYS", null)) {
            val shown = displayed(category)
            for (index in shown.indices) {
                for (direction in listOf(-1, 1)) {
                    val target = index + direction
                    if (target !in shown.indices) continue
                    val decision = plan(shown[index], direction, category = category)
                    val permutation = list.let { it.reorderedIndices(rows, selection(category), index, target) }
                    assertTrue("$category/$index/$direction refused", decision is EntryMoveDecision.Swap)
                    decision as EntryMoveDecision.Swap
                    val swapped = rows.indices.toMutableList()
                    swapped[decision.fromSource] = decision.toSource
                    swapped[decision.toSource] = decision.fromSource
                    assertEquals("$category/$index/$direction", permutation, swapped.toList())
                }
            }
        }
    }
}
