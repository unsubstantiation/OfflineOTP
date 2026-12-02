/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless vectors for the unlocked-vault state: entry mutations, the core search projection and
 * token ticking, all without a display.
 */
package com.fairuniversal.offlineotp.desktop.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.Utilities.PasswordImport
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultFilterCombination
import javax.crypto.KeyGenerator
import java.util.ArrayList

class DesktopVaultStateTest {

    private fun state() = DesktopVaultState(KeyGenerator.getInstance("AES").generateKey())

    private fun entry(issuer: String, label: String, secret: String = "JBSWY3DPEHPK3PXP"): Entry =
        Entry(Entry.OTPType.TOTP, secret, 30, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1, ArrayList())

    @Test
    fun deletionSavesRemainingEntriesBeforeRemovingAndDestroyingTheTarget() {
        val state = state()
        val first = entry("First", "alice")
        val second = entry("Second", "bob")
        state.add(first)
        state.add(second)
        var writes = 0
        assertTrue(state.deleteEntry(first.getListId()) { remaining ->
            writes++
            assertEquals(listOf(second), remaining)
            assertEquals(2, state.entries().size)
            assertEquals("First", first.getIssuer())
            true
        })
        assertEquals(1, writes)
        assertEquals(listOf(second), state.entries())
        assertEquals("", first.getIssuer())
        assertEquals("Second", second.getIssuer())
    }

    @Test
    fun failedDeletionLeavesTheEntryAndSelectionIntactUntilRetry() {
        val state = state()
        val target = entry("Bank", "alice")
        state.add(target)
        state.ui().search("alice")
        val filter = state.ui().filter
        assertFalse(state.deleteEntry(target.getListId()) { false })
        assertFalse(state.deleteEntry(target.getListId()) { throw IllegalStateException("write failed") })
        assertEquals(listOf(target), state.entries())
        assertEquals("Bank", target.getIssuer())
        assertEquals(filter, state.ui().filter)
        assertEquals(1, state.ui().rows().size())
        assertTrue(state.deleteEntry(target.getListId()) { true })
        assertTrue(state.entries().isEmpty())
        assertEquals(0, state.ui().rows().size())
    }

    @Test
    fun delayedDeletionUsesIdentityRatherThanDisplayedPosition() {
        val state = state()
        val first = entry("Zebra", "alice")
        val second = entry("Alpha", "bob")
        state.add(first)
        state.add(second)
        val id = second.getListId()
        state.ui().sort(Constants.SortMode.ISSUER)
        state.ui().search("alice")
        assertTrue(state.deleteEntry(id) { remaining -> remaining == arrayListOf(first) })
        assertEquals(listOf(first), state.entries())
        var writes = 0
        assertFalse(state.deleteEntry(id) { writes++; true })
        val firstId = first.getListId()
        state.lock()
        assertFalse(state.deleteEntry(firstId) { writes++; true })
        assertEquals(0, writes)
    }

    @Test fun deletionCannotAdoptAfterLockRekeyOrReplacementDuringPersistence() {
        for (action in listOf("lock", "rekey", "replace", "metadata")) {
            val state = state()
            val target = entry("Bank", "alice")
            state.add(target)
            assertFalse(state.deleteEntry(target.getListId()) { detached ->
                assertTrue(detached.isEmpty())
                when (action) {
                    "lock" -> state.lock()
                    "rekey" -> state.updateKey(KeyGenerator.getInstance("AES").generateKey())
                    "replace" -> state.replace(target, entry("Other", "bob"))
                    "metadata" -> target.setIssuer("Updated", false)
                }
                true
            })
            if (action != "lock") assertEquals(1, state.entries().size)
            state.lock()
        }
    }

