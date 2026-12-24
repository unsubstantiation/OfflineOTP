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
import javax.crypto.KeyGenerator

class DesktopVaultStateTest {

    private fun state() = DesktopVaultState(KeyGenerator.getInstance("AES").generateKey())

    private fun entry(issuer: String, label: String, secret: String = "JBSWY3DPEHPK3PXP"): Entry =
        Entry(Entry.OTPType.TOTP, secret, 30, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1)

    @Test fun explicitMetadataEditsPersistProposalsBeforeChangingLiveFields() {
        val state = state()
        val hotp = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Bank", "alice",
            TokenCalculator.HashAlgorithm.SHA1)
        state.add(hotp)
        val id = hotp.getListId()
        assertTrue(state.setCounter(id, 7) { proposed ->
            assertEquals(0L, hotp.getCounter())
            assertEquals(7L, proposed.single().getCounter())
            assertFalse(proposed.single() === hotp)
            true
        })
        assertEquals(7L, hotp.getCounter())
        assertFalse(state.setCounter(id, 9) { throw IllegalStateException("IO") })
        assertEquals(7L, hotp.getCounter())
        state.lock()
    }

    @Test fun documentMutationsAdoptOnlyAcceptedCurrentResults() {
        val locked = state()
        val bank = entry("Bank", "alice")
        locked.add(bank)
        assertFalse(locked.commitReplace(bank, entry("Other", "bob")) { proposed ->
            assertEquals("Other", proposed.single().getIssuer())
            locked.lock()
            true
        })
        assertTrue(locked.isLocked)
        assertEquals(0, locked.entries().size)

        val nested = state()
        val first = entry("Bank", "alice")
        nested.add(first); nested.add(entry("Other", "bob"))
        var writes = 0
        assertTrue(nested.commitReplace(first, entry("Renamed", "alice")) {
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

        val fresh = state()
        val live = entry("Other", "bob")
        fresh.add(live)
        assertTrue(fresh.recordUse(live.getListId(), 7L) { true })
        assertEquals(7L, live.getLastUsed())
        assertEquals(1L, live.getUsedFrequency())
        fresh.lock()
    }

    @Test fun commonSessionAuthorityOwnsTheDesktopLock() {
        val state = state()
        assertFalse(state.isLocked)
        state.lock()
        assertTrue(state.isLocked)
        val lockedGeneration = state.generation
        state.lock()
        assertEquals(lockedGeneration, state.generation)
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
        assertFalse(state.commitRestored(restored, destroyPrevious = true) { false })
        assertTrue(state.entries().single() === existing)
        assertTrue(state.commitRestored(restored, destroyPrevious = true) { true })
        assertEquals(listOf("bob"), state.entries().map { it.getLabel() })
        assertTrue(state.entries().none { it === existing })
        assertEquals("", existing.getIssuer())
        state.lock()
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
    fun searchAndCategoryComposeAcrossMutations() {
        val state = state()
        val first = entry("Service", "alice")
        val second = entry("Service", "bob")
        val note = Entry(Entry.OTPType.NOTE, "body", "", "alice note")
        listOf(first, second, note).forEach { state.add(it) }
        state.ui().category(EntryListPresentation.Category.OTP)
        state.ui().search("alice")
        assertEquals(1, state.ui().rows().size())
        assertEquals("alice", state.ui().rows().get(0).getLabel())
        val third = entry("Service", "alice-new")
        state.add(third)
        assertEquals(2, state.ui().rows().size())
        state.removeAt(state.entries().indexOf(third))
        assertEquals(1, state.ui().rows().size())
        state.ui().category(EntryListPresentation.Category.NOTES)
        assertEquals("alice note", state.ui().rows().get(0).getLabel())
        state.ui().category(EntryListPresentation.Category.OTP)
        state.ui().search("")
        assertEquals(2, state.ui().rows().size())
    }

    @Test
    fun aLiveSearchSurvivesTabChangesLikeAndroid() {
        val state = state()
        val alice = entry("Service", "alice")
        val bob = entry("Service", "bob")
        val note = Entry(Entry.OTPType.NOTE, "body", "", "alice note")
        listOf(alice, bob, note).forEach { assertTrue(state.add(it)) }
        state.ui().category(EntryListPresentation.Category.OTP)

        fun labels() = (0 until state.ui().rows().size()).map { state.ui().rows().get(it).getLabel() }

        // Selection belongs to the shared presenter and survives projection refreshes.
        state.ui().search("alice")
        assertEquals(listOf("alice"), labels())
        assertEquals(listOf("alice"), labels())
        state.ui().category(EntryListPresentation.Category.NOTES)
        assertEquals(listOf("alice note"), labels())
        state.ui().category(EntryListPresentation.Category.OTP)
        assertEquals(listOf("alice"), labels())

        // Dropping the query restores the complete selected category.
        state.ui().search("")
        assertEquals(listOf("alice", "bob"), labels())
    }

    @Test
    fun theSelectionIsOnePresenterFilter() {
        val state = state()
        state.ui().search("alice", listOf(Constants.SearchIncludes.LABEL))
        state.ui().category(EntryListPresentation.Category.NOTES)
        val filter = state.ui().filter
        assertEquals("alice", filter.query)
        assertEquals(listOf(Constants.SearchIncludes.LABEL), filter.searchIncludes)
        assertEquals(EntryListPresentation.Category.NOTES, filter.category)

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
    fun categoriesIncludeBothPasswordKinds() {
        val state = state()
        val csv = "name,url,username,password\nsite,https://example.test,alice,secret\n".toByteArray()
        val items = listOf(entry("", "OTP"),
            Entry(Entry.OTPType.NOTE, "note", "", "Note"),
            Entry.sshKey("public", "private", "", "Key"),
            PasswordImport.prepare(csv, "p.csv", PasswordImport.Mode.INDIVIDUAL).single(),
            PasswordImport.prepare(csv, "p.csv", PasswordImport.Mode.ARCHIVE).single())
        items.forEach { assertTrue(state.add(it)) }
        for ((category, count) in listOf(EntryListPresentation.Category.OTP to 1,
            EntryListPresentation.Category.NOTES to 1, EntryListPresentation.Category.SSH_KEYS to 1,
            EntryListPresentation.Category.PASSWORDS to 2)) {
            state.ui().category(category)
            state.ui().reapply()
            assertEquals(count, state.ui().rows().size())
            state.ui().search("")
        }
    }

    @Test
    fun aTokenTickPopulatesCachedOtps() {
        val state = state()
        state.add(entry("Issuer", "label"))
        assertEquals(null, state.entries()[0].getCurrentOTP())

        state.ui().reapply()
        assertNotNull(state.entries()[0].getCurrentOTP())
        assertEquals(6, state.entries()[0].getCurrentOTP()!!.length)
    }
}
