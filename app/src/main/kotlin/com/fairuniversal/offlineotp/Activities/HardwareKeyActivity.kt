package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.portable.HardwareAccountMutationFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareAccountMutationPort
import com.fairuniversal.offlineotp.ui.portable.HardwareMutationAdmission
import com.fairuniversal.offlineotp.ui.portable.HardwareOathOperation
import com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyOutcome
import com.fairuniversal.offlineotp.ui.portable.HardwareOathCommandFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareOperationOutcome
import com.fairuniversal.offlineotp.ui.portable.VaultSentences
import com.fairuniversal.offlineotp.ui.portable.HardwareEnrollmentFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareCommandAuthority
import com.fairuniversal.offlineotp.ui.portable.HardwareRemovalFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareConsentKind
import com.fairuniversal.offlineotp.ui.portable.HardwareConsentText
import com.fairuniversal.offlineotp.ui.AndroidHardwareConsent
import com.fairuniversal.offlineotp.ui.host.HardwareConsentComposeView
import com.fairuniversal.offlineotp.ui.vault.HardwarePageAccount
import com.fairuniversal.offlineotp.ui.vault.HardwarePageStrings
import com.fairuniversal.offlineotp.ui.vault.HardwarePageProjection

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
import com.fairuniversal.offlineotp.ui.host.HardwareCopyComposeView
import com.fairuniversal.offlineotp.ui.AndroidHardwareCopyStrings
import com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView
import com.fairuniversal.offlineotp.ui.host.HardwareOathDeleteComposeView
import com.fairuniversal.offlineotp.ui.host.HardwareOathRenameComposeView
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
    private var enrollmentFlow: HardwareEnrollmentFlow? = null
    private var oathCommand: HardwareOathCommandFlow? = null
    private var seedCopyFlow: HardwareSeedCopyFlow? = null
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
        val accounts = listed?.items?.mapIndexed { index, account ->
            HardwarePageAccount(
                label = displayName(account.credential.issuer.orEmpty(), account.credential.accountName),
                code = account.code?.takeIf { index !in expiredAccounts && account.usableAt(clock()) },
                counterBased = account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP)
        }.orEmpty()
        val words = HardwarePageStrings(
            listAccounts = activity.getString(R.string.hardware_list),
            copy = activity.getString(R.string.hardware_copy),
            enroll = activity.getString(R.string.hardware_enroll),
            remove = activity.getString(R.string.hardware_remove),
            calculate = activity.getString(R.string.hardware_calculate),
            deleteAccount = { name -> activity.getString(R.string.hardware_delete_account, name) },
            renameAccount = { name -> activity.getString(R.string.hardware_rename_account, name) },
            nextHotp = activity.getString(R.string.hardware_hotp_next))
        page.render(
            title = activity.getString(R.string.hardware_title), introduction = activity.getString(R.string.hardware_intro),
            passwordLabel = activity.getString(R.string.hardware_oath_password_hint),
            groups = HardwarePageProjection.groups(listRevision, accounts, deviceBusy, words),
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
                    val code = account.code?.takeIf { index !in expiredAccounts && account.usableAt(clock()) }
                    val command = HardwarePageAction.command(target.action,
                        account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP, code != null)
                    when (command) {
                        HardwarePageAction.Command.DELETE -> confirmAccountDeletion(accounts.deviceId, account, listRevision)
                        HardwarePageAction.Command.RENAME -> confirmAccountRename(accounts.deviceId, account, listRevision)
                        HardwarePageAction.Command.CONSENT_COUNTER -> confirmHotp(accounts.deviceId, account, listRevision, typedPassword.copyOf())
                        HardwarePageAction.Command.CALCULATE -> calculate(accounts.deviceId, account, typedPassword.copyOf())
                        HardwarePageAction.Command.COPY_CODE -> {
                            if (code != null) {
                                Tools.copyToClipboard(activity, code)
                                showHardwareStatus(R.string.toast_copied_to_clipboard)
                            }
                        }
                        HardwarePageAction.Command.IGNORE -> Unit
                    }
                }
            }
        } finally { typedPassword.fill('\u0000') }
    }

    private fun sessionReady(): Boolean = VaultSession.isCurrent(generation) && VaultSession.getKey() != null

    private fun clearSensitiveUi() {
        enrollmentFlow?.close(); enrollmentFlow = null
        seedCopyFlow?.close(VaultSentences.hardware); seedCopyFlow = null
        oathCommand?.close(VaultSentences.hardware); oathCommand = null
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
                                 interruptedMessage: Int? = null, onCanceled: () -> Unit = {},
                                 oathOperation: HardwareOathOperation? = HardwareOathOperation.READ,
                                 counterBased: Boolean = false, counterConsent: Boolean = false,
                                 finished: (T?, Boolean) -> Unit) {
        // The shared handoff owns the release: the worker takes the command's input once, and a
        // device that never reaches the worker has its PIN wiped and its entry destroyed here.
        val input = OperationHandoff<CommandInput, Unit>(CommandInput(explicitPin, entry), JvmOperationLock(),
            wipe = { it.release() })
        if (!sessionReady()) { input.cancel(); onCanceled(); return }
        val command = if (protocol == HardwareKeyDiscovery.Protocol.OATH && oathOperation != null)
            (oathCommand ?: HardwareOathCommandFlow(generation).also { oathCommand = it }) else null
        val authority = object : HardwareCommandAuthority {
            override fun generation() = VaultSession.generation()
            override fun authorized() = sessionReady() && (command == null || oathCommand === command)
        }
        val ticket = command?.begin(authority, oathOperation ?: HardwareOathOperation.READ, counterBased, counterConsent, explicitPin?.size ?: 0)
        if (command != null && ticket == 0L) { input.cancel(); return }
        if (command?.retireAccounts == true) retireHardwareAccounts()
        fun cancelPresentation() {
            command?.close(VaultSentences.hardware)
            if (command != null) retireHardwareAccounts()
            if (command != null && oathCommand === command) oathCommand = null
            onCanceled()
        }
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
                cancelPresentation()
                // A canceled hardware command may already have mutated the key.
                if (interruptedMessage != null && sessionReady()) showHardwareStatus(interruptedMessage)
                deviceBusy = false
                if (sessionReady()) publishHardwarePage()
            }
        }
        deviceBusy = true
        publishHardwarePage()
        var completionEntered = false
        try {
            progress.show()
            discovery.start(protocol, { device, permitted ->
                val taken = input.take()
                if (taken == null) throw IllegalStateException("Canceled")
                try { work(device, taken.pin?.takeIf { it.isNotEmpty() }, permitted) } finally { taken.release() }
            }, discard, { input.cancel() }, cancelWork) { result, success ->
                completionEntered = true
                if (dialog === progress) dialog = null
                progress.dismiss()
                deviceBusy = false
                val completion = command?.complete(ticket!!, authority,
                    if (success) HardwareOperationOutcome.SUCCESS else HardwareOperationOutcome.FAILED,
                    (result as? HardwareOathClient.Accounts)?.items?.isEmpty() == true, null, VaultSentences.hardware)
                if (completion?.clearAccounts == true) retireHardwareAccounts()
                if (sessionReady() && (completion == null || completion.accepted)) {
                    finished(result, success)
                    publishHardwarePage()
                } else {
                    cancelPresentation()
                    if (success && result != null) discard(result)
                }
            }
        } catch (error: Exception) {
            // A synchronous completion consumer can throw through discovery.start(). It has
            // already consumed the outcome; never call finished() again as a startup failure.
            if (completionEntered) throw error
            // Discovery/window startup may fail before either asynchronous cleanup callback exists.
            input.cancel()
            if (dialog === progress) dialog = null
            discovery.cancel()
            progress.dismiss()
            deviceBusy = false
            val completion = command?.complete(ticket!!, authority, HardwareOperationOutcome.START_FAILED,
                false, null, VaultSentences.hardware)
            if (completion?.clearAccounts == true) retireHardwareAccounts()
            if (sessionReady() && (completion == null || completion.accepted)) {
                finished(null, false)
                publishHardwarePage()
            }
        }
    }

    private fun listAccounts(pin: CharArray) {
        runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
            work = { device, pin, permitted -> HardwareOathClient.list(device, pin, permitted) }) { result, success ->
            if (!success || result == null) showFailure() else renderAccounts(result)
        }
    }

    private fun retireHardwareAccounts() {
        listed = null
        listRevision++
        expiredAccounts.clear()
        handler.removeCallbacksAndMessages(null)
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

    private fun accountMutation(operation: HardwareOathOperation, deviceId: String,
                                account: HardwareOathClient.Account, ownsPrompt: () -> Boolean,
                                dismiss: () -> Unit) = HardwareAccountMutationFlow(operation,
        account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP,
        account.credential.period.toLong(), object : HardwareAccountMutationPort {
            override fun generation() = VaultSession.generation()
            override fun accountRevision() = listRevision.toLong()
            override fun authorized() = ownsPrompt() && sessionReady() && !deviceBusy
            override fun dismissConsent() = dismiss()
            override fun retireAccounts() = renderAccounts(HardwareOathClient.Accounts(deviceId, emptyList()))
        })

    private fun confirmAccountRename(deviceId: String, account: HardwareOathClient.Account, revision: Int) {
        if (revision != listRevision || !sessionReady() || deviceBusy) return
        lateinit var view: HardwareOathRenameComposeView
        val flow = accountMutation(HardwareOathOperation.RENAME, deviceId, account,
            ownsPrompt = { composeDialog === view }, dismiss = { dismissComposeDialog(view) })
        view = HardwareOathRenameComposeView(activity,
            displayName(account.credential.issuer.orEmpty(), account.credential.accountName),
            onConfirm = { pin, issuer, name ->
                val admission = flow.submit(issuer, name) {
                    runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
                        work = { device, password, permitted ->
                            HardwareOathClient.renameOnKey(device, password, deviceId, account.credential, issuer, name, true, permitted)
                            true
                        }, interruptedMessage = R.string.hardware_rename_uncertain, oathOperation = HardwareOathOperation.RENAME) { _, success ->
                        hardwareStatus = flow.completionMessage(success, activity.getString(R.string.hardware_rename_done),
                            activity.getString(R.string.hardware_rename_uncertain))
                        publishHardwarePage()
                    }
                }
                if (admission != HardwareMutationAdmission.ACCEPTED) pin.fill('\u0000')
                if (admission == HardwareMutationAdmission.INVALID_NAME) showHardwareStatus(R.string.hardware_rename_invalid)
            }, onDismiss = { dismissComposeDialog(view) },
            strings = AndroidHardwareOathDialogStrings.of(activity))
        showComposeDialog(view, flow::close)
    }

    private fun confirmAccountDeletion(deviceId: String, account: HardwareOathClient.Account, revision: Int) {
        if (revision != listRevision || !sessionReady() || deviceBusy) return
        lateinit var view: HardwareOathDeleteComposeView
        val flow = accountMutation(HardwareOathOperation.DELETE, deviceId, account,
            ownsPrompt = { composeDialog === view }, dismiss = { dismissComposeDialog(view) })
        view = HardwareOathDeleteComposeView(activity,
            displayName(account.credential.issuer.orEmpty(), account.credential.accountName),
            onConfirm = { pin ->
                val admission = flow.submit {
                    runOperation(HardwareKeyDiscovery.Protocol.OATH, explicitPin = pin,
                        work = { device, password, permitted ->
                            HardwareOathClient.deleteFromKey(device, password, deviceId, account.credential, true, permitted)
                            true
                        }, interruptedMessage = R.string.hardware_delete_uncertain, oathOperation = HardwareOathOperation.DELETE) { _, success ->
                        hardwareStatus = flow.completionMessage(success, activity.getString(R.string.hardware_delete_done),
                            activity.getString(R.string.hardware_delete_uncertain))
                        publishHardwarePage()
                    }
                }
                if (admission != HardwareMutationAdmission.ACCEPTED) pin.fill('\u0000')
            }, onDismiss = { dismissComposeDialog(view) },
            strings = AndroidHardwareOathDialogStrings.of(activity))
        showComposeDialog(view, flow::close)
    }

    private fun confirmHotp(deviceId: String, account: HardwareOathClient.Account, revision: Int, pin: CharArray) {
        if (revision != listRevision || !sessionReady()) { pin.fill('\u0000'); return }
        var owned: CharArray? = pin
        lateinit var view: HardwareConsentComposeView
        val flow = AndroidHardwareConsent.flow(activity, HardwareConsentKind.ADVANCE_COUNTER, settingsProvider,
            revision = { listRevision }, isAuthorized = { composeDialog === view && sessionReady() && !deviceBusy })
        view = HardwareConsentComposeView(activity, flow,
            onConfirmed = { unused ->
                unused.fill('\u0000')
                val password = owned; owned = null
                dismissComposeDialog(view)
                if (password != null) calculate(deviceId, account, password)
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
            interruptedMessage = if (hotp) R.string.hardware_hotp_uncertain else null,
            counterBased = hotp, counterConsent = hotp) { result, success ->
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
        val flow = HardwareSeedCopyFlow(generation, candidates.size)
        seedCopyFlow?.close(VaultSentences.hardware); seedCopyFlow = flow
        val authority = object : HardwareCommandAuthority {
            override fun generation() = VaultSession.generation()
            override fun authorized() = sessionReady() && seedCopyFlow === flow && !deviceBusy
        }
        var transferred = false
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
                if (!flow.select(authority, index) || !flow.beginWrite(authority, typedPin.size, true) || !flow.start(authority)) {
                    typedPin.fill('\u0000'); return@HardwareCopyComposeView
                }
                transferred = true
                val selected = candidates.getOrNull(index)
                if (selected != null) candidates.removeAt(index)
                candidates.forEach { it.destroy() }
                candidates.clear()
                dismissComposeDialog(copyView)
                if (selected != null) {
                    confirmCopy(selected, typedPin, requireTouch, flow, authority)
                } else {
                    typedPin.fill('\u0000')
                }
            },
            onDismiss = { dismissComposeDialog(copyView) }
        )
        showComposeDialog(copyView) {
            if (!transferred) flow.close(VaultSentences.hardware)
            candidates.forEach { it.destroy() }
            candidates.clear()
        }
    }

    private fun confirmCopy(entry: Entry, typedPin: CharArray?, requireTouch: Boolean,
                            flow: HardwareSeedCopyFlow, authority: HardwareCommandAuthority) {
        runOperation(HardwareKeyDiscovery.Protocol.OATH, entry, explicitPin = typedPin, oathOperation = null,
            onCanceled = { flow.close(VaultSentences.hardware) },
            work = { device, pin, permitted -> HardwareOathClient.copyToKey(device, pin, entry, requireTouch, permitted); true },
            interruptedMessage = R.string.hardware_copy_uncertain) { _, success ->
            if (!flow.complete(authority, if (success) HardwareSeedCopyOutcome.COPIED else HardwareSeedCopyOutcome.UNCERTAIN)) return@runOperation
            hardwareStatus = com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyPresentation.message(
                flow.phase, null, activity.getString(R.string.hardware_copy_done),
                activity.getString(R.string.hardware_copy_uncertain), activity.getString(R.string.hardware_failed)).orEmpty()
            publishHardwarePage()
        }
    }

    private fun confirmEnrollment() {
        lateinit var view: HardwareConsentComposeView
        val flow = AndroidHardwareConsent.flow(activity, HardwareConsentKind.ENROLL_UNLOCK, settingsProvider,
            revision = { listRevision }, isAuthorized = { composeDialog === view && sessionReady() && !deviceBusy })
        if (!flow.available) {
            hardwareStatus = flow.text(HardwareConsentText.PASSWORD_REQUIRED)
            publishHardwarePage()
            return
        }
        view = HardwareConsentComposeView(activity, flow,
            onConfirmed = { typedPin -> dismissComposeDialog(view); enroll(typedPin) },
            onDismiss = { dismissComposeDialog(view) })
        showComposeDialog(view)
    }

    private fun enroll(typedPin: CharArray? = null) {
        if (deviceBusy || enrollmentFlow?.busy == true) { typedPin?.fill('\u0000'); return }
        val flow = HardwareEnrollmentFlow(generation)
        enrollmentFlow?.close(); enrollmentFlow = flow
        val authority = object : HardwareCommandAuthority {
            override fun generation() = VaultSession.generation()
            override fun authorized() = sessionReady() && enrollmentFlow === flow
        }
        val ticket = flow.reserve(authority, typedPin?.size ?: 0)
        if (ticket == 0L) { typedPin?.fill('\u0000'); return }
        val key = VaultSession.getKey() ?: run { typedPin?.fill('\u0000'); flow.fail(ticket); return }
        if (!flow.start(ticket, VaultSession.generation(), sessionReady())) { typedPin?.fill('\u0000'); return }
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
            }, discard = { it.close() }, cancelWork = { state.cancel() }, onCanceled = { flow.close() }) { result, success ->
            // Common completion admission precedes envelope persistence, including native callbacks.
            if (!flow.beginCompletion(ticket, authority)) { result?.close(); return@runOperation }
            val saved = try { result?.use {
                success && HardwareUnlockStore.save(activity, generation, key, it.envelope, it.prf) { sessionReady() }
            } == true } catch (_: Exception) { false }
            if (!sessionReady()) { flow.close(); return@runOperation }
            if (!flow.complete(ticket, authority, saved)) return@runOperation
            if (!saved) showFailure()
            else showHardwareStatus(R.string.hardware_enroll_done)
        }
    }

    private fun confirmRemoval() {
        val removal = HardwareRemovalFlow(generation)
        lateinit var view: HardwareConsentComposeView
        val flow = AndroidHardwareConsent.flow(activity, HardwareConsentKind.REMOVE_UNLOCK, settingsProvider,
            revision = { listRevision }, isAuthorized = { composeDialog === view && sessionReady() && !deviceBusy })
        view = HardwareConsentComposeView(activity, flow,
            onConfirmed = { unused ->
                unused.fill('\u0000')
                if (removal.beginSnapshot(VaultSession.generation(), sessionReady())) {
                    dismissComposeDialog(view)
                    val key = VaultSession.getKey()
                    val removed = try { key != null && HardwareUnlockStore.remove(activity, generation, key) }
                        catch (_: Exception) { false }
                    if (removal.complete(removed, VaultSession.generation(), sessionReady())) {
                        hardwareStatus = removal.message(activity.getString(R.string.hardware_remove_done),
                            activity.getString(R.string.hardware_failed))
                        publishHardwarePage()
                    }
                }
            }, onDismiss = { dismissComposeDialog(view) })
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