    @Test fun deletionUsesDetachedProjectionAndRejectsNestedDeletion() {
        val state = state()
        val first = entry("First", "alice"); val second = entry("Second", "bob")
        state.add(first); state.add(second)
        var nestedWrites = 0
        assertTrue(state.deleteEntry(first.getListId()) { detached ->
            assertFalse(detached.single() === second)
            assertFalse(state.deleteEntry(second.getListId()) { nestedWrites++; true })
            assertEquals("Second", second.getIssuer())
            true
        })
        assertEquals(0, nestedWrites)
        assertEquals(listOf(second), state.entries())
        assertEquals("Second", second.getIssuer())
        state.lock()
    }

    @Test fun explicitMetadataEditsPersistProposalsBeforeChangingLiveFields() {
        val state = state()
        val hotp = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Bank", "alice",
            TokenCalculator.HashAlgorithm.SHA1, arrayListOf())
        state.add(hotp)
        val id = hotp.getListId()
        assertTrue(state.setCounter(id, 7) { proposed ->
            assertEquals(0L, hotp.getCounter())
            assertEquals(7L, proposed.single().getCounter())
            assertFalse(proposed.single() === hotp)
            true
        })
        assertEquals(7L, hotp.getCounter())
        assertFalse(state.setTags(id, listOf("work")) { proposed ->
            assertTrue(hotp.getTags().isEmpty())
            assertEquals(listOf("work"), proposed.single().getTags())
            false
        })
        assertTrue(hotp.getTags().isEmpty())
        assertTrue(state.setTags(id, listOf(" work ", "work", "")) { true })
        assertEquals(listOf("work"), hotp.getTags())
        assertFalse(state.setThumbnail(id, "Amazon") { throw IllegalStateException("IO") })
        assertEquals("Default", hotp.getThumbnailName())
        assertTrue(state.setThumbnail(id, "Amazon") { proposed ->
            assertEquals("Default", hotp.getThumbnailName())
            assertEquals("Amazon", proposed.single().getThumbnailName())
            true
        })
        state.lock()
    }

    @Test fun metadataEditsRejectReentryStaleCompletionAndChangedProposal() {
        for (mode in listOf("lock", "rekey", "replace", "proposal")) {
            val state = state()
            val entry = entry("Bank", "alice")
            state.add(entry)
            var nestedWrites = 0
            assertFalse(state.setTags(entry.getListId(), listOf("new")) { proposal ->
                assertFalse(state.setThumbnail(entry.getListId(), "Amazon") { nestedWrites++; true })
                when (mode) {
                    "lock" -> state.lock()
                    "rekey" -> state.updateKey(KeyGenerator.getInstance("AES").generateKey())
                    "replace" -> state.replace(entry, entry("Other", "bob"))
                    "proposal" -> proposal.single().setTags(arrayListOf("different"))
                }
                true
            })
            assertEquals(0, nestedWrites)
            if (mode == "rekey" || mode == "proposal") assertTrue(entry.getTags().isEmpty())
            state.lock()
        }
    }

    private fun motp() = Entry(
        Entry.OTPType.MOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Router", "admin",
        TokenCalculator.HashAlgorithm.SHA1, ArrayList()
    )

    @Test
    fun submittingAPinPersistsItAndMakesTheTokenCopyable() {
        val state = state()
        val entry = motp()
        state.add(entry)
        assertTrue(state.submitPin(entry.getListId(), "0123") { proposed ->
            assertEquals("", entry.getPin())
            assertEquals("0123", proposed.single().getPin())
            true
        })
        assertEquals("0123", entry.getPin())
        assertTrue(entry.hasCopyableToken())
    }

    @Test
    fun failedPinWritesRestoreTheOldPinAndAllowRetry() {
        val state = state()
        val entry = motp()
        state.add(entry)
        assertFalse(state.submitPin(entry.getListId(), "0123") { false })
        assertEquals("", entry.getPin())
        assertFalse(entry.hasCopyableToken())
        entry.setPin("9876")
        assertFalse(state.submitPin(entry.getListId(), "0123") { throw IllegalStateException("write") })
        assertEquals("9876", entry.getPin())
        assertTrue(state.submitPin(entry.getListId(), "0123") { true })
        assertEquals("0123", entry.getPin())
    }

    @Test
    fun invalidOrStalePinSubmissionsNeverPersist() {
        val state = state()
        val entry = motp()
        state.add(entry)
        var writes = 0
        val persist: (ArrayList<Entry>) -> Boolean = { writes++; true }
        val id = entry.getListId()
        assertFalse(state.submitPin(id, "", persist))
        assertFalse(state.submitPin(id, "1".repeat(com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TAG_CHARS + 1), persist))
        val time = entry("Service", "alice")
        state.add(time)
        assertFalse(state.submitPin(time.getListId(), "0123", persist))
        state.removeAt(0)
        assertFalse(state.submitPin(id, "0123", persist))
        val fresh = motp()
        state.add(fresh)
        val freshId = fresh.getListId()
        state.lock()
        assertFalse(state.submitPin(freshId, "0123", persist))
        assertEquals(0, writes)
    }

    @Test fun delayedPinAndCounterActionsRejectLockRekeyAndReplacement() {
        for (action in listOf("lock", "rekey", "replace")) {
            val state = state()
            val target = motp()
            state.add(target)
            assertFalse(state.submitPin(target.getListId(), "0123") {
                when (action) {
                    "lock" -> state.lock()
                    "rekey" -> state.updateKey(KeyGenerator.getInstance("AES").generateKey())
                    else -> state.replace(target, motp())
                }
                true
            })
            assertEquals("", target.getPin())
            state.lock()

            val counters = state()
            val hotp = hotp()
            counters.add(hotp)
            assertFalse(counters.advanceCounter(hotp.getListId()) {
                when (action) {
                    "lock" -> counters.lock()
                    "rekey" -> counters.updateKey(KeyGenerator.getInstance("AES").generateKey())
                    else -> counters.replace(hotp, hotp(8))
                }
                true
            })
            assertEquals(7L, hotp.getCounter())
            counters.lock()
        }
    }

    @Test fun nestedPinAndCounterCommitsAreRejectedWithoutWrites() {
        val state = state()
        val target = motp()
        val other = hotp()
        state.add(target); state.add(other)
        var nestedWrites = 0
        assertTrue(state.submitPin(target.getListId(), "0123") {
            assertFalse(state.advanceCounter(other.getListId()) { nestedWrites++; true })
            true
        })
        assertTrue(state.advanceCounter(other.getListId()) {
            assertFalse(state.submitPin(target.getListId(), "9876") { nestedWrites++; true })
            true
        })
        assertEquals(0, nestedWrites)
        assertEquals("0123", target.getPin())
        assertEquals(8L, other.getCounter())
        state.lock()
    }

    @Test fun documentMutationsAdoptOnlyAcceptedCurrentResults() {
        val locked = state()
        locked.add(entry("Bank", "alice"))
        assertFalse(locked.commitAdd(entry("Other", "bob")) { proposed ->
            assertEquals(2, proposed.size)
            locked.lock()
            true
        })
        assertTrue(locked.isLocked)
        assertEquals(0, locked.entries().size)

        val rekeyed = state()
        val existing = entry("Bank", "alice")
        rekeyed.add(existing)
        assertFalse(rekeyed.commitReplace(existing, entry("Renamed", "alice")) {
            rekeyed.updateKey(KeyGenerator.getInstance("AES").generateKey())
            true
        })
        assertTrue(rekeyed.entries().single() === existing)
        assertEquals("Bank", existing.getIssuer())

        val nested = state()
        nested.add(entry("Bank", "alice"))
        var writes = 0
        assertTrue(nested.commitAdd(entry("Other", "bob")) {
            assertFalse(nested.commitMove(0, 1) { writes++; true })
            true
        })
        assertEquals(0, writes)
        assertEquals(2, nested.entries().size)
        nested.lock()
    }

    @Test fun usageStampIsProposedBeforeChangingTheLiveEntry() {
        val state = state()
        val entry = entry("Bank", "alice")
        state.add(entry)
        var writes = 0
        assertFalse(state.recordUse(entry.getListId(), 42L) { proposed ->
            writes++
            assertEquals(0L, entry.getLastUsed())
            assertEquals(0L, entry.getUsedFrequency())
            assertEquals(42L, proposed.single().getLastUsed())
            assertEquals(1L, proposed.single().getUsedFrequency())
            state.lock()
            true
        })
        assertEquals(0L, entry.getLastUsed())
        state.lock()

        val rekeyed = state()
        val live = entry("Other", "bob")
        rekeyed.add(live)
        assertFalse(rekeyed.recordUse(live.getListId(), 7L) {
            rekeyed.updateKey(KeyGenerator.getInstance("AES").generateKey())
            true
        })
        assertEquals(0L, live.getUsedFrequency())
        assertTrue(rekeyed.recordUse(live.getListId(), 7L) { true })
        assertEquals(7L, live.getLastUsed())
        assertEquals(1L, live.getUsedFrequency())
        rekeyed.lock()
    }

    @Test fun commonSessionAuthorityOwnsDesktopLockAndRekey() {
        val state = state()
        assertFalse(state.isLocked)
        state.lock()
        assertTrue(state.isLocked)
        val lockedGeneration = state.generation
        state.lock()
        assertEquals(lockedGeneration, state.generation)

        val rekeyed = state()
        assertFalse(rekeyed.isLocked)
        val before = rekeyed.generation
        rekeyed.updateKey(KeyGenerator.getInstance("AES").generateKey())
        assertEquals(before + 1, rekeyed.generation)
        assertFalse(rekeyed.isLocked)
        rekeyed.lock()
        assertTrue(rekeyed.isLocked)
        assertEquals(before + 2, rekeyed.generation)
    }

    @Test fun borrowedReadsCannotReorderOrResizeTheLiveVault() {
        val state = state()
        val first = entry("First", "alice")
        val second = entry("Second", "bob")
        state.add(first)
        state.add(second)
        // The owner hands out a borrowed view; resizing or reordering it is rejected outright, so a
        // host can never build a list the vault does not hold.
        val borrowed = state.entries()
        var reordered = false
        try { (borrowed as MutableList<Entry>).clear() } catch (_: UnsupportedOperationException) { reordered = true }
        assertTrue(reordered)
        assertEquals(listOf(first, second), state.entries())
        assertEquals(2, state.size())
        assertTrue(state.entryAt(0) === first)
        assertTrue(state.entryAt(1) === second)
        assertTrue(state.containsEntry(second))
        assertFalse(state.containsEntry(entry("Ghost", "mallory")))
        assertEquals(first.getListId(), state.entryById(first.getListId())!!.getListId())
        state.lock()
    }

    @Test fun restoredDocumentIsValidatedAndAdmittedBeforeInstallation() {
        val state = state()
        val existing = entry("Bank", "alice")
        state.add(existing)
        val restored = arrayListOf(entry("Restored", "bob"))
        val rekeyed = state.also { }
        assertFalse(rekeyed.commitRestored(restored, destroyPrevious = true) { proposed ->
            assertEquals(1, proposed.size)
            rekeyed.updateKey(KeyGenerator.getInstance("AES").generateKey())
            true
        })
        assertTrue(rekeyed.entries().single() === existing)
        assertFalse(rekeyed.commitRestored(restored, destroyPrevious = true) { false })
        assertTrue(rekeyed.entries().single() === existing)
        assertTrue(rekeyed.commitRestored(restored, destroyPrevious = true) { true })
        assertEquals(listOf("bob"), rekeyed.entries().map { it.getLabel() })
        assertTrue(rekeyed.entries().none { it === existing })
        assertEquals("", existing.getIssuer())
        rekeyed.lock()
    }

    private fun hotp(counter: Long = 7L) = Entry(
        Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", counter, 6, "Bank", "alice",
        TokenCalculator.HashAlgorithm.SHA1, ArrayList()
    )

    @Test
    fun confirmedCounterIsPersistedBeforeReportingSuccess() {
        val state = state()
        val entry = hotp()
        state.add(entry)
        var writes = 0
        assertTrue(state.advanceCounter(entry.getListId()) { proposed ->
            writes++
            assertEquals(7L, entry.getCounter())
            assertEquals(8L, proposed.single().getCounter())
            true
        })
        assertEquals(1, writes)
        assertEquals(8L, entry.getCounter())
    }

    @Test
    fun failedCounterWritesRollBackAndRetryOnlyAdvancesOnce() {
        val state = state()
        val entry = hotp()
        state.add(entry)
        assertFalse(state.advanceCounter(entry.getListId()) { false })
        assertEquals(7L, entry.getCounter())
        assertFalse(state.advanceCounter(entry.getListId()) { throw IllegalStateException("write failed") })
        assertEquals(7L, entry.getCounter())
        assertTrue(state.advanceCounter(entry.getListId()) { true })
        assertEquals(8L, entry.getCounter())
    }

    @Test
    fun delayedCounterActionCannotWriteAfterRemovalOrLock() {
        val state = state()
        val first = hotp()
        state.add(first)
        val id = first.getListId()
        state.removeAt(0)
        state.add(hotp())
        var writes = 0
        assertFalse(state.advanceCounter(id) { writes++; true })
        val nextId = state.entries().single().getListId()
        state.lock()
        assertFalse(state.advanceCounter(nextId) { writes++; true })
        assertEquals(0, writes)
    }

    @Test
    fun counterActionRejectsTimeTokensAndExhaustedCounters() {
        val state = state()
        val time = entry("Service", "alice")
        state.add(time)
        var writes = 0
        assertFalse(state.advanceCounter(time.getListId()) { writes++; true })
        val exhausted = hotp(Long.MAX_VALUE - 1L)
        state.add(exhausted)
        assertFalse(state.advanceCounter(exhausted.getListId()) { writes++; true })
        assertEquals(0, writes)
        assertEquals(Long.MAX_VALUE - 1L, exhausted.getCounter())
    }

    @Test
    fun addReplaceAndRemoveMutateTheProjection() {
        val state = state()
        val first = entry("Issuer A", "alice")
        val second = entry("Issuer B", "bob")

        assertTrue(state.add(first))
        assertFalse(state.add(first)) // equal entries are not duplicated
        assertTrue(state.add(second))
        assertEquals(2, state.ui().rows().size())

        val replacement = entry("Issuer A", "alice-renamed")
        assertTrue(state.replace(first, replacement))
        assertEquals(2, state.ui().rows().size())
        assertEquals("alice-renamed", state.entries().first { it.getIssuer() == "Issuer A" }.getLabel())

        assertNotNull(state.removeAt(0))
        assertEquals(1, state.entries().size)
    }

    @Test
    fun replaceKeepsTheManualPositionAndRowIdentity() {
        val state = state()
        val first = entry("Issuer A", "alice")
        val second = entry("Issuer B", "bob")
        state.add(first)
        state.add(second)
        val originalId = first.getListId()

        val replacement = entry("Issuer A", "alice-renamed")
        assertTrue(state.replace(first, replacement))

        // The edited entry stays first instead of being appended, and keeps the old list id.
        assertEquals(0, state.entries().indexOf(replacement))
        assertEquals(originalId, replacement.getListId())
        assertEquals("bob", state.entries()[1].getLabel())
    }

    @Test
    fun searchNarrowsTheProjectionAndABlankQueryRestoresIt() {
        val state = state()
        state.add(entry("GitHub", "alice"))
        state.add(entry("GitLab", "bob"))
        state.add(entry("Amazon", "orders"))

        state.ui().search("git")
        assertEquals(2, state.ui().rows().size())

        state.ui().search("amazon")
        assertEquals(1, state.ui().rows().size())
        assertEquals("Amazon", state.ui().rows().get(0).getIssuer())

        state.ui().search("")
        assertEquals(3, state.ui().rows().size())
    }

    @Test
    fun tagFilteringUsesTheCoreProjection() {
        val state = state()
        val tagged = Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Tagged", "t",
            TokenCalculator.HashAlgorithm.SHA1, arrayListOf("work"))
        state.add(tagged)
        state.add(entry("Untagged", "u"))

        state.ui().tags(listOf("work"), false, Constants.TagFunctionality.SINGLE)
        assertEquals(1, state.ui().rows().size())
        assertEquals("Tagged", state.ui().rows().get(0).getIssuer())

        state.ui().tags(emptyList(), false)
        assertEquals(2, state.ui().rows().size())
    }

    @Test
    fun tagSearchAndCategoryComposeAcrossMutations() {
        val state = state()
        val first = entry("Service", "alice").apply { setTags(arrayListOf("work", "東京")) }
        val second = entry("Service", "bob").apply { setTags(arrayListOf("personal")) }
        val noTags = entry("Service", "charlie")
        val note = Entry(Entry.OTPType.NOTE, "body", "", "alice note", arrayListOf("work"))
        listOf(first, second, noTags, note).forEach { state.add(it) }
        state.ui().category(EntryListPresentation.Category.OTP)
        state.ui().tags(listOf("work"), false)
        state.ui().search("alice")
        assertEquals(1, state.ui().rows().size())
        assertEquals("alice", state.ui().rows().get(0).getLabel())
        state.ui().search("bob")
        assertEquals(0, state.ui().rows().size())
        state.ui().search("")
        assertEquals(1, state.ui().rows().size())
        // New and removed rows do not drop the active filter.
        val third = entry("Service", "dave").apply { setTags(arrayListOf("work")) }
        state.add(third)
        assertEquals(2, state.ui().rows().size())
        state.removeAt(state.entries().indexOf(third))
        assertEquals(1, state.ui().rows().size())
        state.ui().category(EntryListPresentation.Category.NOTES)
        state.ui().reapply()
        assertEquals("alice note", state.ui().rows().get(0).getLabel())
        state.ui().category(EntryListPresentation.Category.OTP)
        state.ui().tags(emptyList(), true)
        assertEquals(1, state.ui().rows().size())
        assertEquals("charlie", state.ui().rows().get(0).getLabel())
        state.ui().tags(listOf("work", "東京"), false, Constants.TagFunctionality.AND)
        assertEquals(1, state.ui().rows().size())
        state.ui().tags(emptyList(), false)
        assertEquals(3, state.ui().rows().size())
    }

    @Test
    fun sortModesOrderTheVisibleProjectionAndKeepTheFilters() {
        val state = state()
        val zeta = entry("Zeta", "charlie")
        val beta = entry("Beta", "alice")
        val alpha = entry("Alpha", "bob")
        zeta.setLastUsed(3_000L); beta.setLastUsed(2_000L); alpha.setLastUsed(1_000L)
        zeta.setUsedFrequency(2); beta.setUsedFrequency(4); alpha.setUsedFrequency(7)
        // Vault order: charlie, alice, bob.
        listOf(zeta, beta, alpha).forEach { assertTrue(state.add(it)) }

        fun order() = (0 until state.ui().rows().size()).map { state.ui().rows().get(it).getLabel() }

        // Unchanged by default: the vault order is preserved, exactly like the Android default.
        assertEquals(listOf("charlie", "alice", "bob"), order())
        state.ui().sort(Constants.SortMode.ISSUER)
        assertEquals(listOf("bob", "alice", "charlie"), order()) // Alpha, Beta, Zeta
        state.ui().sort(Constants.SortMode.LABEL)
        assertEquals(listOf("alice", "bob", "charlie"), order())
        state.ui().sort(Constants.SortMode.LAST_USED)
        assertEquals(listOf("charlie", "alice", "bob"), order())
        state.ui().sort(Constants.SortMode.MOST_USED)
        assertEquals(listOf("bob", "alice", "charlie"), order())

        // An active search survives an order change, and going back to unsorted restores the
        // vault order instead of freezing the last sort. ("a" matches every entry here.)
        state.ui().search("a")
        state.ui().sort(Constants.SortMode.ISSUER)
        assertEquals(listOf("bob", "alice", "charlie"), order())
        state.ui().search("")
        state.ui().sort(Constants.SortMode.UNSORTED)
        assertEquals(listOf("charlie", "alice", "bob"), order())
    }

    @Test
    fun manualOrderMovesRowsOnlyInTheUnsortedUnfilteredView() {
        val state = state()
        val first = entry("Zeta", "charlie")
        val second = entry("Alpha", "bob")
        val third = entry("Beta", "alice")
        listOf(first, second, third).forEach { assertTrue(state.add(it)) }
        state.ui().category(EntryListPresentation.Category.OTP)

        fun order() = (0 until state.ui().rows().size()).map { state.ui().rows().get(it).getLabel() }
        assertEquals(listOf("charlie", "bob", "alice"), order())

        // The shared canDrag() rule allows a swap in the unsorted, unfiltered view.
        assertTrue(state.ui().rows().canDrag())
        assertTrue(state.move(0, 1))
        assertEquals(listOf("bob", "charlie", "alice"), order())
        // The swap is in the vault order too, not only in the projection.
        assertEquals(listOf("bob", "charlie", "alice"), state.entries().map { it.getLabel() })

        // Out-of-range rows are refused rather than throwing.
        assertFalse(state.move(0, 5))
        assertFalse(state.move(-1, 0))

        // A tag filter, a search or a sort order each end the manual view, exactly as Android's
        // drag handle disappears in those cases.
        state.ui().tags(listOf("work"), false)
        assertFalse(state.ui().rows().canDrag())
        assertFalse(state.move(0, 1))
        state.ui().tags(emptyList(), false)
        state.ui().search("b")
        assertFalse(state.ui().rows().canDrag())
        assertFalse(state.move(0, 1))
        state.ui().search("")
        state.ui().sort(Constants.SortMode.LABEL)
        assertFalse(state.ui().rows().canDrag())
        assertFalse(state.move(0, 1))
        // Returning to the unsorted view restores the manual order, which never changed.
        state.ui().sort(Constants.SortMode.UNSORTED)
        assertEquals(listOf("bob", "charlie", "alice"), order())
    }

    @Test
    fun aLiveSearchSurvivesTabAndTagChangesLikeAndroid() {
        val state = state()
        val alice = entry("Service", "alice").apply { setTags(arrayListOf("work")) }
        val bob = entry("Service", "bob").apply { setTags(arrayListOf("work")) }
        val note = Entry(Entry.OTPType.NOTE, "body", "", "alice note", arrayListOf("work"))
        listOf(alice, bob, note).forEach { assertTrue(state.add(it)) }
        state.ui().category(EntryListPresentation.Category.OTP)

        fun labels() = (0 until state.ui().rows().size()).map { state.ui().rows().get(it).getLabel() }

        // Android's setCategory()/filterByTags() call clearFilter() only to drop the in-flight
        // Filter; refreshTags() re-runs the stored query, so the search keeps applying. The
        // sandbox check "the adapter keeps a live search across tag and sort refreshes" pins the
        // same rule on the Android side. Here the selection is one VaultFilter, changed through the
        // state so that the next refresh applies it instead of resetting it.
        state.ui().search("alice")
        assertEquals(listOf("alice"), labels())
        state.ui().tags(listOf("work"), false)
        assertEquals(listOf("alice"), labels())
        state.ui().category(EntryListPresentation.Category.NOTES)
        assertEquals(listOf("alice note"), labels())
        state.ui().category(EntryListPresentation.Category.OTP)
        assertEquals(listOf("alice"), labels())

        // Dropping the query restores the tag filter rather than the whole vault.
        state.ui().search("")
        assertEquals(listOf("alice", "bob"), labels())
    }

    @Test
    fun theSelectionIsOnePresenterFilterWithTheDesktopCombination() {
        val state = state()
        // Desktop semantics: a search and a tag choice narrow together, unlike Android's search
        // overriding the tags. That difference is a value on the shared filter, not a second
        // implementation, and the vault itself stores no selection at all.
        assertEquals(VaultFilterCombination.SEARCH_AND_TAGS, state.ui().filter.combination)

        state.ui().search("alice", listOf(Constants.SearchIncludes.LABEL))
        state.ui().tags(listOf("work"), false, Constants.TagFunctionality.AND)
        state.ui().category(EntryListPresentation.Category.NOTES)
        state.ui().sort(Constants.SortMode.LABEL)
        val filter = state.ui().filter
        assertEquals("alice", filter.query)
        assertEquals(listOf(Constants.SearchIncludes.LABEL), filter.searchIncludes)
        assertEquals(listOf("work"), filter.selectedTags)
        assertEquals(Constants.TagFunctionality.AND, filter.tagFunctionality)
        assertEquals(EntryListPresentation.Category.NOTES, filter.category)
        assertEquals(Constants.SortMode.LABEL, filter.sortMode)

        // A mutation refreshes the vault; the presenter keeps its selection and the next frame
        // still applies it.
        state.add(entry("Service", "alice"))
        state.refreshProjection()
        assertEquals(filter, state.ui().filter)
        assertEquals(0, state.ui().rows().size()) // No notes in the vault, and the NOTES tab is selected.

        // Locking the vault forgets the selection: the presenter refuses to build a frame and
        // drops its revealed content, so a re-unlock cannot resurrect a filter or a tab.
        state.ui().presenter.lock()
        assertTrue(state.ui().presenter.frame(0L).cards.isEmpty())
        state.lock()
        assertTrue(state.isLocked)
    }

    @Test
    fun sameTagFiltersEveryCategoryIncludingBothPasswordKinds() {
        val state = state()
        val csv = "name,url,username,password\nsite,https://example.test,alice,secret\n".toByteArray()
        val items = listOf(entry("", "OTP"),
            Entry(Entry.OTPType.NOTE, "note", "", "Note", arrayListOf()),
            Entry.sshKey("public", "private", "", "Key", arrayListOf()),
            PasswordImport.prepare(csv, "p.csv", PasswordImport.Mode.INDIVIDUAL).single(),
            PasswordImport.prepare(csv, "p.csv", PasswordImport.Mode.ARCHIVE).single())
        items.forEach { it.setTags(arrayListOf("shared")); assertTrue(state.add(it)) }
        state.ui().tags(listOf("shared"), false)
        for ((category, count) in listOf(EntryListPresentation.Category.OTP to 1,
            EntryListPresentation.Category.NOTES to 1, EntryListPresentation.Category.SSH_KEYS to 1,
            EntryListPresentation.Category.PASSWORDS to 2)) {
            state.ui().category(category)
            state.ui().reapply()
            assertEquals(count, state.ui().rows().size())
            state.ui().search("shared")
            assertEquals(count, state.ui().rows().size())
            state.ui().search("")
        }
    }

    @Test
    fun aTokenTickPopulatesCachedOtps() {
        val state = state()
        state.add(entry("Issuer", "label"))
        assertEquals(null, state.entries()[0].getCurrentOTP())

        val updated = state.refreshTokens()
        assertEquals(1, updated)
        assertNotNull(state.entries()[0].getCurrentOTP())
        assertEquals(6, state.entries()[0].getCurrentOTP()!!.length)
    }
}
