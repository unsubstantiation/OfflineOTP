package com.fairuniversal.offlineotp.Activities

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import com.fairuniversal.offlineotp.Utilities.Settings
import com.yubico.yubikit.core.YubiKeyDevice
import com.yubico.yubikit.core.application.CommandState
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.HardwareFidoClient
import com.fairuniversal.offlineotp.Utilities.HardwareKeyDiscovery
import com.fairuniversal.offlineotp.Utilities.HardwareOathClient
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockEnvelope
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockStore
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.domain.AccountName
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.ui.AndroidHardwareOathDialogStrings
import com.fairuniversal.offlineotp.ui.host.BusyProgressComposeView
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
import com.fairuniversal.offlineotp.ui.host.HardwareCopyComposeView
import com.fairuniversal.offlineotp.ui.AndroidHardwareCopyStrings
import com.fairuniversal.offlineotp.ui.host.HardwareEnrollmentComposeView
import com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView
import com.fairuniversal.offlineotp.ui.host.HardwareOathDeleteComposeView
import com.fairuniversal.offlineotp.ui.host.HardwareOathRenameComposeView
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction

/** The vault's hardware page, hosted in its own window until the frame takes it. */
class HardwareKeyActivity : BaseActivity() {
    private var controller: HardwarePageController? = null

    override fun requiresVaultSession(): Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = VaultSession.getKey()
        if (key == null) { finish(); return }
        val generation = VaultSession.generation()
        setTitle(R.string.hardware_title)
        // The shared page is this activity's whole content: no stub layout to fill, no container
        // to add it to. It is the same rule the settings, backups and About pages already follow.
        val page = HardwareKeysComposeView(this, ::dispatchHardwarePageAction)
        if (settings?.getBlockAccessibility() == true)
            page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
        setContentView(page)
        val controller = HardwarePageController(this, { settings }, generation)
        controller.attach(page)
        this.controller = controller
        // A shortcut from the vault's tools bar lands on the command it names, through the same
        // dispatch a tap uses — confirmations, guards and PIN handling are unchanged. Read once:
        // a recreated activity must not repeat a command the user did not ask for again.
        if (savedInstanceState == null) {
            getIntent()?.getStringExtra(Constants.EXTRA_HARDWARE_PAGE_ACTION)?.let(controller::openShortcut)
        }
    }

    private fun dispatchHardwarePageAction(key: String, typedPassword: CharArray) {
        controller?.dispatch(key, typedPassword) ?: typedPassword.fill('\u0000')
    }

    override fun onResume() {
        super.onResume()
        controller?.resume()
    }

    override fun onPause() {
        controller?.pause()
        super.onPause()
    }

    override fun onStop() {
        controller?.stop()
        super.onStop()
    }

    override fun onVaultLocked() {
        controller?.locked()
        super.onVaultLocked()
    }

    override fun onDestroy() {
        controller?.close()
        controller = null
        super.onDestroy()
    }
}

/**
 * Everything the hardware page does, with nothing about the screen that shows it.
 *
 * The activity used to own both: the OATH and FIDO readers, the typed PINs and their wipe paths, the
 * four confirmations, the account list with its clock and its revision — and the window all of it
 * appeared in. This is the first half of moving the page inside the vault frame: the same members
 * and the same code, driven by [resume], [pause], [stop], [locked] and [close] instead of by the
 * activity's lifecycle overrides, and rendered into a `HardwareKeysComposeView` the host owns and
 * hands over in [attach].
 *
 * A host supplies the activity (dialogs and strings are the platform's), the settings the page
 * should read and the session generation it was opened for; nothing here decides whether the
 * session is live without asking `VaultSession` the same way the activity did.
 */
