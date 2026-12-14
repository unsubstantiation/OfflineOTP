package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.InterchangeWorkflow
import com.fairuniversal.offlineotp.domain.OperationHandoff
import java.io.File
import java.nio.file.FileAlreadyExistsException
import java.util.concurrent.Executor

/** Native alias of the common terminal write outcome; filesystem exception conversion stays here. */
internal typealias ExportWriteOutcome = com.fairuniversal.offlineotp.ui.portable.PlaintextExportOutcome

/**
 * One authorized plaintext export write, shared by the archive, password, email, Thunderbird and
 * preferences exporters. Owns the worker handoff end to end: the worker takes the payload exactly
 * once, the UI-thread owner can still abandon it until the worker takes it, and the terminal
 * outcome reaches the UI thread only while the request that authorized the write is still current.
 *
 * The write itself cannot be cancelled once it starts: abandoning the write mid-flight could leave
 * a truncated export behind, so cancellation only drops payloads the worker has not taken yet.
 * [wipe] runs exactly once per payload, either when the handoff is cancelled or after [perform].
 */
internal class ExportWriteSession<I : Any>(
    private val state: DesktopVaultState,
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val wipe: (I) -> Unit,
    private val perform: (I, File) -> Unit
) {
    /** One write: the workflow decides whether this session may still write; the handoff owns the payload. */
    private class Work<I : Any>(input: I, generation: Long, wipe: (I) -> Unit) {
        val delivery = InterchangeWorkflow(generation).also { check(it.preview(0)) }
        val handoff = OperationHandoff<I, Unit>(input, JvmOperationLock(), wipe)
        fun take(generation: Long, ready: Boolean): I? {
            if (!delivery.consume(generation, ready)) { cancel(); return null }
            return handoff.take()
        }
        fun cancel() { delivery.cancel(); handoff.cancel() }
    }

    private var work: Work<I>? = null

    /** True while a write this session started has not reached its terminal dispatch yet. */
    val busy: Boolean get() = work != null

    /** Drops the payload the worker has not taken yet; a running write is left to finish. */
    fun cancel() { work?.cancel(); work = null }

    /**
     * Hands [input] to the worker. [finish] runs on the UI thread through [dispatch], only while
     * [current] still holds and this session's write is the one that started it — a newer request
     * never inherits an older write's outcome. If the worker refuses the task at all, [finish]
     * receives [ExportWriteOutcome.FAILED] under the same guard.
     */
    fun start(input: I, target: File, current: () -> Boolean, finish: (ExportWriteOutcome) -> Unit) {
        val task = Work(input, state.generation, wipe)
        work = task
        try {
            worker.execute {
                if (state.isLocked) { task.cancel(); return@execute }
                val payload = task.take(state.generation, !state.isLocked) ?: return@execute
                // Cancellation cannot interrupt a write already authorized and started.
                val outcome = try { perform(payload, target); ExportWriteOutcome.SAVED }
                    catch (_: FileAlreadyExistsException) { ExportWriteOutcome.EXISTS }
                    catch (_: Exception) { ExportWriteOutcome.FAILED }
                    finally { wipe(payload) }
                try { dispatch(Runnable {
                    if (current() && work === task) { work = null; finish(outcome) }
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (current() && work === task) { work = null; finish(ExportWriteOutcome.FAILED) }
        }
    }
}
