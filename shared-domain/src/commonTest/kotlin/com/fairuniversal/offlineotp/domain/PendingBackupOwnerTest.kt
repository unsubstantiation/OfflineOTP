package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class PendingBackupOwnerTest {
    private class Store : PendingBackupStore {
        var current: PendingBackupMarker? = null
        var durable = true
        var failRead = false
        override fun read(): PendingBackupMarker? { check(!failRead); return current }
        override fun write(marker: PendingBackupMarker?): Boolean { current = marker; return durable }
    }
    private val store = Store()
    private var sequence = 0
    private val mutex = object : AutomaticBackupMutex {
        var held = false
        override fun lock() { check(!held); held = true }
        override fun unlock() { check(held); held = false }
    }
    private val owner = PendingBackupOwner(store, mutex) { (++sequence).toString() }

    @Test fun stagesPreserveFirstDigestAndRollbackOnlyTheirOwnVersion() {
        val first = owner.stage("original")
        val second = owner.stage("intermediate")
        assertEquals("original", second.marker.before)
        owner.rollback(first); assertEquals(second.marker, owner.read())
        owner.rollback(second); assertEquals(first.marker, owner.read())
        owner.rollback(first); assertNull(owner.read())
    }
    @Test fun failedDurabilityIsReportedWithoutInventingSuccessOrErasingPriorState() {
        val first = owner.stage("original")
        store.durable = false
        val second = owner.stage("new")
        assertFalse(second.durable); assertEquals(first.marker, second.previous)
        owner.rollback(second); assertEquals(first.marker, owner.read())
    }
    @Test fun duplicateOrStaleClaimsAreRejectedAndReleaseCanRunWithoutStorage() {
        val first = owner.stage("original")
        assertFalse(owner.claim("unknown")); assertTrue(owner.claim(first.marker.token))
        assertFalse(owner.claim(first.marker.token))
        store.failRead = true
        owner.release(first.marker.token); owner.release(first.marker.token)
        store.failRead = false
        assertTrue(owner.claim(first.marker.token))
        owner.clear(); assertNull(owner.read())
        assertFalse(owner.claim(first.marker.token))
    }
    @Test fun olderInFlightCopyPreventsDroppingReversionUntilReleased() {
        val first = owner.stage("original"); assertTrue(owner.claim(first.marker.token))
        val second = owner.stage("changed")
        assertFalse(owner.canDropReverted(second.marker, "original"))
        owner.release(first.marker.token)
        assertTrue(owner.canDropReverted(second.marker, "original"))
        assertFalse(owner.canDropReverted(first.marker, "original"))
        assertFalse(owner.canDropReverted(second.marker, null))
        assertFalse(owner.canDropReverted(second.marker, "different"))
    }
    @Test fun olderSuccessForcesNewerRetryInsteadOfErasingItsMarker() {
        val first = owner.stage("original"); owner.claim(first.marker.token)
        val second = owner.stage("changed")
        owner.complete(first.marker.token); owner.release(first.marker.token)
        assertEquals(PendingBackupMarker(second.marker.token, null), owner.read())
        assertFalse(owner.canDropReverted(second.marker, "original"))
        val third = owner.stage("original")
        assertNull(third.marker.before)
        owner.complete(third.marker.token); assertNull(owner.read())
    }
    @Test fun absentOriginalDigestIsNeverReplacedByLaterDigest() {
        owner.stage(null)
        assertNull(owner.stage("later").marker.before)
    }
    @Test fun persistenceReadFailureDoesNotLeaveClaimsMutexHeld() {
        val first = owner.stage("original")
        store.failRead = true
        assertFails { owner.claim(first.marker.token) }
        owner.release(first.marker.token)
        assertFalse(mutex.held)
        store.failRead = false
        assertTrue(owner.claim(first.marker.token))
    }
}
