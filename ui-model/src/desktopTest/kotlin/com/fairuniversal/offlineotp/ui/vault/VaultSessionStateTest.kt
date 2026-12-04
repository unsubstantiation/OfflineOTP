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
        TokenCalculator.HashAlgorithm.SHA1, ArrayList()
    )

    private fun persist(proposed: ArrayList<Entry>): Boolean {
        saves.add(proposed.size)
        return true
    }

    @Test fun aHostNeedsOnlyCapabilitiesToOwnTheList() {
        val state = state()
        val first = entry("alice")
        assertTrue(state.commitAdd(first) { persist(it) })
        assertEquals(1, state.size())
        assertTrue(first === state.entryAt(0))
        assertTrue(first === state.entryById(first.getListId()))
        assertTrue(state.containsEntry(first))
        assertEquals(listOf(1), saves)
        state.lock()
    }

    @Test fun borrowedReadsCannotResizeOrReorderTheVault() {
        val state = state()
        state.commitAdd(entry("alice")) { persist(it) }
        state.commitAdd(entry("bob")) { persist(it) }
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
        state.commitAdd(first) { persist(it) }
        val rejected = entry("bob")
        assertFalse(state.commitAdd(rejected) { _ -> false })
        assertEquals(1, state.size())
        assertFalse(state.containsEntry(rejected))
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

    @Test fun replacingTheKeyWipesOnlyTheSupersededMaterial() {
        val state = state("key-1")
        state.updateKey("key-2")
        assertEquals("key-2", state.key)
        assertEquals(listOf("key-1"), wiped)
        state.updateKey("key-2")
        assertEquals(listOf("key-1"), wiped)
        state.lock()
        assertEquals(listOf("key-1", "key-2"), wiped)
    }

    @Test fun aLockedSessionRejectsEveryMutationAndDelayedAdoption() {
        val state = state()
        state.commitAdd(entry("alice")) { persist(it) }
        val live = state.entryAt(0)!!
        state.lock()
        assertEquals(0, state.size())
        assertNull(state.entryAt(0))
        assertFalse(state.containsEntry(live))
        assertFalse(state.commitAdd(entry("bob")) { persist(it) })
        assertFalse(state.recordUse(live.getListId(), 1L) { persist(it) })
        assertFalse(state.deleteEntry(live.getListId()) { persist(it) })
        assertFalse(state.adoptCounter(live.getListId(), 3L))
    }

    @Test fun tokenRefreshIsOwnerStateNotHostState() {
        val state = state()
        state.commitAdd(entry("alice")) { persist(it) }
        assertEquals(1, state.refreshTokens())
        state.lock()
        assertEquals(0, state.refreshTokens())
    }
}
