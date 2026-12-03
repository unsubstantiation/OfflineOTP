package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.HardwareOathClient
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.yubico.yubikit.oath.OathType
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.ui.vault.HardwareAccountLabel
import java.util.concurrent.Executor

/** UI-thread OATH browser. No seed import, key enrollment or vault mutation. */
class DesktopHardwareOath(private val state: DesktopVaultState, private val worker: Executor,
    private val dispatch: (Runnable) -> Unit, private val changed: () -> Unit,
    private val list: (CharArray?, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<HardwareOathClient.Accounts>,
    private val calculate: (CharArray?, String, HardwareOathClient.Account, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<HardwareOathClient.Account>,
    private val delete: ((CharArray?, String, HardwareOathClient.Account, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<Unit>)? = null,
    private val rename: ((CharArray?, String, HardwareOathClient.Account, String, String, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<Unit>)? = null) {
    val canRename: Boolean get() = rename != null
    val canDelete: Boolean get() = delete != null
    private companion object {
        /** Host copy for a key that lists neither an issuer nor a usable account name. */
        const val UNNAMED = "Unnamed account"
    }
    class Request internal constructor() {
        var busy = false
            internal set
        var message: String? = null
            internal set
        internal var accounts: HardwareOathClient.Accounts? = null
    }
    data class Row(val label: String, val counter: Boolean, val code: String?) {
        override fun toString() = "HardwareOathRow(redacted)"
    }
    /** One OATH command: the native cancel token plus the shared one-shot PIN/result handoff. */
    private class Work(pin: CharArray, val interruptedMessage: String?) {
        val token = HardwareKeyManager.CancelToken()
        val handoff = OperationHandoff<CharArray, HardwareKeyManager.Result<*>>(
            pin, JvmOperationLock(), wipe = { it.fill(' ') })
        fun cancel() { token.cancel(); handoff.cancel() }
    }
    var pending: Request? = null
        private set
    private var work: Work? = null
    private var closed = false
    private fun current(request: Request) = !closed && !state.isLocked && pending === request
    fun open() { if (!closed && !state.isLocked && pending == null) { pending = Request(); changed() } }
    /**
     * Every listed account shows its code for exactly as long as the key says that code is usable.
     * The list command has already made the key calculate them (`HardwareOathClient.list`), and the
     * phone has always displayed them; this form used to hide all but the row it had just
     * recalculated, which cost a second PIN entry to see a code the device had already returned and
     * labelled a live code "Hidden or expired". No host state decides this: [now] versus
     * [HardwareOathClient.Account.usableAt] does, so an expired code disappears on the next frame.
     * A HOTP account keeps a null code until the user accepts the counter advance, because listing
     * it does not advance anything.
     */
    fun rows(request: Request, now: Long): List<Row> = if (!current(request)) emptyList() else
        request.accounts?.items?.map { account ->
            Row(HardwareAccountLabel.of(account.credential.issuer, account.credential.accountName, UNNAMED),
                account.credential.oathType == OathType.HOTP,
                account.code.takeIf { account.usableAt(now) })
        }.orEmpty()
    /**
     * Cancels the pending command and closes the form. Returns the warning the host must show when a
     * command was already in flight: canceling cannot undo a command the key may have received, and
     * the Android busy dialog has always reported that (`interruptedMessage`), while this form used
     * to close silently and drop the late result. Null when nothing was in flight.
     */
    fun dismiss(request: Request): String? {
        if (pending !== request) return null
        val inFlight = work
        work?.cancel(); work = null; request.accounts = null; pending = null; changed()
        return inFlight?.interruptedMessage
    }
    fun close() { closed = true; pending?.let(::dismiss) }
    /** Null index lists accounts; nonnull calculates only after explicit device-counter consent. */
    fun submit(request: Request, pin: CharArray, index: Int?, active: () -> Boolean): Boolean =
        submit(request, pin, index, false, active)

    fun submit(request: Request, pin: CharArray, index: Int?, deleteConfirmed: Boolean, active: () -> Boolean): Boolean =
        execute(request, pin, index, deleteConfirmed, null, active)

    /** The common form requires explicit confirmation and fresh password entry. */
    fun rename(request: Request, pin: CharArray, index: Int, issuer: String, name: String, active: () -> Boolean): Boolean {
        val account = request.accounts?.items?.getOrNull(index)
        if (rename == null || account == null || com.fairuniversal.offlineotp.domain.OathRenamePolicy().names(
                account.credential.oathType == OathType.HOTP, account.credential.period.toLong(),
                issuer, name) == null) {
            pin.fill(' ')
            if (current(request) && !request.busy) { request.message = "Cannot rename: read the key again and use an unambiguous account/issuer fitting the 64-byte hardware ID limit, including its period prefix."; changed() }
            return false
        }
        return execute(request, pin, index, false, issuer to name, active)
    }

    private fun execute(request: Request, pin: CharArray, index: Int?, deleteConfirmed: Boolean,
                        renameTo: Pair<String, String>?, active: () -> Boolean): Boolean {
        val mutation = deleteConfirmed || renameTo != null
        if (!current(request) || request.busy || pin.size > InputPolicy.MAX_TEXT_CHARS || !active() || !current(request)) {
            pin.fill(' '); return false
        }
        if (deleteConfirmed && (index == null || delete == null)) { pin.fill(' '); return false }
        val prior = request.accounts
        val account = index?.let { prior?.items?.getOrNull(it) }
        if (index != null && account == null) { pin.fill(' '); return false }
        // A canceled command may already have reached the key; the wording says so rather than
        // letting the form close without a trace.
        val interrupted = when {
            renameTo != null -> "Rename canceled. It may already have completed; read the key before retrying. No automatic retry was made. Vault unchanged."
            deleteConfirmed -> "Deletion canceled. It may already have completed; read the key before retrying. No automatic retry was made. Vault unchanged."
            account != null && account.credential.oathType == OathType.HOTP ->
                "Counter code canceled. The counter on the key may already have advanced; read the key before relying on it. Vault unchanged."
            else -> null
        }
        val task = Work(pin, interrupted); work = task; request.busy = true; request.message = null; changed()
        try {
            worker.execute {
                val password = task.handoff.take()
                if (task.token.isCanceled() || state.isLocked) { password?.fill(' '); return@execute }
                val result = try {
                    if (account == null) list(password, task.token)
                    else if (renameTo != null) when (val renamed = rename!!.invoke(password, prior!!.deviceId, account,
                        renameTo.first, renameTo.second, task.token)) {
                        is HardwareKeyManager.Result.Ok -> HardwareKeyManager.Result.Ok(HardwareOathClient.Accounts(prior.deviceId, emptyList()))
                        else -> renamed
                    }
                    else if (deleteConfirmed) when (val removed = delete!!.invoke(password, prior!!.deviceId, account, task.token)) {
                        is HardwareKeyManager.Result.Ok -> HardwareKeyManager.Result.Ok(HardwareOathClient.Accounts(prior.deviceId, emptyList()))
                        else -> removed
                    }
                    else when (val calculated = calculate(password, prior!!.deviceId, account, task.token)) {
                        is HardwareKeyManager.Result.Ok -> HardwareKeyManager.Result.Ok(HardwareOathClient.Accounts(prior.deviceId,
                            prior.items.mapIndexed { i, old -> if (i == index) calculated.value else old }))
                        else -> calculated
                    }
                } catch (_: Exception) { HardwareKeyManager.Result.Failed }
                finally { password?.fill(' ') }
                if (!task.handoff.offer(result)) return@execute
                try { dispatch(Runnable {
                    if (current(request) && work === task && active() && current(request)) {
                        val delivered = task.handoff.takeResult() ?: return@Runnable
                        work = null; request.busy = false
                        when (delivered) {
                            is HardwareKeyManager.Result.Ok<*> -> {
                                request.accounts = delivered.value as HardwareOathClient.Accounts
                                request.message = if (renameTo != null) "Account renamed on the key. Vault unchanged. Read accounts again before another operation." else if (deleteConfirmed) "Account deleted from the key. Vault unchanged. Read accounts again before another operation." else if (request.accounts!!.items.isEmpty()) "No OATH accounts found." else null
                            }
                            else -> {
                                request.accounts = null
                                request.message = when (delivered) {
                                    HardwareKeyManager.Result.NoKey -> "No PC/SC security key found."
                                    HardwareKeyManager.Result.Canceled -> if (mutation) "Hardware operation canceled. The key may already have changed; read it before retrying. No automatic retry was made. Vault unchanged." else "Hardware operation canceled."
                                    else -> if (renameTo != null) "Rename did not report success. It may already have completed or the key may not support renaming. Read the key before retrying; no automatic retry was made. Vault unchanged." else if (deleteConfirmed) "Deletion did not report success. It may already have completed; read the key before retrying. No automatic retry was made. Vault unchanged."
                                        else "Could not access the key. Check its OATH password, connection and touch requirement."
                                }
                            }
                        }
                        changed()
                    } else {
                        task.cancel()
                        if (work === task) {
                            work = null; request.busy = false; request.accounts = null
                            if (current(request)) { request.message = "Hardware result discarded because the session is inactive. Read the key again before another operation."; changed() }
                        }
                    }
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) { task.cancel(); work = null; request.busy = false; request.message = "Could not start hardware operation."; changed() }
        return true
    }
}
