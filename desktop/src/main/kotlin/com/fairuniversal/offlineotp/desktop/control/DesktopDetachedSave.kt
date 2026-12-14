package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import java.util.concurrent.Executor
import javax.crypto.SecretKey

/**
 * UI-thread owner of a detached worker save, wired to the Compose entry transaction. The host
 * MUST serialize all vault writes/rekeys, including across sessions, until the worker finishes.
 * Closing suppresses delivery; it cannot roll back or interrupt a started write. It never
 * updates live entries: the caller owns proposal/admission semantics and adoption.
 */
class DesktopDetachedSave(private val worker: Executor, private val dispatch: (Runnable) -> Unit,
    private val writeGate: DesktopWriteGate = DesktopWriteGate(),
    private val persist: (SecretKey, ArrayList<Entry>) -> Boolean) : AutoCloseable {
    private class OwnedKey(private var bytes: ByteArray?) : SecretKey {
        override fun getAlgorithm() = "AES"
        override fun getFormat() = "RAW"
        @Synchronized override fun getEncoded() = checkNotNull(bytes).clone()
        @Synchronized override fun destroy() { bytes?.fill(0); bytes = null }
        @Synchronized override fun isDestroyed() = bytes == null
    }
    private class Snapshot(val key: OwnedKey, val entries: ArrayList<Entry>) {
        fun destroy() { entries.forEach { it.destroy() }; entries.clear(); key.destroy() }
    }
    /** One save: the shared handoff owns the detached snapshot until the worker takes it. */
    private class Work(snapshot: Snapshot, val lease: com.fairuniversal.offlineotp.domain.WriteLeaseGate.Lease) {
        val handoff = OperationHandoff<Snapshot, Unit>(snapshot, JvmOperationLock(), wipe = { it.destroy() })
        fun take(): Snapshot? {
            // A refused lease keeps the snapshot owned here, so a cancellation must still destroy it.
            if (!lease.start()) return null
            return handoff.take()
        }
        fun cancel() { handoff.cancel(); lease.abandon() }
    }
    private var closed = false
    private var work: Work? = null
    /** Rejected UI delivery deliberately leaves this true: the host must fail closed. */
    val busy: Boolean get() = work != null

    fun submit(state: DesktopVaultState, active: () -> Boolean, completed: (Boolean) -> Unit): Boolean =
        submitCandidate(state, active, {}, completed)

    /** prepare may mutate only owned clones; removed clones must be destroyed by prepare. */
    fun submitCandidate(state: DesktopVaultState, active: () -> Boolean,
                        prepare: (ArrayList<Entry>) -> Unit, completed: (Boolean) -> Unit): Boolean =
        submitPrepared(state, active, completed) {
            val entries = ArrayList<Entry>()
            // Clones are created on the UI thread; live entries never cross into the worker.
            state.entries().forEach { entries.add(it.detachedCopy()) }
            try { prepare(entries) } catch (error: Exception) { entries.forEach { it.destroy() }; throw error }
            entries
        }

    /** Persist an already staged common document. The caller owns proposal/admission semantics;
     * this owner only schedules the leased worker write and result delivery. */
    fun submitDocument(state: DesktopVaultState, document: String, active: () -> Boolean,
                       completed: (Boolean) -> Unit): Boolean =
        submitPrepared(state, active, completed) {
            com.fairuniversal.offlineotp.Database.VaultJson.stringToEntries(document)
        }

    private fun submitPrepared(state: DesktopVaultState, active: () -> Boolean,
                                      completed: (Boolean) -> Unit,
                                      build: () -> ArrayList<Entry>): Boolean {
        fun authorized() = try { active() } catch (_: Exception) { false }
        fun ready() = !closed && work == null && !state.isLocked
        if (!ready() || !authorized() || !ready()) return false
        val lease = writeGate.acquire() ?: return false
        var key: OwnedKey? = null
        val snapshot = try {
            Snapshot((OwnedKey(state.key.encoded ?: error("Unexportable key"))).also { key = it }, build())
        } catch (_: Exception) {
            key?.destroy(); lease.abandon()
            return false
        }
        if (!authorized() || !ready()) { snapshot.destroy(); lease.abandon(); return false }
        val task = Work(snapshot, lease); work = task
        try {
            worker.execute {
                val input = task.take() ?: return@execute
                val saved = try { persist(input.key, input.entries) } catch (_: Exception) { false }
                finally { try { input.destroy() } finally { lease.workerFinished() } }
                try {
                    dispatch(Runnable {
                        if (closed || work !== task) return@Runnable
                        try {
                            val live = authorized()
                            if (closed || work !== task) return@Runnable
                            // Adoption must finish before acknowledgement. A failed callback leaves
                            // authority held until common recovery locks/discards the old session.
                            if (live && !state.isLocked) completed(saved)
                            lease.acknowledged()
                            if (work === task) work = null
                        } catch (_: Exception) {
                            lease.deliveryLost()
                        }
                    })
                } catch (_: Exception) {
                    // No UI state access from worker. A finished but unadopted write requires
                    // session lock/reload before common authority can permit another writer.
                    lease.deliveryLost()
                }
            }
        } catch (_: Exception) {
            task.cancel()
            if (work === task) work = null
            return false
        }
        return true
    }

    override fun close() {
        closed = true
        work?.cancel(); work = null
    }
}