class HardwarePageController(
    private val activity: Activity,
    private val settingsProvider: () -> Settings?,
    private val generation: Long
) {
    /** The page the host owns; every publish goes straight into it, with no proxy views. */
    fun attach(page: HardwareKeysComposeView) {
        hardwarePage = page
        discovery = HardwareKeyDiscovery(activity) { sessionReady() }
        publishHardwarePage()
    }

    /** The action a shortcut asked for, dispatched through the same path a tap uses. */
    fun openShortcut(action: String) {
        if (action in SHORTCUT_SUFFIXES) dispatch(action, CharArray(0))
    }

    fun resume() {
        if (::discovery.isInitialized) discovery.resume()
        if (sessionReady()) publishHardwarePage()
    }

    fun pause() {
        if (::discovery.isInitialized) discovery.pause()
    }

    /** No operation continues after the page leaves the screen. */
    fun stop() = clearSensitiveUi()

    fun locked() = clearSensitiveUi()

    fun close() {
        clearSensitiveUi()
        hardwarePage?.close()
        hardwarePage = null
        if (::discovery.isInitialized) discovery.close()
    }

    private var hardwarePage: HardwareKeysComposeView? = null
    private var deviceBusy = false
    private lateinit var discovery: HardwareKeyDiscovery
    private var hardwareStatus = ""
    private val expiredAccounts = mutableSetOf<Int>()
    private val handler = Handler(Looper.getMainLooper())
    private var clock: () -> Long = System::currentTimeMillis
    internal var dialog: ComposeDialogHost? = null
    internal var composeDialog: ComposeDialogHost? = null
    private var composeCleanup: (() -> Unit)? = null
    private var listed: HardwareOathClient.Accounts? = null
    private var listRevision = 0

    private class EnrollmentMaterial(val envelope: ByteArray, val prf: ByteArray) : AutoCloseable {
        override fun close() { prf.fill(0) }
        override fun toString(): String = "EnrollmentMaterial(redacted)"
    }

    /** Project native state directly into common Compose; no hidden Views or proxy clicks. */
    private fun publishHardwarePage() {
        val page = hardwarePage ?: return
        if (!sessionReady()) { page.clear(); return }
        val enabled = !deviceBusy
        val accounts = listed?.items?.flatMapIndexed { index, account ->
            val name = displayName(account.credential.issuer.orEmpty(), account.credential.accountName)
            val code = account.code?.takeIf { index !in expiredAccounts && account.usableAt(clock()) }
            buildList {
                add(PortableToolItem(HardwarePageAction.accountKey(listRevision, index), "$name\n${code ?: activity.getString(R.string.hardware_calculate)}", enabled = enabled))
                add(PortableToolItem(HardwarePageAction.accountKey(listRevision, index, HardwarePageAction.Account.DELETE), activity.getString(R.string.hardware_delete_account, name), enabled = enabled))
                add(PortableToolItem(HardwarePageAction.accountKey(listRevision, index, HardwarePageAction.Account.RENAME), activity.getString(R.string.hardware_rename_account, name), enabled = enabled))
                if (code != null && account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP)
                    add(PortableToolItem(HardwarePageAction.accountKey(listRevision, index, HardwarePageAction.Account.NEXT), activity.getString(R.string.hardware_hotp_next), enabled = enabled))
            }
        }.orEmpty()
        page.render(
            title = activity.getString(R.string.hardware_title), introduction = activity.getString(R.string.hardware_intro),
            passwordLabel = activity.getString(R.string.hardware_oath_password_hint),
            groups = listOf(PortableToolGroup("", listOf(
                PortableToolItem(HardwarePageAction.LIST, activity.getString(R.string.hardware_list), enabled = enabled),
                PortableToolItem(HardwarePageAction.COPY, activity.getString(R.string.hardware_copy), enabled = enabled),
                PortableToolItem(HardwarePageAction.ENROLL, activity.getString(R.string.hardware_enroll), enabled = enabled),
                PortableToolItem(HardwarePageAction.REMOVE, activity.getString(R.string.hardware_remove), enabled = enabled)
            )), PortableToolGroup(activity.getString(R.string.hardware_list), accounts)),
            status = hardwareStatus, busy = deviceBusy)
    }

    /** A tap or a shortcut's dispatch; the host forwards the page's callback here. */
    fun dispatch(key: String, typedPassword: CharArray) {
        try {
            if (!sessionReady() || deviceBusy || composeDialog != null || dialog != null) return
            when (key) {
                HardwarePageAction.LIST -> listAccounts(typedPassword.copyOf())
                HardwarePageAction.COPY -> chooseAccount()
                HardwarePageAction.ENROLL -> confirmEnrollment()
                HardwarePageAction.REMOVE -> confirmRemoval()
                else -> {
                    // The key format and the staleness rule belong to the shared vocabulary; a tap
                    // that cannot be parsed here is one the page did not render.
                    val target = HardwarePageAction.parseAccountKey(key, listRevision) ?: return
                    val index = target.index
                    val accounts = listed ?: return
                    val account = accounts.items.getOrNull(index) ?: return
                    when (target.action) {
                        HardwarePageAction.Account.DELETE -> confirmAccountDeletion(accounts.deviceId, account, listRevision)
                        HardwarePageAction.Account.RENAME -> confirmAccountRename(accounts.deviceId, account, listRevision)
                        HardwarePageAction.Account.NEXT -> if (account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP)
                            confirmHotp(accounts.deviceId, account, listRevision, typedPassword.copyOf())
                        HardwarePageAction.Account.ACCOUNT -> {
                            val code = account.code?.takeIf { index !in expiredAccounts && account.usableAt(clock()) }
                            if (code != null) {
                                Tools.copyToClipboard(activity, code)
                                showHardwareStatus(R.string.toast_copied_to_clipboard)
                            }
                            else if (account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP)
                                confirmHotp(accounts.deviceId, account, listRevision, typedPassword.copyOf())
                            else calculate(accounts.deviceId, account, typedPassword.copyOf())
                        }
                    }
                }
            }
        } finally { typedPassword.fill('\u0000') }
    }

    private fun sessionReady(): Boolean = VaultSession.isCurrent(generation) && VaultSession.getKey() != null

    private fun clearSensitiveUi() {
        hardwarePage?.clear()
        deviceBusy = false
        if (::discovery.isInitialized) discovery.cancel()
        dismissComposeDialog()
        dialog?.dismiss()
        dialog = null
        listed = null
        listRevision++
        expiredAccounts.clear()
        hardwareStatus = ""
        handler.removeCallbacksAndMessages(null)
        hardwarePage?.clear()
    }

    /** A command's PIN buffer and optional detached entry, released together on every path. */
    private class CommandInput(val pin: CharArray?, val entry: Entry?) {
        fun release() { pin?.fill('\u0000'); entry?.destroy() }
        override fun toString(): String = "CommandInput(redacted)"
    }

    /** The operation owns its PIN and optional entry until completion/cancellation. */
    private fun <T> runOperation(protocol: HardwareKeyDiscovery.Protocol, entry: Entry? = null,
                                 explicitPin: CharArray? = null,
                                 work: (YubiKeyDevice, CharArray?, () -> Boolean) -> T,
                                 discard: (T) -> Unit = {}, cancelWork: () -> Unit = {},
                                 interruptedMessage: Int? = null, finished: (T?, Boolean) -> Unit) {
        // The shared handoff owns the release: the worker takes the command's input once, and a
        // device that never reaches the worker has its PIN wiped and its entry destroyed here.
        val input = OperationHandoff<CommandInput, Unit>(CommandInput(explicitPin, entry), JvmOperationLock(),
            wipe = { it.release() })
        if (!sessionReady()) { input.cancel(); return }
        dismissComposeDialog()
        val progress = BusyProgressComposeView(
            activity = activity,
            title = activity.getString(R.string.hardware_title),
            message = activity.getString(R.string.hardware_connect),
            cancelLabel = activity.getString(R.string.button_cancel),
            onCancel = { discovery.cancel() }
        )
        dialog?.dismiss()
        dialog = progress
        progress.setOnDismissListener {
            if (dialog === progress) {
                dialog = null
                discovery.cancel()
                // A canceled hardware command may already have mutated the key.
                if (interruptedMessage != null && sessionReady()) showHardwareStatus(interruptedMessage)
                deviceBusy = false
                if (sessionReady()) publishHardwarePage()
            }
        }
        deviceBusy = true
        publishHardwarePage()
        progress.show()
        discovery.start(protocol, { device, permitted ->
            val taken = input.take()
            if (taken == null) throw IllegalStateException("Canceled")
            try { work(device, taken.pin?.takeIf { it.isNotEmpty() }, permitted) } finally { taken.release() }
        }, discard, { input.cancel() }, cancelWork) { result, success ->
            if (dialog === progress) dialog = null
            progress.dismiss()
            deviceBusy = false
            if (sessionReady()) {
                finished(result, success)
                publishHardwarePage()
            } else if (success && result != null) discard(result)
        }
    }

    private fun listAccounts(pin: CharArray) {
        runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
            work = { device, pin, permitted -> HardwareOathClient.list(device, pin, permitted) }) { result, success ->
            if (!success || result == null) showFailure() else renderAccounts(result)
        }
    }

    private fun renderAccounts(result: HardwareOathClient.Accounts) {
        listed = result
        val revision = ++listRevision
        expiredAccounts.clear()
        handler.removeCallbacksAndMessages(null)
        hardwareStatus = activity.getString(if (result.items.isEmpty()) R.string.hardware_empty else R.string.hardware_title)
        val now = clock()
        result.items.forEachIndexed { index, account ->
            if (account.code != null && account.credential.oathType == com.yubico.yubikit.oath.OathType.TOTP) {
                if (!account.usableAt(now)) expiredAccounts.add(index)
                else {
                    val refresh = object : Runnable {
                        override fun run() {
                            if (revision != listRevision || !sessionReady()) return
                            val current = clock()
                            if (!account.usableAt(current)) {
                                expiredAccounts.add(index); publishHardwarePage()
                            } else handler.postDelayed(this, (account.validUntil - current).coerceIn(1L, 1000L))
                        }
                    }
                    handler.postDelayed(refresh, (account.validUntil - now).coerceIn(1L, 1000L))
                }
            }
        }
        publishHardwarePage()
    }

    private fun confirmAccountRename(deviceId: String, account: HardwareOathClient.Account, revision: Int) {
        if (revision != listRevision || !sessionReady() || deviceBusy) return
        lateinit var view: HardwareOathRenameComposeView
        view = HardwareOathRenameComposeView(activity,
            displayName(account.credential.issuer.orEmpty(), account.credential.accountName),
            onConfirm = { pin, issuer, name ->
                val ownsPrompt = composeDialog === view
                dismissComposeDialog(view)
                if (!ownsPrompt || revision != listRevision || !sessionReady()) pin.fill('\u0000')
                else if (com.fairuniversal.offlineotp.domain.OathRenamePolicy().names(
                        account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP,
                        account.credential.period.toLong(), issuer, name) == null) {
                    pin.fill('\u0000'); showHardwareStatus(R.string.hardware_rename_invalid)
                } else {
                    renderAccounts(HardwareOathClient.Accounts(deviceId, emptyList()))
                    runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
                        work = { device, password, permitted ->
                            HardwareOathClient.renameOnKey(device, password, deviceId, account.credential, issuer, name, true, permitted)
                            true
                        }, interruptedMessage = R.string.hardware_rename_uncertain) { _, success ->
                        showHardwareStatus(if (success) R.string.hardware_rename_done else R.string.hardware_rename_uncertain)
                    }
                }
            }, onDismiss = { dismissComposeDialog(view) },
            strings = AndroidHardwareOathDialogStrings.of(activity))
        showComposeDialog(view)
    }

    private fun confirmAccountDeletion(deviceId: String, account: HardwareOathClient.Account, revision: Int) {
        if (revision != listRevision || !sessionReady() || deviceBusy) return
        lateinit var view: HardwareOathDeleteComposeView
        view = HardwareOathDeleteComposeView(activity,
            displayName(account.credential.issuer.orEmpty(), account.credential.accountName),
            onConfirm = { pin ->
                val ownsPrompt = composeDialog === view
                dismissComposeDialog(view)
                if (!ownsPrompt || revision != listRevision || !sessionReady()) pin.fill('\u0000')
                else {
                    // Retire stale codes/account selection even when completion is uncertain or cancelled.
                    renderAccounts(HardwareOathClient.Accounts(deviceId, emptyList()))
                    runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
                        work = { device, password, permitted ->
                            HardwareOathClient.deleteFromKey(device, password, deviceId, account.credential, true, permitted)
                            true
                        }, interruptedMessage = R.string.hardware_delete_uncertain) { _, success ->
                        showHardwareStatus(if (success) R.string.hardware_delete_done else R.string.hardware_delete_uncertain)
                    }
                }
            }, onDismiss = { dismissComposeDialog(view) },
            strings = AndroidHardwareOathDialogStrings.of(activity))
        showComposeDialog(view)
    }

    private fun confirmHotp(deviceId: String, account: HardwareOathClient.Account, revision: Int, pin: CharArray) {
        if (revision != listRevision || !sessionReady()) { pin.fill('\u0000'); return }
        var owned: CharArray? = pin
        lateinit var view: DeleteConfirmationComposeView
        view = DeleteConfirmationComposeView(
            activity = activity, title = activity.getString(R.string.hardware_title), message = activity.getString(R.string.hardware_calculate_hotp),
            confirmLabel = activity.getString(R.string.button_ok), dismissLabel = activity.getString(R.string.button_cancel),
            onConfirm = {
                val password = owned; owned = null
                dismissComposeDialog(view)
                if (password != null) {
                    if (revision == listRevision && sessionReady()) calculate(deviceId, account, password)
                    else password.fill('\u0000')
                }
            }, onDismiss = { dismissComposeDialog(view) })
        showComposeDialog(view) { owned?.fill('\u0000'); owned = null }
    }

    private fun calculate(deviceId: String, account: HardwareOathClient.Account, pin: CharArray) {
        val hotp = account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP
        if (hotp) {
            // Once the command might be sent, an older displayed HOTP is no longer reliable.
            val prior = listed
            if (prior != null && prior.deviceId == deviceId) {
                renderAccounts(HardwareOathClient.Accounts(deviceId, prior.items.map {
                    if (it.credential == account.credential) HardwareOathClient.Account(it.credential, null, 0) else it
                }))
            }
        }
        runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
            // A counter-based code is only calculated after the consent prompt above.
            work = { device, pin, permitted ->
                HardwareOathClient.calculate(device, pin, deviceId, account.credential, hotp, permitted)
            },
            interruptedMessage = if (hotp) R.string.hardware_hotp_uncertain else null) { result, success ->
            if (!success || result == null) {
                if (hotp) showUncertain(R.string.hardware_hotp_uncertain) else showFailure()
            } else {
                val prior = listed
                if (prior != null && prior.deviceId == deviceId) {
                    renderAccounts(HardwareOathClient.Accounts(deviceId,
                        prior.items.map { if (it.credential == result.credential) result else it }))
                }
            }
        }
    }

    private fun chooseAccount() {
        val key = VaultSession.getKey() ?: return
        val loaded = synchronized(VaultSession.MutationLock) {
            if (!sessionReady() || VaultSession.getKey() !== key) return
            DatabaseHelper.readVault(activity, key)
        }
        if (loaded !is VaultReadResult.Loaded) { showFailure(); return }
        openCopyChooser(loaded.takeEntries())
    }

    internal fun openCopyChooser(all: List<Entry>) {
        val candidates = all.filter { HardwareOathClient.canCopy(it) }.toMutableList()
        all.filter { !candidates.contains(it) }.forEach { it.destroy() }
        if (candidates.isEmpty()) {
            showHardwareStatus(R.string.hardware_no_candidates)
            return
        }
        val names = candidates.map {
            AccountName.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(),
                activity.getString(R.string.hardware_unnamed))
        }
        lateinit var copyView: HardwareCopyComposeView
        copyView = HardwareCopyComposeView(
            activity = activity,
            labels = names,
            transportNotice = activity.getString(R.string.hardware_copy_warning),
            requireTouchLabel = activity.getString(R.string.hardware_require_touch),
            confirmLabel = activity.getString(R.string.button_ok),
            dismissLabel = activity.getString(R.string.button_cancel),
            strings = AndroidHardwareCopyStrings.of(activity),
            onConfirm = { index, typedPin, requireTouch ->
                val selected = candidates.getOrNull(index)
                if (selected != null) candidates.removeAt(index)
                candidates.forEach { it.destroy() }
                candidates.clear()
                dismissComposeDialog(copyView)
                if (selected != null) {
                    confirmCopy(selected, typedPin, requireTouch)
                } else {
                    typedPin.fill('\u0000')
                }
            },
            onDismiss = { dismissComposeDialog(copyView) }
        )
        showComposeDialog(copyView) {
            candidates.forEach { it.destroy() }
            candidates.clear()
        }
    }

    private fun confirmCopy(entry: Entry, typedPin: CharArray? = null, requireTouch: Boolean = false) {
        runOperation(HardwareKeyDiscovery.Protocol.OATH, entry, explicitPin = typedPin,
            work = { device, pin, permitted -> HardwareOathClient.copyToKey(device, pin, entry, requireTouch, permitted); true },
            interruptedMessage = R.string.hardware_copy_uncertain) { _, success ->
            if (success) showHardwareStatus(R.string.hardware_copy_done)
            else showUncertain(R.string.hardware_copy_uncertain)
        }
    }

    private fun confirmEnrollment() {
        if (settingsProvider()?.getAuthMethod() != Constants.AuthMethod.PASSWORD ||
            settingsProvider()?.getEncryption() != Constants.EncryptionType.PASSWORD) {
            showHardwareStatus(R.string.hardware_enroll_password_only)
            return
        }
        lateinit var view: HardwareEnrollmentComposeView
        view = HardwareEnrollmentComposeView(
            activity = activity,
            title = activity.getString(R.string.hardware_enroll),
            warningMessage = activity.getString(R.string.hardware_enroll_warning),
            pinLabel = activity.getString(R.string.hardware_password_hint),
            confirmLabel = activity.getString(R.string.button_ok),
            dismissLabel = activity.getString(R.string.button_cancel),
            onConfirm = { typedPin ->
                dismissComposeDialog(view)
                enroll(typedPin)
            },
            onDismiss = { dismissComposeDialog(view) }
        )
        showComposeDialog(view)
    }

    private fun enroll(typedPin: CharArray? = null) {
        val key = VaultSession.getKey() ?: run { typedPin?.fill('\u0000'); return }
        val state = CommandState()
        runOperation(HardwareKeyDiscovery.Protocol.FIDO, explicitPin = typedPin,
            work = { device, pin, permitted ->
                HardwareFidoClient.enroll(device, pin, state, permitted).use { enrollment ->
                    if (!permitted()) throw IllegalStateException("Canceled")
                    val encoded = key.encoded ?: throw IllegalStateException("Vault key is not exportable")
                    val raw = encoded.clone()
                    try {
                        val envelope = HardwareUnlockEnvelope.seal(enrollment.credentialId, enrollment.salt, enrollment.prf, raw)
                        EnrollmentMaterial(envelope, enrollment.prf.clone())
                    } finally { raw.fill(0) }
                }
            }, discard = { it.close() }, cancelWork = { state.cancel() }) { result, success ->
            // Completion and cancellation are serialized on the main thread. Never persist a
            // worker result after its prompt was canceled; the store rechecks the live vault.
            val saved = result?.use {
                success && HardwareUnlockStore.save(activity, generation, key, it.envelope, it.prf) { sessionReady() }
            } == true
            if (!saved) showFailure()
            else showHardwareStatus(R.string.hardware_enroll_done)
        }
    }

    private fun confirmRemoval() {
        lateinit var view: DeleteConfirmationComposeView
        view = DeleteConfirmationComposeView(
            activity = activity,
            title = activity.getString(R.string.hardware_remove),
            message = activity.getString(R.string.hardware_remove_confirm),
            confirmLabel = activity.getString(R.string.button_ok),
            dismissLabel = activity.getString(R.string.button_cancel),
            onConfirm = {
                dismissComposeDialog(view)
                val key = VaultSession.getKey()
                val removed = key != null && HardwareUnlockStore.remove(activity, generation, key)
                showHardwareStatus(if (removed) R.string.hardware_remove_done else R.string.hardware_failed)
            },
            onDismiss = { dismissComposeDialog(view) }
        )
        showComposeDialog(view)
    }

    /** Account labels may come from a key or QR; controls must not reorder or spoof the picker. */
    private fun displayName(issuer: String, account: String): String =
        AccountName.of(issuer, account, activity.getString(R.string.hardware_unnamed))

    private fun showFailure() = showHardwareStatus(R.string.hardware_failed)

    private fun showUncertain(message: Int) = showHardwareStatus(message)

    private fun showHardwareStatus(message: Int) {
        if (!sessionReady()) return
        hardwareStatus = activity.getString(message)
        publishHardwarePage()
    }

    private fun showComposeDialog(value: ComposeDialogHost, cleanup: () -> Unit = {}) {
        dismissComposeDialog()
        dialog?.dismiss()
        dialog = null
        composeDialog = value
        composeCleanup = cleanup
        value.show()
    }

    private fun dismissComposeDialog(target: ComposeDialogHost? = composeDialog) {
        val current = target ?: return
        if (composeDialog === current) {
            composeDialog = null
            val cleanup = composeCleanup
            composeCleanup = null
            cleanup?.invoke()
        }
        current.dismiss()
    }

    private companion object {
        /** The page commands a shortcut may open; everything else starts on the page itself. */
        val SHORTCUT_SUFFIXES = setOf(
            HardwarePageAction.ENROLL, HardwarePageAction.REMOVE, HardwarePageAction.COPY
        )
    }
}
