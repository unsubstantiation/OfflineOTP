package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BackupTaskCompletionTest {
    private class Mutex : AutomaticBackupMutex {
        var held = false
        override fun lock() { check(!held); held = true }
        override fun unlock() { check(held); held = false }
    }
    @Test fun queuedCancellationNotifiesOnceAndCannotBecomeLateSuccess() {
        val results = mutableListOf<Boolean>(); val mutex = Mutex()
        val completion = BackupTaskCompletion(mutex) { assertFalse(mutex.held); results.add(it) }
        completion.cancelled(); completion.cancelled(); completion.started(); completion.finish(true)
        assertEquals(listOf(false), results)
    }
    @Test fun inFlightCancellationWaitsForWorkerCleanup() {
        val results = mutableListOf<Boolean>(); val mutex = Mutex()
        val completion = BackupTaskCompletion(mutex) { assertFalse(mutex.held); results.add(it) }
        completion.started(); completion.cancelled(); completion.cancelled()
        assertTrue(results.isEmpty())
        completion.finish(false); completion.finish(true)
        assertEquals(listOf(false), results)
    }
    @Test fun completedSuccessSurvivesFinallyAndLateCancel() {
        val results = mutableListOf<Boolean>()
        val completion = BackupTaskCompletion(Mutex(), results::add)
        completion.started(); completion.finish(true); completion.finish(false); completion.cancelled()
        assertEquals(listOf(true), results)
    }
    @Test fun throwingOrReentrantCallbackCannotDuplicateReleaseOrDeadlock() {
        val mutex = Mutex(); var calls = 0
        lateinit var completion: BackupTaskCompletion
        completion = BackupTaskCompletion(mutex) {
            calls++; completion.finish(false); completion.cancelled(); error("Notification failure")
        }
        assertFails { completion.finish(true) }
        assertFalse(mutex.held); completion.finish(true); assertEquals(1, calls)
    }
}
