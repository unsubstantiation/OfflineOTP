package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import java.util.concurrent.Executor
import javax.crypto.SecretKey

/** Reuses the ordinary unlock result owner; only the hardware PIN/token handoff differs. */
class DesktopHardwareUnlock(worker: Executor, dispatch: (Runnable) -> Unit,
    private val recover: (CharArray?, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<SecretKey>,
    private val open: (SecretKey) -> VaultController.Session,
    onBusy: (Boolean) -> Unit, onResult: (VaultController.Session) -> Unit) : AutoCloseable {
    /** One hardware unlock: the native cancel token plus the shared one-shot PIN handoff. */
    private class Input(pin: CharArray) {
        val token = HardwareKeyManager.CancelToken()
        // The PIN is the only stored value; the vault key it recovers is delivered by the ordinary
        // unlock owner below, so this handoff has no result of its own.
        val handoff = OperationHandoff<CharArray, Unit>(pin, JvmOperationLock(), wipe = { it.fill(' ') })
        fun take() = handoff.take()
        fun close() { token.cancel(); handoff.cancel() }
    }
    @Volatile private var input: Input? = null
    /** The attempt a host abandoned; its result is discarded instead of adopted or reported. */
    private var abandoned: Input? = null
    private var closed = false
    private val operation = DesktopUnlockOperation(worker, dispatch, {
        val task = input
        val pin = task?.take()
        if (task == null || pin == null) failure()
        else try {
            if (task.token.isCanceled()) failure()
            else when (val recovered = recover(pin.takeIf { it.isNotEmpty() }, task.token)) {
                is HardwareKeyManager.Result.Ok -> {
                    val key = recovered.value
                    var transferred = false
                    try {
                        if (task.token.isCanceled()) failure()
                        else open(key).also { transferred = it is VaultController.Session.Loaded && it.key === key }
                    } finally { if (!transferred) runCatching { key.destroy() } }
                }
                else -> failure()
            }
        } finally { pin.fill(' ') }
    }, { busy ->
        if (!busy) { input?.close(); input = null }
        onBusy(busy)
    }, { result ->
        // A canceled attempt delivers nothing: a key it still recovers is released here rather than
        // opened or reported, which is what the phone's busy dialog and the iOS transport dialog do.
        val dropped = abandoned
        abandoned = null
        if (dropped != null) DesktopUnlockOperation.discard(result) else onResult(result)
    })

    fun submit(pin: CharArray): Boolean {
        if (closed || input != null || pin.size > InputPolicy.MAX_TEXT_CHARS) { pin.fill(' '); return false }
        val task = Input(pin); input = task
        if (!operation.submit("hardware-unlock")) { task.close(); input = null; return false }
        return true
    }

    /**
     * Abandons the attempt in flight, as the phone's busy dialog and the iOS transport dialog both
     * allow: the token stops the protocol (so a waiting touch prompt is withdrawn), an untaken PIN is
     * wiped by the shared handoff, and whatever the worker still produces is discarded. Returns false
     * when no attempt is running, so a stale cancel cannot abandon a later one.
     */
    fun cancel(): Boolean {
        if (closed) return false
        val task = input ?: return false
        input = null
        abandoned = task
        task.close()
        return true
    }

    override fun close() {
        closed = true; input?.close(); input = null; abandoned = null; operation.close()
    }
    private fun failure() = VaultController.Session.Error(VaultController.Failure.IO_FAILURE)
}
