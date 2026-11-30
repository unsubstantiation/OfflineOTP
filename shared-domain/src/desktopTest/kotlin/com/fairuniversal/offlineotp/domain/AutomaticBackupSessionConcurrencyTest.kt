package com.fairuniversal.offlineotp.domain

import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock
import kotlin.test.*

/** Real thread/lock probes for the common session. Not Apple provider execution evidence. */
class AutomaticBackupSessionConcurrencyTest {
    @Test fun disablingDuringEncryptionOrProviderEntryRetainsGrantUntilWorkerReturnsAndNeverPublishesSuccess() {
        for (providerEntry in listOf(false, true)) {
            val entered = CountDownLatch(1); val proceed = CountDownLatch(1)
            val deliveries = LinkedBlockingQueue<() -> Unit>()
            val ciphertext = AtomicReference<ByteArray>()
            val references = AtomicInteger(1); val closes = AtomicInteger(); val writes = AtomicInteger()
            lateinit var queued: () -> Unit
            val execution = object : AutomaticBackupSessionExecution {
                override fun mutex(): AutomaticBackupMutex = object : AutomaticBackupMutex {
                    private val native = ReentrantLock()
                    override fun lock() = native.lock()
                    override fun unlock() = native.unlock()
                }
                override fun enqueue(action: () -> Unit) { queued = action }
                override fun dispatch(action: () -> Unit) { deliveries.add(action) }
                override fun schedule(delayMillis: Long, action: () -> Unit): AutomaticBackupTimer = error("Revoked work scheduled a timer")
            }
            val directory = object : AutomaticBackupSessionDirectory {
                override fun retainForWorker(): Boolean { references.incrementAndGet(); return true }
                override fun releaseReference() { if (references.decrementAndGet() == 0) closes.incrementAndGet() }
                override fun write(encrypted: ByteArray, admission: BackupWorkAdmission, keep: Int, fileExtension: String): Boolean {
                    assertTrue(providerEntry); assertTrue(admission.active()); entered.countDown()
                    check(proceed.await(5, TimeUnit.SECONDS))
                    if (!admission.active()) return false
                    writes.incrementAndGet(); return true
                }
            }
            val session = AutomaticBackupSession(execution, object : AutomaticBackupExportSealer {
                override fun seal(password: String, document: String): ByteArray {
                    if (!providerEntry) { entered.countDown(); check(proceed.await(5, TimeUnit.SECONDS)) }
                    return byteArrayOf(9, 8).also { ciphertext.set(it) }
                }
            })
            val source = object : AutomaticBackupSessionPort {
                override fun context() = AutomaticBackupSessionContext(7, true)
                override fun prepareDirectory() = directory
                override fun snapshotDocument() = "[]"
                override fun snapshotVault(): ByteArray? = error("Export must not capture full copy")
                override fun remember(settings: AutomaticBackupSessionSettings, admission: BackupWorkAdmission) = error("Not remembering")
                override fun changed() {}
            }
            assertTrue(session.configure(AutomaticBackupSessionSettings("secret", "secret", 15, 3, false, false), source))
            val thread = Thread { queued() }.apply { isDaemon = true; start() }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                session.disable()
                assertFalse(session.enabled); assertFalse(session.busy)
                assertEquals(1, references.get()); assertEquals(0, closes.get())
            } finally { proceed.countDown(); thread.join(5000) }
            assertFalse(thread.isAlive)
            assertEquals(0, references.get()); assertEquals(1, closes.get()); assertEquals(0, writes.get())
            assertTrue(assertNotNull(ciphertext.get()).all { it == 0.toByte() })
            val completion = assertNotNull(deliveries.poll(5, TimeUnit.SECONDS)); completion()
            assertFalse(session.enabled); assertFalse(session.busy); assertFalse(session.failed)
            session.disable(); assertEquals(1, closes.get())
        }
    }
}
