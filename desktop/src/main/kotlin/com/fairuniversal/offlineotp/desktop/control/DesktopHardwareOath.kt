package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.HardwareOathClient
import com.yubico.yubikit.oath.OathType
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.domain.AccountName
import com.fairuniversal.offlineotp.ui.portable.HardwareOathOperationPolicy
import com.fairuniversal.offlineotp.ui.portable.HardwareOathCommandFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareCommandAuthority
import com.fairuniversal.offlineotp.ui.portable.HardwareOperationOutcome
import com.fairuniversal.offlineotp.ui.portable.VaultSentences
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
    class Request internal constructor(internal val generation: Long) {
        internal val flow = HardwareOathCommandFlow(generation)
        val busy: Boolean get() = flow.busy
        val message: String? get() = flow.message
        internal var accounts: HardwareOathClient.Accounts? = null
    }
    data class Row(val label: String, val counter: Boolean, val code: String?) {
        override fun toString() = "HardwareOathRow(redacted)"
    }
    /** One OATH command: the native cancel token plus the shared one-shot PIN/result handoff. */
    private class Work(pin: CharArray) {
        val token = HardwareKeyManager.CancelToken()
        val handoff = OperationHandoff<CharArray, HardwareKeyManager.Result<*>>(
            pin, JvmOperationLock(), wipe = { it.fill(' ') })
        fun cancel() { token.cancel(); handoff.cancel() }
    }
    var pending: Request? = null
        private set
    private var work: Work? = null
    private var closed = false
    private fun current(request: Request) = !closed && !state.isLocked && pending === request && state.generation == request.generation
    fun open() { if (!closed && !state.isLocked && pending == null) { pending = Request(state.generation); changed() } }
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
            Row(AccountName.of(account.credential.issuer, account.credential.accountName, UNNAMED),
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
        work?.cancel(); work = null; request.accounts = null; pending = null; changed()
        val interruption = request.flow.close(VaultSentences.hardware)
        return interruption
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
            if (current(request) && request.flow.refuse(VaultSentences.hardware.renameRefused)) changed()
            return false
        }
        return execute(request, pin, index, false, issuer to name, active)
    }

    private fun execute(request: Request, pin: CharArray, index: Int?, deleteConfirmed: Boolean,
                        renameTo: Pair<String, String>?, active: () -> Boolean): Boolean {
        val operation = HardwareOathOperationPolicy.operation(renameTo != null, deleteConfirmed)
        if (!current(request) || request.busy) {
            pin.fill(' '); return false
        }
        if (deleteConfirmed && (index == null || delete == null)) { pin.fill(' '); return false }
        val prior = request.accounts
        val account = index?.let { prior?.items?.getOrNull(it) }
        if (index != null && account == null) { pin.fill(' '); return false }
        val authority = object : HardwareCommandAuthority {
            override fun generation() = state.generation
            override fun authorized() = current(request) && active() && current(request)
        }
        val ticket = request.flow.begin(authority, operation,
            account?.credential?.oathType == OathType.HOTP, index != null, pin.size)
        if (ticket == 0L) { pin.fill(' '); return false }
        if (request.flow.retireAccounts) request.accounts = null
        val task = Work(pin); work = task; changed()
        try {
            worker.execute {
                val password = task.handoff.take()
                if (task.token.isCanceled() || state.isLocked || state.generation != request.generation) { password?.fill(' '); return@execute }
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
                    if (!current(request) || work !== task) { task.cancel(); return@Runnable }
                    val delivered = task.handoff.takeResult() ?: return@Runnable
                    work = null
                    val outcome = when (delivered) {
                        is HardwareKeyManager.Result.Ok<*> -> HardwareOperationOutcome.SUCCESS
                        HardwareKeyManager.Result.NoKey -> HardwareOperationOutcome.NO_KEY
                        HardwareKeyManager.Result.Canceled -> HardwareOperationOutcome.CANCELED
                        else -> HardwareOperationOutcome.FAILED
                    }
                    val accounts = (delivered as? HardwareKeyManager.Result.Ok<*>)?.value as? HardwareOathClient.Accounts
                    val completion = request.flow.complete(ticket, authority, outcome,
                        accounts?.items?.isEmpty() == true, null, VaultSentences.hardware)
                    request.accounts = if (completion.accepted && !completion.clearAccounts) accounts else null
                    if (current(request)) changed()

                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (work === task) {
                work = null
                request.flow.complete(ticket, authority, HardwareOperationOutcome.START_FAILED, true, null, VaultSentences.hardware)
                if (current(request)) changed()
            }
        }
        return true
    }
}
