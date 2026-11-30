package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupSessionTest {
    private class Clock : AutomaticBackupSessionExecution {
        class Timer(val delay: Long, val action: () -> Unit) : AutomaticBackupTimer {
            var cancelled = false
            var onCancel: () -> Unit = {}
            override fun cancel() { cancelled = true; onCancel() }
        }
        val workers = mutableListOf<() -> Unit>(); val deliveries = mutableListOf<() -> Unit>(); val timers = mutableListOf<Timer>()
        var failEnqueue = false; var failSchedule = false
        override fun mutex() = object : AutomaticBackupMutex {
            private var held = false
            override fun lock() { check(!held); held = true }
            override fun unlock() { check(held); held = false }
        }
        override fun enqueue(action: () -> Unit) { check(!failEnqueue); workers.add(action) }
        override fun dispatch(action: () -> Unit) { deliveries.add(action) }
        override fun schedule(delayMillis: Long, action: () -> Unit): AutomaticBackupTimer {
            check(!failSchedule)
            return Timer(delayMillis, action).also { timers.add(it) }
        }
        fun worker() { workers.removeAt(0)() }
        fun deliver() { deliveries.removeAt(0)() }
    }
    private class Directory : AutomaticBackupSessionDirectory {
        var references = 1; var closed = 0; var writes = 0; var result = true
        var onWrite: () -> Unit = {}
        var saved = byteArrayOf(); var extension = ""; var keep = 0
        override fun retainForWorker(): Boolean { if (references <= 0) return false; references++; return true }
        override fun releaseReference() { check(references > 0); references--; if (references == 0) closed++ }
        override fun write(encrypted: ByteArray, admission: BackupWorkAdmission, keep: Int, fileExtension: String): Boolean {
            check(references > 0); check(admission.active()); onWrite()
            if (!admission.active()) return false
            writes++; saved = encrypted.copyOf(); extension = fileExtension; this.keep = keep
            return result
        }
    }
    private class Port : AutomaticBackupSessionPort {
        var generation = 7L; var permitted = true; var requestPermitted = true
        var document: String? = "first"; var snapshot: ByteArray? = byteArrayOf(4, 3, 2, 1)
        var documents = 0; var snapshots = 0; var remembered = 0; var changes = 0
        val acquired = mutableListOf<Directory>(); val transferred = mutableListOf<ByteArray>()
        var onPrepare: () -> Unit = {}; var onSnapshot: () -> Unit = {}; var onChanged: () -> Unit = {}
        var onRemember: (BackupWorkAdmission) -> Unit = {}; var failPrepare = false
        override fun context() = AutomaticBackupSessionContext(generation, permitted)
        override fun configurationContext() = AutomaticBackupSessionContext(generation, permitted && requestPermitted)
        override fun prepareDirectory(): AutomaticBackupSessionDirectory {
            check(!failPrepare); onPrepare()
            return Directory().also { acquired.add(it) }
        }
        override fun snapshotDocument(): String? { documents++; onSnapshot(); return document }
        override fun snapshotVault(): ByteArray? {
            snapshots++; onSnapshot()
            return snapshot?.copyOf()?.also { transferred.add(it) }
        }
        override fun remember(settings: AutomaticBackupSessionSettings, admission: BackupWorkAdmission) {
            onRemember(admission); check(admission.active()); remembered++
        }
        override fun changed() { changes++; onChanged() }
    }
    private val clock = Clock(); private val source = Port()
    private var seals = 0; private val documents = mutableListOf<String>(); private var encrypted: ByteArray? = null
    private var onSeal: () -> Unit = {}
    private val session = AutomaticBackupSession(clock, object : AutomaticBackupExportSealer {
        override fun seal(password: String, document: String): ByteArray {
            assertEquals("secret", password); seals++; documents.add(document); onSeal()
            return byteArrayOf(9, 8).also { encrypted = it }
        }
    })
    private fun settings(copy: Boolean = false, remember: Boolean = false) =
        AutomaticBackupSessionSettings(if (copy) "" else "secret", if (copy) "" else "secret", 15, 3, copy, remember)

    @Test fun capturesOneDetachedExportAndPublishesOnlyAfterMainDelivery() {
        assertTrue(session.configure(settings(), source))
        val directory = source.acquired.single()
        assertTrue(session.busy); assertEquals(2, directory.references)
        session.runNow(); assertEquals(1, source.documents)
        clock.worker(); assertTrue(session.busy); assertEquals(1, directory.references)
        assertContentEquals(byteArrayOf(9, 8), directory.saved); assertEquals("aes", directory.extension); assertEquals(3, directory.keep)
        assertTrue(assertNotNull(encrypted).all { it == 0.toByte() })
        clock.deliver(); assertFalse(session.busy); assertTrue(session.enabled)
        assertEquals(900000, clock.timers.single().delay)
        session.disable(); session.disable(); assertEquals(0, directory.references); assertEquals(1, directory.closed)
    }
    @Test fun fullCopiesPreflightThenCaptureWithoutSerializingOrEncrypting() {
        assertTrue(session.configure(settings(copy = true, remember = true), source))
        assertEquals(2, source.snapshots); assertEquals(0, source.documents); assertEquals(1, source.remembered)
        assertTrue(source.transferred.all { bytes -> bytes.all { it == 0.toByte() } })
        clock.worker(); clock.deliver()
        assertEquals(0, seals); assertEquals("offlineotp", source.acquired.single().extension)
        assertContentEquals(byteArrayOf(4, 3, 2, 1), source.acquired.single().saved)
        assertContentEquals(byteArrayOf(4, 3, 2, 1), source.snapshot)
        session.disable(); assertFalse(session.vaultCopy)
    }
    @Test fun invalidConfigurationAndMissingPreflightCannotRememberOrQueue() {
        for (invalid in listOf(AutomaticBackupSessionSettings("secret", "different", 15, 3, false, true),
            AutomaticBackupSessionSettings("secret", "secret", 0, 3, false, true),
            AutomaticBackupSessionSettings("secret", "secret", 15, 0, false, true),
            AutomaticBackupSessionSettings("secret", "secret", 15, 3, true, true))) {
            assertFalse(session.configure(invalid, source))
        }
        assertTrue(source.acquired.isEmpty()); assertEquals(0, source.documents); assertEquals(0, source.remembered)
        source.snapshot = null
        assertFalse(session.configure(settings(copy = true, remember = true), source))
        assertEquals(1, source.acquired.single().closed); assertTrue(clock.workers.isEmpty()); assertEquals(0, source.remembered)
    }
    @Test fun cancellationBeforeWorkerAndAfterEncryptionRevokesWritesAndReleasesReferences() {
        assertTrue(session.configure(settings(), source))
        session.disable(); assertEquals(0, source.acquired.single().references)
        clock.worker(); assertEquals(0, seals); assertTrue(clock.deliveries.isEmpty())
        onSeal = { session.disable() }
        assertTrue(session.configure(settings(), source))
        clock.worker(); clock.deliver()
        assertEquals(0, source.acquired.last().writes); assertEquals(0, source.acquired.last().references)
        assertFalse(session.enabled); assertTrue(clock.timers.isEmpty())
    }
    @Test fun inFlightWorkRetainsItsGrantAfterDisableUntilProviderReturns() {
        assertTrue(session.configure(settings(), source))
        val directory = source.acquired.single()
        directory.onWrite = { session.disable(); assertEquals(1, directory.references); assertEquals(0, directory.closed) }
        clock.worker(); assertEquals(0, directory.references); assertEquals(1, directory.closed)
        clock.deliver(); assertFalse(session.enabled); assertEquals(0, directory.writes)
    }
    @Test fun savesCoalesceAndStaleTimerCannotRestartDisabledOrNewSession() {
        session.configure(settings(), source)
        source.document = "latest"; repeat(5) { session.vaultChanged() }
        assertEquals(1, clock.workers.size)
        clock.worker(); clock.deliver()
        val catchup = clock.timers.single(); assertEquals(1000, catchup.delay)
        repeat(5) { session.vaultChanged() }; assertEquals(1, clock.timers.size)
        catchup.action(); clock.worker(); clock.deliver()
        assertEquals(listOf("first", "latest"), documents); assertEquals(900000, clock.timers.last().delay)
        catchup.action(); assertTrue(clock.workers.isEmpty())
        val retired = clock.timers.last()
        session.disable(); session.configure(settings(), source)
        assertEquals(1, clock.workers.size)
        retired.action(); assertEquals(1, clock.workers.size)
        session.disable(); clock.worker(); assertTrue(retired.cancelled)
    }
    @Test fun snapshotReentryLockRekeyOrDisableCannotRestampOldData() {
        for (mode in 0..2) {
            val port = Port()
            port.onSnapshot = { when (mode) { 0 -> port.permitted = false; 1 -> port.generation++; else -> session.disable() } }
            assertFalse(session.configure(settings(), port))
            assertFalse(session.enabled); assertFalse(session.failed); assertTrue(clock.workers.isEmpty())
            assertEquals(0, port.acquired.single().references)
        }
    }
    @Test fun persistenceRevocationOrPrepareFailureCannotEnableOrLeakTheCandidateGrant() {
        source.failPrepare = true
        assertFalse(session.configure(settings(remember = true), source)); assertTrue(source.acquired.isEmpty())
        source.failPrepare = false
        source.onRemember = { source.requestPermitted = false; assertFalse(it.active()) }
        assertFalse(session.configure(settings(remember = true), source))
        assertFalse(session.enabled); assertEquals(0, source.remembered)
        assertEquals(0, source.acquired.single().references); assertTrue(clock.workers.isEmpty())
    }
    @Test fun configurationRequestAuthorityDoesNotBecomeLifetimeAdmission() {
        assertTrue(session.configure(settings(remember = true), source))
        source.requestPermitted = false
        clock.worker(); clock.deliver()
        assertTrue(session.enabled); session.vaultChanged(); assertEquals(1000, clock.timers.last().delay)
        session.disable()
    }
    @Test fun queuedOldCompletionCannotAffectReplacementSession() {
        session.configure(settings(), source); clock.worker()
        val late = clock.deliveries.removeAt(0)
        session.disable(); val replacement = Port()
        assertTrue(session.configure(settings(), replacement))
        late(); assertTrue(session.busy); assertTrue(session.enabled); assertTrue(clock.timers.isEmpty())
        session.disable(); clock.worker(); assertEquals(0, replacement.acquired.single().references)
    }
    @Test fun missingSnapshotProviderFailureAndSchedulingFailureKeepSanitizedFailureNotice() {
        source.document = null
        assertFalse(session.configure(settings(), source)); assertTrue(session.failed); assertTrue(clock.workers.isEmpty())
        assertEquals(0, source.acquired.single().references)
        source.document = "document"; assertTrue(session.configure(settings(), source))
        source.acquired.last().result = false
        clock.worker(); clock.deliver(); assertFalse(session.enabled); assertTrue(session.failed)
        assertTrue(session.message.contains("Existing backups were kept")); session.dismissNotice(); assertFalse(session.failed)
        assertTrue(session.configure(settings(), source)); clock.failSchedule = true
        clock.worker(); clock.deliver(); assertTrue(session.failed); assertFalse(session.enabled)
        assertEquals(0, source.acquired.last().references)
    }
    @Test fun queueFailureAndGenerationRevocationClearQueuedInputsAndNeverWrite() {
        clock.failEnqueue = true
        assertFalse(session.configure(settings(), source)); assertTrue(session.failed)
        assertEquals(0, source.acquired.single().references)
        clock.failEnqueue = false
        assertTrue(session.configure(settings(), source)); source.generation++; session.vaultChanged()
        clock.worker(); assertEquals(0, seals); assertFalse(session.enabled)
        assertEquals(0, source.acquired.last().references)
    }
    @Test fun notificationRevocationCancelsBeforeAnyDetachedWorkIsEnqueued() {
        source.onChanged = { source.permitted = false }
        assertFalse(session.configure(settings(), source))
        assertTrue(clock.workers.isEmpty()); assertFalse(session.enabled); assertFalse(session.busy)
        assertEquals(0, seals); assertEquals(0, source.acquired.single().references)
    }
    @Test fun reentrantReplacementFromNotificationCannotBeReportedAsTheOldConfiguration() {
        val replacement = Port()
        source.onChanged = {
            source.onChanged = {}
            session.disable()
            assertTrue(session.configure(settings(), replacement))
        }
        assertFalse(session.configure(settings(), source))
        assertTrue(session.enabled); assertTrue(session.busy)
        assertEquals(0, source.acquired.single().references)
        clock.worker(); clock.deliver()
        assertEquals(1, replacement.acquired.single().writes)
        assertEquals(0, source.acquired.single().writes)
        session.disable()
    }
    @Test fun cancellingAnOldTimerCannotReleaseAReentrantNewSession() {
        session.configure(settings(), source); clock.worker(); clock.deliver()
        val replacement = Port()
        clock.timers.single().onCancel = { assertTrue(session.configure(settings(), replacement)) }
        session.disable()
        assertTrue(session.enabled); assertTrue(session.busy)
        assertEquals(0, source.acquired.single().references)
        assertEquals(2, replacement.acquired.single().references)
        clock.worker(); clock.deliver()
        assertEquals(1, replacement.acquired.single().writes)
        session.disable(); assertEquals(0, replacement.acquired.single().references)
    }
    @Test fun reentrantConfigurationIsRejectedAndDisableRevokesRememberCapability() {
        var attempted = false
        source.onPrepare = { attempted = true; assertFalse(session.configure(settings(), Port())) }
        source.onRemember = { session.disable(); assertFalse(it.active()) }
        assertFalse(session.configure(settings(remember = true), source))
        assertTrue(attempted); assertTrue(clock.workers.isEmpty()); assertEquals(0, source.acquired.single().references)
        assertEquals("AutomaticBackupSession(redacted)", session.toString())
        assertEquals("AutomaticBackupSessionSettings(redacted)", settings().toString())
    }
}
