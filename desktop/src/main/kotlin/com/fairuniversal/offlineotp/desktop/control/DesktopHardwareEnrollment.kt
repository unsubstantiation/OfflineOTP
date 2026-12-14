package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.portable.HardwareEnrollmentFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareEnrollmentStage
import com.fairuniversal.offlineotp.ui.portable.HardwareCommandAuthority
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import java.util.concurrent.Executor
import javax.crypto.SecretKey

/** Window-level, lock-first enrollment. Host blocks unlock/rekey until delivered completion. */
class DesktopHardwareEnrollment(private val state: DesktopVaultState, private val worker: Executor,
    private val dispatch: (Runnable) -> Unit, private val lockSession: () -> Unit,
    private val enroll: (CharArray?, SecretKey, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<Unit>,
    private val changed: () -> Unit) : AutoCloseable {
    private class OwnedKey(private var bytes: ByteArray?) : SecretKey {
        override fun getAlgorithm() = "AES"
        override fun getFormat() = "RAW"
        @Synchronized override fun getEncoded(): ByteArray = checkNotNull(bytes).clone()
        @Synchronized override fun destroy() { bytes?.fill(0); bytes = null }
        @Synchronized override fun isDestroyed() = bytes == null
    }
    /** One enrollment: the native cancel token plus the shared one-shot key/PIN handoff. */
    private class Work(pin: CharArray, key: OwnedKey) {
        val token = HardwareKeyManager.CancelToken()
        val handoff = OperationHandoff<Pair<OwnedKey, CharArray>, HardwareKeyManager.Result<Unit>>(
            key to pin, JvmOperationLock(),
            wipe = { (owned, password) -> owned.destroy(); password.fill(' ') })
        fun cancel() { token.cancel(); handoff.cancel() }
    }
    private val flow = HardwareEnrollmentFlow(state.generation)
    val status: HardwareEnrollmentStage get() = flow.phase
    private var work: Work? = null
    private var closed = false
    val busy get() = flow.busy
    fun submit(pin: CharArray, active: () -> Boolean): Boolean {
        val authority = object : HardwareCommandAuthority {
            override fun generation() = state.generation
            override fun authorized() = !closed && !state.isLocked && active() && !closed && !state.isLocked
        }
        val ticket = flow.reserve(authority, pin.size)
        if (ticket == 0L) { pin.fill(' '); return false }
        val key = try { OwnedKey(state.key.encoded ?: error("Unexportable key")) } catch (_: Exception) {
            pin.fill(' '); flow.fail(ticket); changed(); return false
        }
        val task = Work(pin, key); work = task
        try { lockSession() } catch (_: Exception) {
            task.cancel(); work = null; if (!closed) { flow.fail(ticket); changed() }; return false
        }
        if (!flow.start(ticket, state.generation, !closed && state.isLocked)) {
            task.cancel(); work = null; if (!closed) { flow.fail(ticket); changed() }; return false
        }
        val workerGeneration = state.generation
        changed()
        try {
            worker.execute {
                val input = task.handoff.take() ?: return@execute
                val result = try {
                    if (task.token.isCanceled() || !state.isLocked || state.generation != workerGeneration) HardwareKeyManager.Result.Canceled
                    else enroll(input.second.takeIf { it.isNotEmpty() }, input.first, task.token)
                } catch (_: Exception) { HardwareKeyManager.Result.Failed }
                finally { input.first.destroy(); input.second.fill(' ') }
                try { dispatch(Runnable {
                    if (!closed && work === task) {
                        val completionAuthority = object : HardwareCommandAuthority {
                            override fun generation() = state.generation
                            override fun authorized() = !closed && state.isLocked && work === task
                        }
                        if (flow.beginCompletion(ticket, completionAuthority)) {
                            flow.complete(ticket, completionAuthority, result is HardwareKeyManager.Result.Ok)
                            work = null
                            if (!closed) changed()
                        } else if (!closed) {
                            work = null
                            changed()
                        }
                    }
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel(); work = null; if (!closed) { flow.fail(ticket); changed() }
        }
        return true
    }
    override fun close() { closed = true; flow.close(); work?.cancel(); work = null }
}
