package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The unlocked-vault owner is shared engine state, so a host that is not the desktop client can
 * construct it with only its own key type, a wipe callback and a persistence callback. These tests
 * use a plain [String] key to prove the owner needs no platform crypto type, and they pin the rules
 * a host may not re-derive: who owns the entry list, when a key is wiped, and that a borrowed read
 * can never resized or reorder the vault.
 */
class VaultSessionStateTest {

    private val wiped = ArrayList<String>()
    private val saves = ArrayList<Int>()

    private fun state(key: String = "key-1") = VaultSessionState<String>(key, { wiped.add(it) })

    private fun entry(label: String, issuer: String = "GitHub") = Entry(
        Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, issuer, label,
        TokenCalculator.HashAlgorithm.SHA1)

    private fun persist(proposed: ArrayList<Entry>): Boolean {
        saves.add(proposed.size)
        return true
    }

    @Test fun aHostNeedsOnlyCapabilitiesToOwnTheList() {
        val state = state()
        val first = entry("alice")
        assertTrue(state.add(first))
        assertEquals(1, state.size())
        assertTrue(first === state.entryAt(0))
        assertTrue(first === state.entryById(first.getListId()))
        assertTrue(state.containsEntry(first))
        state.lock()
    }

    @Test fun borrowedReadsCannotResizeOrReorderTheVault() {
        val state = state()
        state.add(entry("alice"))
        state.add(entry("bob"))
        val borrowed = state.entries()
        var rejected = false
        try { (borrowed as MutableList<Entry>).clear() } catch (_: UnsupportedOperationException) {
            rejected = true
        }
        assertTrue(rejected)
        assertEquals(2, state.size())
        assertEquals(listOf("alice", "bob"), state.entries().map { it.getLabel() })
        state.lock()
    }

    @Test fun aFailedWriteLeavesTheLiveVaultUntouched() {
        val state = state()
        val first = entry("alice")
        state.add(first)
        assertEquals(null, state.importEntries(arrayListOf(entry("bob")), 1L) { false })
        assertFalse(state.recordUse(first.getListId(), 1L) { false })
        assertEquals(0L, first.getUsedFrequency())
        assertEquals(1, state.size())
        assertTrue(state.containsEntry(first))
        state.lock()
    }

    @Test fun lockWipesTheKeyOnceThroughTheHostCallback() {
        val state = state("key-1")
        state.lock()
        assertTrue(state.isLocked)
        assertEquals(listOf("key-1"), wiped)
        state.lock()
        assertEquals(listOf("key-1"), wiped)
    }

    @Test fun aLockedSessionRejectsEveryMutationAndDelayedAdoption() {
        val state = state()
        state.add(entry("alice"))
        val live = state.entryAt(0)!!
        state.lock()
        assertEquals(0, state.size())
        assertNull(state.entryAt(0))
        assertFalse(state.containsEntry(live))
        assertEquals(null, state.importEntries(arrayListOf(entry("bob")), 1L) { persist(it) })
        assertFalse(state.recordUse(live.getListId(), 1L) { persist(it) })
        assertFalse(state.adoptCounter(live.getListId(), 3L))
        assertEquals(emptyList<Int>(), saves)
    }

}
