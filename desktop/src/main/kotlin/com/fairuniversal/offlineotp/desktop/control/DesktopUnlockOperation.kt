package com.fairuniversal.offlineotp.desktop.control

import java.util.concurrent.Executor
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.domain.UnlockAttemptPolicy

/** UI-thread owner of one asynchronous unlock/create attempt. Worker results transfer ownership once. */
class DesktopUnlockOperation(
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val unlock: (String) -> VaultController.Session,
    private val onBusy: (Boolean) -> Unit,
    private val onResult: (VaultController.Session) -> Unit
) : AutoCloseable {
    /** One attempt: its authority ticket plus the shared one-shot input/result handoff. */
    private class Attempt(val ticket: Long, val handoff: OperationHandoff<String, VaultController.Session>)
    private val authority = UnlockAttemptPolicy()
    private var active: Attempt? = null
    private var closed = false

    fun submit(password: String): Boolean {
        if (closed || active != null || password.isEmpty()) return false
        val ticket = authority.start(0, !closed)
        if (ticket == 0L) return false
        val attempt = Attempt(ticket, OperationHandoff(password, JvmOperationLock(), wipe = {}, discard = ::discard))
        active = attempt
        onBusy(true)
        try {
            worker.execute {
                val text = attempt.handoff.take() ?: return@execute
                val result = try { unlock(text) } catch (_: Exception) {
                    VaultController.Session.Error(VaultController.Failure.IO_FAILURE)
                }
                if (attempt.handoff.offer(result)) {
                    // The queued callback owns only the task, not the decrypted result. Closing
                    // can therefore wipe a loaded vault even if this callback is never delivered.
                    try { dispatch(Runnable { complete(attempt) }) }
                    catch (_: Exception) { attempt.handoff.cancel() }
                }
            }
        } catch (_: Exception) {
            attempt.handoff.take()
            if (active === attempt && attempt.handoff.offer(VaultController.Session.Error(VaultController.Failure.IO_FAILURE))) {
                complete(attempt)
            }
        }
        return true
    }

    private fun complete(attempt: Attempt) {
        if (closed || active !== attempt || !authority.current(attempt.ticket, 0, !closed)) { attempt.handoff.cancel(); return }
        val result = attempt.handoff.takeResult() ?: return
        active = null
        try {
            onBusy(false)
            // Hosts may synchronously close during a busy-state update.
            if (!authority.complete(attempt.ticket, 0, !closed, result is VaultController.Session.Loaded)) {
                // Error results still reach the current UI once, but can never install a key.
                if (!closed && result !is VaultController.Session.Loaded) onResult(result) else discard(result)
            } else onResult(result)
        } catch (error: Exception) { discard(result); throw error }
    }

    /** Does not interrupt an in-flight atomic vault write; only invalidates result adoption. */
    override fun close() {
        if (closed) return
        closed = true
        authority.close()
        active?.handoff?.cancel()
        active = null
        onBusy(false)
    }

    companion object {
        /** Release keys and entries from an unlock whose screen/session no longer exists. */
        fun discard(result: VaultController.Session) {
            if (result is VaultController.Session.Loaded) {
                result.entries.forEach { it.destroy() }
                result.entries.clear()
                runCatching { result.key.destroy() }
            }
        }
    }
}
