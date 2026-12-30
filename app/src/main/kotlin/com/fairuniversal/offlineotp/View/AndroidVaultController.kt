package com.fairuniversal.offlineotp.View

import com.fairuniversal.offlineotp.ui.portable.CredentialCopyPresentation
import com.fairuniversal.offlineotp.ui.portable.CredentialCopyRoute

import com.fairuniversal.offlineotp.ui.portable.PasswordCopyPresentation
import com.fairuniversal.offlineotp.ui.portable.PasswordCopyRoute

import com.fairuniversal.offlineotp.ui.portable.VaultModalNavigation
import com.fairuniversal.offlineotp.ui.portable.VaultModalPort
import com.fairuniversal.offlineotp.ui.portable.VaultModalKind
import com.fairuniversal.offlineotp.ui.portable.EntryEditKind
import com.fairuniversal.offlineotp.ui.portable.EntryEditorAction
import com.fairuniversal.offlineotp.ui.portable.EntryEditorRouting

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Filter
import android.widget.Filterable


import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder

import com.fairuniversal.offlineotp.Activities.MainActivity
import com.fairuniversal.offlineotp.Activities.requestPasswordArchiveExport
import com.fairuniversal.offlineotp.Activities.showEntryCategory
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.BackupTaskResult
import com.fairuniversal.offlineotp.Tasks.UiBasedBackgroundTask
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.EntryPersistence
import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.NewEntries
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMoveDecision
import com.fairuniversal.offlineotp.domain.EntryMovePolicy
import com.fairuniversal.offlineotp.domain.EntryMoveRequest
import com.fairuniversal.offlineotp.domain.EntryMoveRow
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.EmailDetailsComposeView
import com.fairuniversal.offlineotp.ui.AndroidEmailDetailsStrings
import com.fairuniversal.offlineotp.ui.AndroidEmailDialogStrings
import com.fairuniversal.offlineotp.ui.host.EmailPasswordComposeView
import com.fairuniversal.offlineotp.ui.host.EmailSettingsComposeView
import com.fairuniversal.offlineotp.ui.host.EntryCopyComposeView
import com.fairuniversal.offlineotp.ui.host.EntryDetailsComposeView
import com.fairuniversal.offlineotp.ui.host.QrCodeComposeView

import java.util.ArrayList
import java.util.Collections
import java.util.IdentityHashMap
import java.util.function.BiConsumer
import java.util.function.Consumer

import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultProjection
import com.fairuniversal.offlineotp.ui.vault.VaultStrings
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.ui.portable.RevealClock
import com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings
import com.fairuniversal.offlineotp.ui.portable.VaultOperationStrings
import com.fairuniversal.offlineotp.ui.portable.VaultSentences
import javax.crypto.SecretKey
import com.fairuniversal.offlineotp.domain.SshCopyField

/** Android vault operations and session/search ownership, independent of the list renderer. */
class AndroidVaultController(
    context: Context,
    private val changes: Changes
) : Filterable, EntryEditorHost {

    private val context: Context = context
    // The messages and operation names are the shared catalogues'; this host typed six of them
    // itself. `VaultControllerStrings` has no Android resource mapping yet, so this reads the
    // shipped English — the same words the other two builds show, which is the point of the change.
    private val messages: VaultControllerStrings = VaultSentences.controller
    private val operations: VaultOperationStrings = VaultSentences.operations
    private var filter: EntryFilter? = null
    private val entries: EntryList = EntryList()
    /** When a revealed card is withdrawn again: the same clock the desktop and the iPhone read. */
    private val revealClock = RevealClock()
    /** The entry of the last card command: whatever editor or dialog is open belongs to it. */
    private var openTarget: EntryActionTarget? = null

    /**
     * Persists whether these entries are revealed (`details_visible`), all of them in one write.
     *
     * The vault's own field is the only reveal state on every build. A failed write leaves the entries
     * concealed in memory. No automatic backup is made for it: nothing the user stored has changed.
     */
    private fun setRevealed(targets: List<Entry>, visible: Boolean): Boolean {
        val key = encryptionKey
        if (targets.isEmpty() || key == null || VaultSession.getKey() !== key) return false
        targets.forEach { it.setDetailsVisible(visible) }
        val result = persistence.save(entries.getEntries(), key, false, null)
        if (result is VaultWriteResult.Saved) return true
        targets.forEach { it.setDetailsVisible(false) }
        showFeedback(messages.visibilitySaveFailed)
        if (result is VaultWriteResult.RecoveryRequired) loadEntries()
        return false
    }

    private fun toggleReveal(entry: Entry): Boolean {
        val show = !entry.areDetailsVisible()
        val saved = setRevealed(listOf(entry), show)
        if (saved && show) revealClock.opened(entry.getListId(), System.currentTimeMillis())
        notifyEntryChanged(entry)
        return saved
    }

    /** Conceals the entries whose reveal time is up, except the one an open editor or dialog belongs to. */
    private fun expireRevealed(nowMillis: Long, generation: Long) {
        val open = composeEditorView?.editsEntry == true || dialogs.isOpen() || activeQrDialog != null ||
            activeCopyChooserDialog != null || activePasswordDialog != null || activeEmailDialog != null
        if (!open) openTarget = null
        val held = openTarget?.resolve(entries, generation)?.getListId()
        val expired = revealClock.expired(projection.revealedIds(), settings.getTapToRevealTimeout(), nowMillis, held)
        if (expired.isNotEmpty()) setRevealed(entries.getEntries().filter { it.getListId() in expired }, false)
    }

    private val presentation: EntryListPresentation = EntryListPresentation(entries)
    /** The one frame projection for this unlocked session; frames read it instead of rebuilding it. */
    private val projection = VaultProjection(entries, presentation)
    private val persistence: EntryPersistence = EntryPersistence(context)
    private val settings: Settings = Settings(context)
    private val dialogs: EntryActionDialogs = EntryActionDialogs(context)
    private var activeQrDialog: ComposeDialogHost? = null
    private var activeCopyChooserDialog: ComposeDialogHost? = null
    private var activePasswordDialog: ComposeDialogHost? = null
    private var activeEmailDialog: ComposeDialogHost? = null

    private var composeEditorView: com.fairuniversal.offlineotp.ui.vault.VaultViewHost? = null
    private var composeEditTarget: EntryActionTarget? = null

    /**
     * Activity-owned prompt slots, retired whenever this controller installs an overlay of its own.
     *
     * The desktop has one modal owner; Android grew two (the vault's editors here, the Activity's
     * settings prompts) and nothing retired one when the other opened. The Activity wires this to
     * its own shared navigation so both halves apply the same replacement rule.
     */
    internal var retireActivityPrompts: (() -> Unit)? = null

    /** Native window/identity effects only; shared navigation owns replacement and retention. */
    private val editorNavigation = VaultModalNavigation(object : VaultModalPort {
        override fun generation() = VaultSession.generation()
        override fun authorized() = encryptionKey != null && VaultSession.getKey() === encryptionKey
        override fun dismiss(kind: VaultModalKind) = dismissModal(kind)
        override fun clearFeedback() = Unit
    })

    /**
     * Dismisses the families this controller owns. Shared navigation decides *when*; this is the
     * native half, and the same entry point the Activity's modal owner calls so a settings prompt
     * and a card editor can no longer be open at once.
     */
    internal fun dismissModal(kind: VaultModalKind) {
        when (kind) {
            VaultModalKind.EDIT -> { composeEditorView?.clearEntryEditor(); composeEditTarget = null }
            VaultModalKind.ACTIONS -> { activeQrDialog?.dismiss(); activeQrDialog = null }
            VaultModalKind.DETAILS -> {
                activePasswordDialog?.dismiss(); activePasswordDialog = null
                activeEmailDialog?.dismiss(); activeEmailDialog = null
            }
            else -> Unit // Families this controller does not own: the Activity's prompts.
        }
    }

    private fun navigateFromEditor(target: EntryActionTarget, kind: EntryEditKind, action: EntryEditorAction,
                                   show: (Entry) -> Unit) {
        synchronized(VaultSession.MutationLock) {
            editorNavigation.fromEditor(kind, action, isCurrent = {
                composeEditTarget === target && target.resolve(entries, VaultSession.generation())?.areDetailsVisible() == true
            }) {
                // Native identity/reveal must still hold after dismissal callbacks.
                val actual = target.resolve(entries, VaultSession.generation())
                if (actual != null && encryptionKey != null && VaultSession.getKey() === encryptionKey && actual.areDetailsVisible()) show(actual)
            }
        }
    }

    fun attachComposeEditor(view: com.fairuniversal.offlineotp.ui.vault.VaultViewHost) {
        if (composeEditorView !== view) {
            composeEditorView?.clearEntryEditor()
            composeEditTarget = null
            composeEditorView = view
        }
    }

    private fun submitCreatedEditor(
        flow: com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow, generation: Long,
        owns: () -> Boolean, build: () -> Entry, clear: () -> Unit
    ): String? = synchronized(VaultSession.MutationLock) {
        val key = encryptionKey
        var category: EntryListPresentation.Category? = null
        fun authorized() = owns() && VaultSession.isCurrent(generation) && key != null && encryptionKey === key && VaultSession.getKey() === key
        val outcome = flow.execute(::authorized, ::authorized,
            build = { build().also { category = EntryListPresentation.categoryOf(it) } },
            persist = { importEntries(arrayListOf(it), publishCategory = false)?.added == 1 },
            release = { draft -> if (entries.getEntries().none { it === draft }) draft.destroy() })
        if (outcome == com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.STALE && owns()) clear()
        if (outcome == com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.SAVED) setCategory(category)
        com.fairuniversal.offlineotp.ui.portable.EditorSubmissionPresentation.message(outcome, messages)
    }

    private fun submitExistingEditor(
        flow: com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow, target: EntryActionTarget,
        owns: () -> Boolean, build: (Entry) -> Entry, clear: () -> Unit
    ): String? = synchronized(VaultSession.MutationLock) {
        val generation = VaultSession.generation()
        val key = encryptionKey
        var actual: Entry? = null
        fun authorized() = owns() && composeEditTarget === target && VaultSession.isCurrent(generation) &&
            key != null && encryptionKey === key && VaultSession.getKey() === key
        val outcome = flow.execute(
            before = { actual = target.resolve(entries, VaultSession.generation()); authorized() && actual?.areDetailsVisible() == true },
            after = ::authorized, build = { build(checkNotNull(actual)) },
            persist = { replaceEntry(checkNotNull(actual), it, preserveMissingPin = false) },
            release = { draft -> if (entries.getEntries().none { it === draft }) draft.destroy() })
        if (outcome == com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.STALE && owns()) clear()
        if (outcome == com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.SAVED) composeEditTarget = null
        com.fairuniversal.offlineotp.ui.portable.EditorSubmissionPresentation.message(outcome, messages)
    }

    fun openSharedCreation(type: Entry.OTPType = Entry.OTPType.TOTP): Boolean {
        val view = composeEditorView ?: return false
        if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return false
        val generation = VaultSession.generation()
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        val initial = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = type)
        composeEditTarget = null
        view.showEntryEditor(initial, editing = false) { input ->
            submitCreatedEditor(submission, generation, { view.ownsEntryEditor(initial) }, { input.build() }, view::clearEntryEditor)
        }
        view.setSharedCreationHandlers(
            initial = initial,
            onPasswordSubmit = { input ->
                submitCreatedEditor(submission, generation, { view.ownsEntryEditor(initial) }, { input.buildNew() }, view::clearEntryEditor)
            },
            onEmailSubmit = { input ->
                submitCreatedEditor(submission, generation, { view.ownsEntryEditor(initial) }, { input.build() }, view::clearEntryEditor)
            }
        )
        return true
    }

    /**
     * The add action opens the category's creation form, on every category. Importing an
     * otpauth:// link is a tools row, so add and tools no longer offer the same thing twice.
     */
    fun openAddEntry(
        category: EntryListPresentation.Category? = presentation.selection().category
    ): Boolean = openCreationForCategory(category)

    fun openCreationForCategory(
        category: EntryListPresentation.Category? = presentation.selection().category
    ): Boolean {
        // OTPs are added by QR codes only: an OTP category opens the QR-tool menu instead of the
        // manual form (which carried the now-removed totp/hotp/motp type picker). Notes, SSH keys,
        // passwords and emails keep their own creation form.
        if (com.fairuniversal.offlineotp.ui.portable.AddEntryMenu.isOtpCategory(category?.name)) {
            val view = composeEditorView ?: return false
            if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return false
            // Android has no screen-region capture, so the screenshot tool is not offered.
            view.showAddOtpMenu(
                Any(),
                listOf(
                    com.fairuniversal.offlineotp.ui.portable.OtpAddOption.SCAN_QR,
                    com.fairuniversal.offlineotp.ui.portable.OtpAddOption.LOAD_QR_FILE,
                    com.fairuniversal.offlineotp.ui.portable.OtpAddOption.IMPORT_LINK
                )
            )
            return true
        }
        val defaults = com.fairuniversal.offlineotp.ui.portable.EntryEditorRouting.creation(category?.name.orEmpty())
        return when (defaults.mode) {
            com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.PASSWORD -> openPasswordCreation()
            com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.EMAIL -> openEmailCreation()
            com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.MANUAL -> openSharedCreation(Entry.OTPType.valueOf(defaults.kind))
        }
    }

    fun openPasswordCreation(): Boolean {
        val view = composeEditorView ?: return false
        if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return false
        val generation = VaultSession.generation()
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        val key = Any()
        composeEditTarget = null
        view.showPasswordCreation(
            key = key,
            onSwitchToManual = {
                if (view.ownsPasswordCreation(key) && VaultSession.isCurrent(generation)) {
                    openSharedCreation(Entry.OTPType.TOTP)
                }
            },
            onSwitchToEmail = {
                if (view.ownsPasswordCreation(key) && VaultSession.isCurrent(generation)) {
                    openEmailCreation()
                }
            }
        ) { input ->
            submitCreatedEditor(submission, generation, { view.ownsPasswordCreation(key) }, { input.buildNew() }, view::clearEntryEditor)
        }
        return true
    }

    fun openEmailCreation(): Boolean {
        val view = composeEditorView ?: return false
        if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return false
        val generation = VaultSession.generation()
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        val key = Any()
        composeEditTarget = null
        view.showEmailCreation(
            key = key,
            onSwitchToManual = {
                if (view.ownsEmailCreation(key) && VaultSession.isCurrent(generation)) {
                    openSharedCreation(Entry.OTPType.TOTP)
                }
            },
            onSwitchToPassword = {
                if (view.ownsEmailCreation(key) && VaultSession.isCurrent(generation)) {
                    openPasswordCreation()
                }
            }
        ) { input ->
            submitCreatedEditor(submission, generation, { view.ownsEmailCreation(key) }, { input.build() }, view::clearEntryEditor)
        }
        return true
    }

    private fun deleteFromComposeEditor(
        view: com.fairuniversal.offlineotp.ui.vault.VaultViewHost,
        target: EntryActionTarget
    ) {
        if (composeEditorView !== view) return
        val actual = target.resolve(entries, VaultSession.generation()) ?: return
        navigateFromEditor(target, EntryEditorRouting.edit(actual.isEmail(), actual.isPassword() || actual.isPasswordArchive()),
            EntryEditorAction.DELETE) { current ->
            val pos = presentation.indexOf(current)
            if (pos >= 0) removeItem(pos)
        }
    }

    private fun openManualEntryDetailsDialog(entry: Entry): Boolean {
        if (!entry.areDetailsVisible()) return false
        val text = com.fairuniversal.offlineotp.Utilities.EntryMetadataDetails.format(entry) ?: return false
        val activity = context as? Activity ?: return false
        activePasswordDialog?.dismiss()
        activePasswordDialog = null
        val titleSuffix = entry.getIssuer().ifBlank { entry.getLabel() }
        val title = com.fairuniversal.offlineotp.ui.portable.EntryModalPresentation.namedTitle(
            operations.details, titleSuffix, operations)
        val pending = object { var host: ComposeDialogHost? = null }
        val view = EntryDetailsComposeView(
            activity = activity,
            title = title,
            body = text,
            confirmLabel = context.getString(R.string.button_ok),
            onDismiss = {
                pending.host?.dismiss()
                if (activePasswordDialog === pending.host) activePasswordDialog = null
            }
        )
        pending.host = view
        retireActivityPrompts?.invoke()
        activePasswordDialog = view
        view.show()
        return true
    }

    private fun openPasswordDetailsDialog(entry: Entry): Boolean {
        if (!entry.isPassword() || !entry.areDetailsVisible()) return false
        val activity = context as? Activity ?: return false
        val fields = entry.getPasswordFields()
        val text = com.fairuniversal.offlineotp.Utilities.SshBossCredentials.formatPasswordDetails(fields)
        activePasswordDialog?.dismiss()
        activePasswordDialog = null
        val pending = object { var host: ComposeDialogHost? = null }
        val view = EntryDetailsComposeView(
            activity = activity,
            title = context.getString(R.string.password_details),
            body = text,
            confirmLabel = context.getString(R.string.button_ok),
            onDismiss = {
                pending.host?.dismiss()
                if (activePasswordDialog === pending.host) activePasswordDialog = null
            }
        )
        pending.host = view
        retireActivityPrompts?.invoke()
        activePasswordDialog = view
        view.show()
        return true
    }

    private fun openEmailEditor(target: EntryActionTarget, entry: Entry): Boolean {
        val view = composeEditorView ?: return false
        if (!entry.isEmail() || !entry.areDetailsVisible()) return false
        val initial = com.fairuniversal.offlineotp.Utilities.EmailEditInput.fromEntry(entry)
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        retireActivityPrompts?.invoke()
        composeEditTarget = target
        view.showEmailEditor(
            initial = initial,

            onViewDetails = {
                navigateFromEditor(target, EntryEditKind.EMAIL_ACCOUNT, EntryEditorAction.DETAILS) { actual ->
                    if (actual.isEmail()) openEmailDetailsDialog(target, actual)
                }
            },
            onDelete = { deleteFromComposeEditor(view, target) }
        ) { input ->
            submitExistingEditor(submission, target, { view.ownsEmailEditor(initial) }, { actual -> input.build(actual) }, { view.clearEntryEditor() })
        }
        return true
    }

    private fun openEmailSettingsEditor(target: EntryActionTarget, entry: Entry): Boolean {
        if (!entry.isEmail() || !entry.areDetailsVisible()) return false
        val activity = context as? Activity ?: return false
        activeEmailDialog?.dismiss()
        activeEmailDialog = null
        val initial = com.fairuniversal.offlineotp.Utilities.EmailSettingsInput.fromEntry(entry)
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        retireActivityPrompts?.invoke()
        composeEditTarget = target
        val pending = object { var host: ComposeDialogHost? = null }
        val dialog = EmailSettingsComposeView(
            activity = activity,
            initial = initial,
            strings = AndroidEmailDialogStrings.of(activity),
            onSubmit = { input ->
                submitExistingEditor(submission, target, { activeEmailDialog === pending.host }, { actual -> input.build(actual) }, { pending.host?.dismiss(); if (activeEmailDialog === pending.host) activeEmailDialog = null })
            },
            onDismiss = {
                pending.host?.dismiss()
                if (activeEmailDialog === pending.host) activeEmailDialog = null
            }
        )
        pending.host = dialog
        retireActivityPrompts?.invoke()
        activeEmailDialog = dialog
        dialog.show()
        return true
    }

    private fun openEmailPasswordEditor(target: EntryActionTarget, entry: Entry): Boolean {
        if (!entry.isEmail() || !entry.areDetailsVisible()) return false
        val activity = context as? Activity ?: return false
        activeEmailDialog?.dismiss()
        activeEmailDialog = null
        val initial = com.fairuniversal.offlineotp.ui.vault.EmailPasswordInput.fromEntry(entry)
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        retireActivityPrompts?.invoke()
        composeEditTarget = target
        val pending = object { var host: ComposeDialogHost? = null }
        val dialog = EmailPasswordComposeView(
            activity = activity,
            initial = initial,
            strings = AndroidEmailDialogStrings.of(activity),
            onSubmit = { input ->
                submitExistingEditor(submission, target, { activeEmailDialog === pending.host }, { actual -> input.build(actual) }, { pending.host?.dismiss(); if (activeEmailDialog === pending.host) activeEmailDialog = null })
            },
            onDismiss = {
                pending.host?.dismiss()
                if (activeEmailDialog === pending.host) activeEmailDialog = null
            }
        )
        pending.host = dialog
        retireActivityPrompts?.invoke()
        activeEmailDialog = dialog
        dialog.show()
        return true
    }

    private fun openEmailDetailsDialog(target: EntryActionTarget, entry: Entry): Boolean {
        if (!entry.isEmail() || !entry.areDetailsVisible()) return false
        activeEmailDialog?.dismiss()
        activeEmailDialog = null
        val activity = context as? Activity ?: return false
        val pending = object { var host: ComposeDialogHost? = null }
        val view = EmailDetailsComposeView(
            activity = activity,
            strings = AndroidEmailDetailsStrings.of(activity),
            rowsProvider = { visible ->
                var rows: List<EmailMaterial.Detail>? = null
                withTarget(target, Consumer { actual ->
                    if (actual.isEmail() && actual.areDetailsVisible()) {
                        rows = if (visible) {
                            EmailMaterial.details(actual.getEmailAccount(), revealSecrets = true)
                        } else {
                            EmailMaterial.details(actual.getEmailAccount(), revealSecrets = false)
                        }
                    }
                })
                rows
            },
            onDismiss = {
                pending.host?.dismiss()
                if (activeEmailDialog === pending.host) activeEmailDialog = null
            },
            onEditSettings = {
                pending.host?.dismiss()
                if (activeEmailDialog === pending.host) activeEmailDialog = null
                withTarget(target, Consumer { current ->
                    if (current.isEmail()) openEmailSettingsEditor(target, current)
                })
            },
            onEditPasswords = {
                pending.host?.dismiss()
                if (activeEmailDialog === pending.host) activeEmailDialog = null
                withTarget(target, Consumer { current ->
                    if (current.isEmail()) openEmailPasswordEditor(target, current)
                })
            }
        )
        pending.host = view
        retireActivityPrompts?.invoke()
        activeEmailDialog = view
        view.show()
        return true
    }

    private fun openPasswordEditor(target: EntryActionTarget, entry: Entry): Boolean {
        val view = composeEditorView ?: return false
        if (!entry.areDetailsVisible() || !com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput.supportsAny(entry)) return false
        val initial = com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput.fromAnyEntry(entry)
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        retireActivityPrompts?.invoke()
        composeEditTarget = target
        view.showPasswordEditor(
            initial = initial,

            onViewDetails = {
                navigateFromEditor(target, EntryEditKind.PASSWORD, EntryEditorAction.DETAILS) { actual ->
                    if (actual.isPassword()) openPasswordDetailsDialog(actual)
                }
            },
            onExportArchive = {
                navigateFromEditor(target, EntryEditKind.PASSWORD, EntryEditorAction.EXPORT_ARCHIVE) { actual ->
                    if (actual.isPasswordArchive()) (context as? MainActivity)?.requestPasswordArchiveExport(actual)
                }
            },
            onDelete = { deleteFromComposeEditor(view, target) }
        ) { input ->
            submitExistingEditor(submission, target, { view.ownsPasswordEditor(initial) }, { actual -> input.build(actual) }, { view.clearEntryEditor() })
        }
        return true
    }

    private fun openSharedEditor(target: EntryActionTarget, entry: Entry): Boolean {
        val view = composeEditorView ?: return false
        if (!entry.areDetailsVisible() || (entry.getType() !in com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.otpTypes && !entry.isNote() && !entry.isSshKey())) return false
        val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        retireActivityPrompts?.invoke()
        composeEditTarget = target
        val initial = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.forEntryEdit(entry)
        val canShowQr = entry.hasOtpUri()
        view.showEntryEditor(
            initial = initial,
            editing = true,
            onShowQrCode = if (canShowQr) ({
                navigateFromEditor(target, EntryEditKind.MANUAL, EntryEditorAction.QR) { actual ->
                    val pos = presentation.indexOf(actual)
                    if (actual.hasOtpUri() && pos >= 0) showQRCode(pos)
                }
            }) else null,
            onShareKeystrokes = if (canShowQr) ({
                navigateFromEditor(target, EntryEditKind.MANUAL, EntryEditorAction.SHARE_KEYSTROKES) { actual ->
                    val pos = presentation.indexOf(actual)
                    if (actual.hasOtpUri() && pos >= 0 && !establishPinIfNeeded(pos)) sendKeystrokes(actual)
                }
            }) else null,

            onViewDetails = {
                navigateFromEditor(target, EntryEditKind.MANUAL, EntryEditorAction.DETAILS) { openManualEntryDetailsDialog(it) }
            },
            onDelete = { deleteFromComposeEditor(view, target) }
        ) { input ->
            submitExistingEditor(submission, target, { view.ownsEntryEditor(initial) }, { actual -> input.build(actual) }, { view.clearEntryEditor() })
        }
        return true
    }

    /** The key the entries are encrypted with; null while the vault is locked. */
    var encryptionKey: SecretKey? = null

    fun getItemCount(): Int = presentation.size()

    /** Total entries in the vault, not the filtered view: the settings page states this. */
    fun totalEntryCount(): Int = entries.getEntries().size

    fun getItemId(position: Int): Long = presentation.get(position).getListId()

    /**
     * One appearance mapping for both frame derivation and the Compose view's layout.
     *
     * The stored preferences arrive through the same `PortableCardDisplaySelection` every host
     * builds (this one already existed for the card display dialog) and become render inputs through
     * the shared `VaultAppearance.from`. This used to be fourteen hand-picked fields here and a
     * different list on the desktop, which is how the two builds came to show 18 sp labels against
     * the theme's 20/13, 46 dp artwork against 40 dp, and countdowns against none.
     */
    fun composeAppearance(): VaultAppearance =
        VaultAppearance.from(settings.currentCardDisplaySelection(context))

    /**
     * Read the already-published Android projection. Never call applyFilter here: doing so would
     * bypass EntryFilter's generation/revision-checked asynchronous publication.
     */
    fun composeFrame(nowMillis: Long, strings: VaultStrings): AndroidVaultFrame? {
        synchronized(VaultSession.MutationLock) {
            if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return null
            val generation = VaultSession.generation()
            // A form the user cancelled leaves its target behind; it must not close the next form.
            if (composeEditorView?.editsEntry != true) composeEditTarget = null
            composeEditTarget?.let { target ->
                val current = target.resolve(entries, generation)
                if (current == null || !current.areDetailsVisible()) {
                    composeEditorView?.clearEntryEditor(); composeEditTarget = null
                }
            }
            expireRevealed(nowMillis, generation)
            val filter = VaultFilter.of(presentation.selection())
            val shown = (0 until presentation.size()).map { presentation.get(it) }
            val state = projection.snapshot(
                filter = filter, nowMillis = nowMillis, appearance = composeAppearance(), strings = strings
            )
            val targets = shown.associate { it.getListId() to EntryActionTarget(it, generation) }
            return AndroidVaultFrame(state) { id, command ->
                val target = targets[id]
                if (target == null) false else dispatchFrameCommand(target, generation, command)
            }
        }
    }

    /**
     * One card command from a frame that may already be stale.
     *
     * The frame is untrusted: a queued command can outlive the session that produced it, so every one
     * re-resolves its target and re-checks the session generation inside `MutationLock` before touching
     * the vault. Which cards are revealed, when they are concealed again, what they show and which
     * commands they offer are the shared rules the desktop and the iPhone use.
     */
    private fun dispatchFrameCommand(
        target: EntryActionTarget, generation: Long, command: AndroidCardCommand
    ): Boolean {
        synchronized(VaultSession.MutationLock) {
            if (!VaultSession.isCurrent(generation) || encryptionKey == null || VaultSession.getKey() !== encryptionKey)
                return false
            val entry = target.resolve(entries, generation) ?: return false
            val position = presentation.indexOf(entry)
            if (position < 0) return false
            if (command !in CONCEALED_COMMANDS && !entry.areDetailsVisible()) return false
            openTarget = target
            // Obtain current token text from the live entry, never from a potentially stale frame.
            when (command) {
                AndroidCardCommand.TOGGLE_REVEAL -> {
                    if (!toggleReveal(entry)) return false
                }
                AndroidCardCommand.EDIT -> {
                    val opened = when {
                        entry.isEmail() -> openEmailEditor(target, entry)
                        com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput.supportsAny(entry) ->
                            openPasswordEditor(target, entry)
                        else -> openSharedEditor(target, entry)
                    }
                    if (!opened) return false
                }
                AndroidCardCommand.COPY -> {
                    if (entry.isTimeBased()) entry.updateOTP(false)
                    if ((entry.isTimeBased() || entry.isCounterBased()) && !entry.hasCopyableToken() &&
                        !(entry.getType() == Entry.OTPType.MOTP && entry.getPin().isEmpty())) return false
                    if (!establishPinIfNeeded(position)) copyHandler(position, settings.isMinimizeAppOnCopyEnabled())
                }
                AndroidCardCommand.COPY_ACCOUNT -> {
                    if (!copyAccountValue(entry, settings.isMinimizeAppOnCopyEnabled())) return false
                }
                AndroidCardCommand.COPY_PASSWORD -> {
                    if (!copyPasswordValue(position, entry, settings.isMinimizeAppOnCopyEnabled())) return false
                }
                AndroidCardCommand.NEXT_COUNTER -> {
                    if (!entry.isCounterBased()) return false
                    advanceCounter(entry)
                }
                AndroidCardCommand.EDIT_COUNTER -> {
                    if (!entry.isCounterBased()) return false
                    setCounter(position)
                }
                AndroidCardCommand.ENTER_PIN -> {
                    if (entry.getType() != Entry.OTPType.MOTP) return false
                    establishPIN(position)
                }
                AndroidCardCommand.DELETE -> {
                    removeItem(position)
                }
                AndroidCardCommand.EMAIL_DETAILS -> {
                    if (!openEmailDetailsDialog(target, entry)) return false
                }
                AndroidCardCommand.MOVE_UP, AndroidCardCommand.MOVE_DOWN -> {
                    // The gate, the identity and the refusal are `EntryMovePolicy`'s: this branch
                    // may not pre-screen the press, or Android would refuse moves the desktop and
                    // the iPhone accept, which is the divergence this whole arrangement removes.
                    val to = position + if (command == AndroidCardCommand.MOVE_UP) -1 else 1
                    return onItemMove(position, to)
                }
                // The frame carries a tap only when the shared projection makes it exist
                // (VaultCardTapProjection/DV-05). The stored mode is read here, inside the
                // generation guard, because it also names Android's own two modes (DV-16).
                AndroidCardCommand.SINGLE_TAP ->
                    if (!performCardTap(position, entry, settings.getTapSingle())) return false
                AndroidCardCommand.DOUBLE_TAP ->
                    if (!performCardTap(position, entry, settings.getTapDouble())) return false
            }
            return true
        }
    }

    fun getEntries(): ArrayList<Entry> = entries.getEntries()

    fun hasIssuer(issuer: String?): Boolean = entries.hasIssuer(issuer)

    fun saveAndRefresh(auto_backup: Boolean) {
        entriesChanged()
        saveEntries(auto_backup)
    }

    /**
     * Takes ownership of [e], adds it (showing a toast on duplicate) and saves the database.
     * Destroys [e] if rejected or if saving fails.
     */
    override fun addEntry(e: Entry) {
        val added = try {
            if (encryptionKey == null || VaultSession.getKey() !== encryptionKey)
                throw IllegalStateException("Vault locked")
            e.validate()
            if (entries.getEntries().size >= InputPolicy.MAX_ENTRIES)
                throw IllegalArgumentException("Too many entries")
            NewEntries.show(listOf(e))
            entries.addEntry(e)
        } catch (error: RuntimeException) {
            e.destroy()
            throw error
        }
        if (added) {
            saveAndRefresh(settings.getAutoBackupEncryptedPasswordsEnabled())
            (context as? MainActivity)?.showEntryCategory(e)
        } else {
            e.destroy()
            showFeedback(R.string.toast_entry_exists)
        }
    }

    /**
     * Replaces [existing] with [replacement], preserving the vault order and list id, and saves.
     * The replacement is validated and checked for duplicates (excluding the entry being replaced).
     * On any failure the replacement is destroyed and the vault is left unchanged.
     */
    override fun replaceEntry(existing: Entry, replacement: Entry): Boolean =
        replaceEntry(existing, replacement, preserveMissingPin = true)

    private fun replaceEntry(existing: Entry, replacement: Entry, preserveMissingPin: Boolean): Boolean {
        synchronized(VaultSession.MutationLock) {
            val key = encryptionKey
            if (key == null || VaultSession.getKey() !== key) {
                replacement.destroy()
                return false
            }
            if (!existing.areDetailsVisible()) {
                replacement.destroy()
                return false
            }
            val existingIndex = entries.indexOf(existing)
            if (existingIndex < 0) {
                replacement.destroy()
                return false
            }
            try {
                replacement.validate()
            } catch (_: RuntimeException) {
                replacement.destroy()
                return false
            }
            val proposed = entries.getEntries()
            if (proposed.indices.any { it != existingIndex && proposed[it] == replacement }) {
                replacement.destroy()
                return false
            }
            // Preserve the metadata and reveal state the form does not edit, like the desktop does.
            replacement.preserveExtensionFieldsFrom(existing)
            replacement.setDetailsVisible(existing.areDetailsVisible())
            replacement.setLastUsed(existing.getLastUsed())
            replacement.setUsedFrequency(existing.getUsedFrequency())
            if (preserveMissingPin && replacement.getType() == Entry.OTPType.MOTP && replacement.getPin().isEmpty()
                && existing.getPin().isNotEmpty()) {
                replacement.setPin(existing.getPin())
            }
            proposed[existingIndex] = replacement
            val result = persistence.save(proposed, key, settings.getAutoBackupEncryptedPasswordsEnabled(),
                backupFeedbackCallback())
            if (result !is VaultWriteResult.Saved) {
                replacement.destroy()
                if (result is VaultWriteResult.RecoveryRequired) loadEntries()
                return false
            }
            val old = entries.getEntry(existingIndex)
            if (!entries.replaceEntry(existingIndex, replacement)) {
                replacement.destroy()
                loadEntries()
                return false
            }
            old.destroy()
            entriesChanged()
            return true
        }
    }

    /** Native adoption fact used by synchronous import cleanup; not a reveal/operation lease. */
    internal fun retainsEntry(entry: Entry): Boolean = synchronized(VaultSession.MutationLock) {
        entries.getEntries().any { it === entry }
    }

    internal data class BatchImportResult(val added: Int, val skipped: Int)

    /**
     * Consumes [incoming], skips identical entries, and commits the whole batch in one vault write.
     * Returns null on failure; no partial batch is inserted into the in-memory list.
     */
    internal fun importEntries(incoming: ArrayList<Entry>, publishCategory: Boolean = true): BatchImportResult? {
        val retained = Collections.newSetFromMap(IdentityHashMap<Entry, Boolean>())
        try {
            synchronized(VaultSession.MutationLock) {
                val proposed = entries.getEntries()
                retained.addAll(proposed) // Never destroy an entry already owned by the adapter.
                val key = encryptionKey
                if (key == null || VaultSession.getKey() !== key) return null
                // New entries arrive concealed in the document format; see [NewEntries].
                NewEntries.show(incoming)
                val seen = Collections.newSetFromMap(IdentityHashMap<Entry, Boolean>())
                val distinct = HashSet(proposed)
                val accepted = ArrayList<Entry>()
                var skipped = 0
                for (entry in incoming) {
                    if (!seen.add(entry)) throw IllegalArgumentException("Repeated entry instance")
                    entry.validate()
                    if (!distinct.add(entry)) {
                        skipped++
                    } else {
                        if (proposed.size >= InputPolicy.MAX_ENTRIES) return null
                        proposed.add(entry)
                        accepted.add(entry)
                    }
                }
                if (accepted.isEmpty()) return BatchImportResult(0, skipped)
                val now = System.currentTimeMillis()
                accepted.forEach { EntryUsage.markImported(it, now) }
                val write = persistence.save(proposed, key, settings.getAutoBackupEncryptedPasswordsEnabled(),
                    backupFeedbackCallback())
                if (write !is VaultWriteResult.Saved) {
                    if (write is VaultWriteResult.RecoveryRequired) loadEntries()
                    return null
                }
                if (!entries.addDistinctEntries(accepted)) {
                    // The committed vault is authoritative if the in-memory list unexpectedly changed.
                    return if (loadEntries()) BatchImportResult(accepted.size, skipped) else null
                }
                retained.addAll(accepted)
                        entriesChanged()
                if (publishCategory) (context as? MainActivity)?.showEntryCategory(accepted.first())
                return BatchImportResult(accepted.size, skipped)
            }
        } finally {
            incoming.forEach { if (!retained.contains(it)) it.destroy() }
        }
    }

    private fun validDisplayedPosition(pos: Int): Boolean = pos >= 0 && pos < presentation.size()

    /** Re-sorts and re-filters the displayed list and notifies the view. */
    private fun entriesChanged() {
        clearFilter()
        presentation.refresh()
        notifyDataSetChanged()
    }

    /** Saves the database and, if enabled, writes an encrypted automatic backup. */
    fun saveEntries(auto_backup: Boolean) {
        synchronized(VaultSession.MutationLock) {
            val result = persistence.save(entries.getEntries(), encryptionKey, auto_backup,
                backupFeedbackCallback())
            if (result !is VaultWriteResult.Saved) {
                // Revert unsaved UI mutations; never export them as a successful backup.
                loadEntries()
                showFeedback(R.string.backup_toast_import_save_failed)
            }
        }
    }

    /** Retries a previously committed change whose automatic backup did not finish. */
    fun retryPendingAutomaticBackup() {
        persistence.retryPending(encryptionKey,
            backupFeedbackCallback())
    }

    /** Capture identity when work starts, not when a delayed backup result is delivered. */
    private fun backupFeedbackCallback(): UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult> {
        val generation = VaultSession.generation()
        val ownerKey = encryptionKey
        val app = context.getApplicationContext()
        return UiBasedBackgroundTask.OutcomeCallback { outcome ->
            val notice = com.fairuniversal.offlineotp.ui.AndroidBackupFeedback.completion(app, outcome, showSuccess = true)
            if (notice != null) {
                val foreground = VaultSession.isCurrent(generation) && VaultSession.getKey() === ownerKey &&
                    (context as? MainActivity)?.showVaultFeedback(notice.message, generation) == true
                if (!foreground) {
                    // A closed/stale window must not absorb a backup outcome. Only generic backup
                    // wording crosses this OS-notification boundary, never an entry or a secret.
                    val success = notice.success
                    com.fairuniversal.offlineotp.Utilities.NotificationHelper.notify(app,
                        if (success) Constants.NotificationChannel.BACKUP_SUCCESS else Constants.NotificationChannel.BACKUP_FAILED,
                        if (success) R.string.backup_receiver_title_backup_success else R.string.backup_receiver_title_backup_failed,
                        notice.message)
                }
            }
        }
    }

    /** Foreground notices may only be published by the adapter that still owns the live key. */
    private fun showFeedback(message: Int) = showFeedback(context.getString(message))

    private fun showFeedback(message: String) {
        if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return
        (context as? MainActivity)?.showVaultFeedback(message, VaultSession.generation())
    }

    private fun copyWithFeedback(value: String) {
        Tools.copyToClipboard(context, value)
        showFeedback(R.string.toast_copied_to_clipboard)
    }

    /** Every clipboard path records use durably before publishing the selected value. */
    private fun publishCopyValue(entry: Entry, value: String, dropToBackground: Boolean): Boolean {
        if (value.isEmpty()) return false
        if (!recordCopyUse(entry)) {
            showFeedback(context.getString(R.string.toast_copy_not_saved))
            return false
        }
        copyWithFeedback(value)
        if (dropToBackground) (context as? MainActivity)?.moveTaskToBack(true)
        return true
    }

    private fun copyAccountValue(entry: Entry, dropToBackground: Boolean): Boolean =
        publishCopyValue(entry, entry.accountToCopy(), dropToBackground)

    @Suppress("UNUSED_PARAMETER")
    private fun copyPasswordValue(position: Int, entry: Entry, dropToBackground: Boolean): Boolean {
        val choices = entry.passwordChoicesToCopy()
        when (PasswordCopyPresentation.route(choices.size,
            choices.firstOrNull()?.let { first -> choices.all { it.second == first.second } } ?: false)) {
            PasswordCopyRoute.UNAVAILABLE -> return false
            PasswordCopyRoute.COPY_FIRST -> return publishCopyValue(entry, choices.first().second, dropToBackground)
            PasswordCopyRoute.CHOOSE -> Unit
        }

        // The chooser receives names and an index only. Re-read the selected value after the user
        // chooses, and verify the available field names have not changed under the same identity.
        val labels = choices.map { it.first }
        val target = EntryActionTarget(entry, VaultSession.generation())
        return showFieldChooserDialog(operations.chooseFieldToCopy, labels) { index ->
            if (index in labels.indices) withTarget(target, Consumer { actual ->
                val currentChoices = actual.passwordChoicesToCopy()
                if (currentChoices.map { it.first } != labels) return@Consumer
                val value = currentChoices.getOrNull(index)?.second ?: return@Consumer
                publishCopyValue(actual, value, dropToBackground)
            })
        }
    }

    /** Tracks one shared field chooser so lock/replacement revokes every delayed selection. */
    private fun showFieldChooserDialog(title: String, fields: List<String>, onSelect: (Int) -> Unit): Boolean {
        if (fields.isEmpty()) return false
        val activity = context as? Activity ?: return false
        activeCopyChooserDialog?.dismiss()
        activeCopyChooserDialog = null

        val options = fields.toList()
        val pending = object { var host: ComposeDialogHost? = null; var resolved = false }
        val closeHost = {
            val host = pending.host
            if (activeCopyChooserDialog === host) activeCopyChooserDialog = null
            host?.dismiss()
            Unit
        }
        val host = EntryCopyComposeView(
            activity = activity,
            title = title,
            cancelLabel = context.getString(R.string.button_cancel),
            fields = options,
            onSelect = { index ->
                if (!pending.resolved && activeCopyChooserDialog === pending.host && index in options.indices) {
                    pending.resolved = true
                    closeHost()
                    onSelect(index)
                }
            },
            onDismiss = {
                pending.resolved = true
                closeHost()
            }
        )
        pending.host = host
        activeCopyChooserDialog = host
        host.show()
        return true
    }

    private fun dismissTransientUi() {
        composeEditorView?.clearEntryEditor()
        composeEditTarget = null
        dialogs.dismissAll()
        activeQrDialog?.dismiss()
        activeQrDialog = null
        activeCopyChooserDialog?.dismiss()
        activeCopyChooserDialog = null
        activePasswordDialog?.dismiss()
        activePasswordDialog = null
        activeEmailDialog?.dismiss()
        activeEmailDialog = null
    }

    /** Clears secrets held by adapters/views and invalidates outstanding filters/timers. */
    fun lockEntries() {
        encryptionKey = null
        revealClock.clear()
        dismissTransientUi()
        for (entry in entries.getEntries()) entry.destroy()
        entries.updateEntries(ArrayList(), false)
        presentation.clear()
        filter = null
        notifyDataSetChanged()
    }

    fun loadEntries(): Boolean {
        synchronized(VaultSession.MutationLock) {
            if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) {
                lockEntries()
                return false
            }
            val result = persistence.load(encryptionKey)
            if (result !is VaultReadResult.Loaded) {
                lockEntries()
                return false
            }
            dismissTransientUi()
            revealClock.clear()
            for (entry in entries.getEntries()) entry.destroy()
            entries.updateEntries(ArrayList(), false)
            entries.updateEntries(result.takeEntries(), true)
            clearFilter()
            entriesChanged()
            return true
        }
    }

    /** Rebuild after entry changes without discarding the current search/category selection. */
    fun refreshSearch() {
        clearFilter()
        presentation.refresh()
        notifyDataSetChanged()
    }

    /**
     * The category both the shared bar and the projection are showing, or null while the projection shows
     * every category: the presentation keeps "all" as the absence of a category, and the shared bar has no
     * chip for it, so the caller decides what an unset selection means.
     */
    fun currentCategory(): EntryListPresentation.Category? = presentation.selection().category

    /**
     * Selects a category tab, or clears the selection with null so the projection shows everything — the
     * state the desktop and iOS clients start in, where no chip is selected. Persisting a tab that was
     * never chosen is what made a restored Android session show one category while it had shown all.
     */
    fun setCategory(category: EntryListPresentation.Category?) {
        clearFilter()
        presentation.setCategory(category)
        presentation.refresh()
        notifyDataSetChanged()
    }

    fun isEntryRevealed(entry: Entry): Boolean {
        synchronized(VaultSession.MutationLock) {
            return encryptionKey != null && VaultSession.getKey() === encryptionKey &&
                entries.getEntries().any { it === entry } && entry.areDetailsVisible()
        }
    }

    fun canExportPasswordArchive(entry: Entry, generation: Long): Boolean {
        synchronized(VaultSession.MutationLock) {
            return VaultSession.isCurrent(generation) && encryptionKey != null && VaultSession.getKey() === encryptionKey &&
                entries.getEntries().any { it === entry } && entry.areDetailsVisible() && entry.isPasswordArchive()
        }
    }

    private fun archiveDigest(entry: Entry): String {
        val bytes = entry.exportPasswordArchive()
        return try { java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) } }
        finally { bytes.fill(0) }
    }

    fun passwordArchiveDigest(entry: Entry, generation: Long): String? {
        synchronized(VaultSession.MutationLock) {
            return if (canExportPasswordArchive(entry, generation)) archiveDigest(entry) else null
        }
    }

    fun findPasswordArchive(name: String, digest: String): Entry? {
        synchronized(VaultSession.MutationLock) {
            val generation = VaultSession.generation()
            return entries.getEntries().firstOrNull { it.getLabel() == name &&
                canExportPasswordArchive(it, generation) && archiveDigest(it) == digest }
        }
    }

    /** Copies an archive only if the same entry and session are still authorized. */
    fun passwordArchiveForExport(entry: Entry, generation: Long): ByteArray? {
        synchronized(VaultSession.MutationLock) {
            if (!canExportPasswordArchive(entry, generation)) return null
            return entry.exportPasswordArchive()
        }
    }

    /** Searches asynchronously, or restores the category projection when no non-whitespace query exists. */
    fun setSearchQuery(query: String) {
        presentation.setSearch(query, settings.getSearchValues())
        if (query.isBlank()) {
            clearFilter()
            presentation.refresh()
            notifyDataSetChanged()
        } else {
            getFilter().filter(query)
        }
    }

    /** Refreshes all time-based tokens; the view is only notified when something changed. */
    fun updateTimeBasedTokens() {
        var change = false

        for (e in entries.getEntries()) {
            if (e.isTimeBased()) {
                val cardVisible = e.areDetailsVisible()

                val item_changed = e.updateOTP(false)
                var color_changed = false

                // Check color change only if highlighting token feature is enabled and the entry is visible
                if (settings.isHighlightTokenOptionEnabled())
                    color_changed = cardVisible && e.hasColorChanged()

                change = change || item_changed || color_changed ||
                        (cardVisible && (e.hasNonDefaultTokenStep() || settings.isShowIndividualTimeoutsEnabled()))
            }
        }

        if (change)
            notifyDataSetChanged()
    }

    /** Performs one configured tap; a mOTP entry without a PIN asks for it instead. */
    private fun performCardTap(position: Int, entry: Entry, tap: PortableTapMode): Boolean {
        if (tap == PortableTapMode.NOTHING) return true
        if (tap == PortableTapMode.REVEAL) return toggleReveal(entry)
        if (!entry.areDetailsVisible()) return false
        if (establishPinIfNeeded(position)) return true
        when (tap) {
            PortableTapMode.COPY -> copyHandler(position, false)
            PortableTapMode.COPY_BACKGROUND -> copyHandler(position, true)
            PortableTapMode.SEND_KEYSTROKES -> sendKeystrokes(entry)
            PortableTapMode.NOTHING, PortableTapMode.REVEAL -> Unit
        }
        return true
    }

    /**
     * Prompts for the mOTP PIN when missing. Returns true when [position] is invalid or a PIN
     * prompt had to be opened instead of executing the immediate card action.
     */
    private fun establishPinIfNeeded(position: Int): Boolean {
        if (!validDisplayedPosition(position)) return true
        val entry = presentation.get(position)

        if (entry.getType() == Entry.OTPType.MOTP && entry.getPin().isEmpty()) {
            establishPIN(position)
            return true
        }
        return false
    }

    private fun copyHandler(position: Int, dropToBackground: Boolean) {
        if (!validDisplayedPosition(position)) return
        val selected = presentation.get(position)
        val password = if (selected.isPassword()) selected.getPasswordFields().value("password") else ""
        val username = if (selected.isPassword()) selected.getPasswordFields().value("username") else ""
        val note = if (selected.isNote()) selected.getNote() else ""
        val route = CredentialCopyPresentation.route(selected.getType().name,
            password.isNotEmpty(), username.isNotEmpty(), note.isNotEmpty())
        val otp = when (route) {
            CredentialCopyRoute.UNAVAILABLE -> return
            CredentialCopyRoute.EMAIL_CHOOSER -> { chooseEmailPasswordToCopy(position, dropToBackground); return }
            CredentialCopyRoute.SSH_CHOOSER -> { chooseSshKeyToCopy(position, dropToBackground); return }
            CredentialCopyRoute.PASSWORD_CHOOSER -> { choosePasswordFieldToCopy(position, dropToBackground); return }
            CredentialCopyRoute.PASSWORD -> password
            CredentialCopyRoute.USERNAME -> username
            CredentialCopyRoute.NOTE -> note
            CredentialCopyRoute.TOKEN -> selected.getCurrentOTP().orEmpty()
        }
        if (otp.isEmpty()) return
        if (!recordCopyUse(selected)) {
            showFeedback(context.getString(R.string.toast_copy_not_saved))
            return
        }
        copyWithFeedback(otp)
        if (dropToBackground) {
            (context as? MainActivity)?.moveTaskToBack(true)
        }
    }

    /** Persist usage before publishing secrets, matching the desktop copy transaction. */
    private fun recordCopyUse(selected: Entry): Boolean {
        synchronized(VaultSession.MutationLock) {
            val key = encryptionKey ?: return false
            val generation = VaultSession.generation()
            if (VaultSession.getKey() !== key || entries.getEntries().none { it === selected }) return false
            val used = System.currentTimeMillis()
            val candidate = ArrayList<Entry>()
            try {
                entries.getEntries().forEach { entry ->
                    candidate.add(entry.detachedCopy().also { if (entry === selected) EntryUsage.recordUse(it, used) })
                }
                val result = persistence.save(candidate, key, false,
                    backupFeedbackCallback())
                if (result is VaultWriteResult.RecoveryRequired) { lockEntries(); return false }
                if (result !is VaultWriteResult.Saved || !VaultSession.isCurrent(generation) ||
                    VaultSession.getKey() !== key || entries.getEntries().none { it === selected }) return false
                EntryUsage.recordUse(selected, used)
                // Usage no longer reorders anything: the list keeps the order the user gave it.
                notifyEntryChanged(selected)
                return true
            } catch (_: Exception) { return false }
            finally { candidate.forEach { it.destroy() } }
        }
    }

    /** Explicitly choose one field; retain only the typed selector, never SSH material in the callback. */
    private fun chooseSshKeyToCopy(position: Int, dropToBackground: Boolean) {
        showActionDialog(position, BiConsumer { target, entry ->
            val keys = entry.getSshKeys()
            val connection = entry.getSshConnection()
            val choices = SshCopyPolicy.fields(keys.publicKey, keys.privateKey,
                connection?.password.orEmpty())
            if (choices.isEmpty()) return@BiConsumer
            val labels = choices.map { field -> when (field) {
                SshCopyField.PUBLIC_KEY -> context.getString(R.string.ssh_public_key)
                SshCopyField.PRIVATE_KEY -> context.getString(R.string.ssh_private_key)
                SshCopyField.PASSWORD -> context.getString(R.string.ssh_password)
            } }
            showFieldChooserDialog(context.getString(R.string.choose_ssh_key_to_copy), labels) { index ->
                if (index in choices.indices) withTarget(target, Consumer { actual ->
                    if (!actual.isSshKey()) return@Consumer
                    val current = actual.getSshKeys()
                    val value = SshCopyPolicy.value(choices[index], current.publicKey, current.privateKey,
                        actual.getSshConnection()?.password.orEmpty())
                    if (value.isEmpty()) return@Consumer
                    if (!recordCopyUse(actual)) {
                        showFeedback(context.getString(R.string.toast_copy_not_saved))
                        return@Consumer
                    }
                    copyWithFeedback(value)
                    if (dropToBackground) (context as? MainActivity)?.moveTaskToBack(true)
                })
            }
        })
    }

    private fun chooseEmailPasswordToCopy(position: Int, dropToBackground: Boolean) {
        showActionDialog(position, BiConsumer { target, entry ->
            val emailAccount = entry.getEmailAccount()
            val identitySnapshot = emailAccount.identities.map { it.toString() }
            val choices = com.fairuniversal.offlineotp.domain.EmailCopyPolicy.selectors(
                emailAccount.account.optString("password").orEmpty().isNotEmpty(),
                emailAccount.identities.map { it.optString("password").orEmpty().isNotEmpty() })
            val labels = choices.map { selector -> if (selector == -1) operations.incomingPassword
                else if (emailAccount.identities.size == 1) operations.outgoingPassword
                else operations.outgoingPasswordAt(selector + 1) }
            if (choices.isEmpty()) return@BiConsumer
            showFieldChooserDialog(operations.chooseFieldToCopy, labels) { index ->
                if (index in choices.indices) withTarget(target, Consumer { actual ->
                    if (!actual.isEmail()) return@Consumer
                    val currentAccount = actual.getEmailAccount()
                    if (currentAccount.identities.map { it.toString() } != identitySnapshot) return@Consumer
                    val selector = choices[index]
                    val value = if (selector == -1) currentAccount.account.optString("password").orEmpty()
                        else currentAccount.identities.getOrNull(selector)?.optString("password").orEmpty()
                    if (value.isEmpty()) return@Consumer
                    if (!recordCopyUse(actual)) {
                        showFeedback(context.getString(R.string.toast_copy_not_saved))
                        return@Consumer
                    }
                    if (target.resolve(entries, VaultSession.generation()) !== actual ||
                        encryptionKey == null || VaultSession.getKey() !== encryptionKey) return@Consumer
                    copyWithFeedback(value)
                    if (dropToBackground) (context as? MainActivity)?.moveTaskToBack(true)
                })
            }
        })
    }

    private enum class PasswordCopyField { PASSWORD, USERNAME }

    private fun choosePasswordFieldToCopy(position: Int, dropToBackground: Boolean) {
        showActionDialog(position, BiConsumer { target, entry ->
            val fields = entry.getPasswordFields()
            val choices = ArrayList<PasswordCopyField>()
            val labels = ArrayList<String>()
            if (fields.value("password").isNotEmpty()) {
                choices.add(PasswordCopyField.PASSWORD)
                labels.add("Password")
            }
            if (fields.value("username").isNotEmpty()) {
                choices.add(PasswordCopyField.USERNAME)
                labels.add("Username")
            }
            if (choices.isEmpty()) return@BiConsumer
            showFieldChooserDialog(operations.chooseFieldToCopy, labels) { index ->
                if (index in choices.indices) withTarget(target, Consumer { actual ->
                    if (!actual.isPassword()) return@Consumer
                    val currentFields = actual.getPasswordFields()
                    val value = when (choices[index]) {
                        PasswordCopyField.PASSWORD -> currentFields.value("password")
                        PasswordCopyField.USERNAME -> currentFields.value("username")
                    }
                    if (value.isEmpty()) return@Consumer
                    if (!recordCopyUse(actual)) {
                        showFeedback(context.getString(R.string.toast_copy_not_saved))
                        return@Consumer
                    }
                    copyWithFeedback(value)
                    if (dropToBackground) (context as? MainActivity)?.moveTaskToBack(true)
                })
            }
        })
    }

    private fun advanceCounter(entry: Entry) {
        // The one-step advance and its ceiling are shared with the desktop counter action.
        if (!EntryUsage.advanceHotp(entry)) return
        notifyEntryChanged(entry)
        saveEntries(settings.getAutoBackupEncryptedFullEnabled())
    }

    private fun showActionDialog(position: Int, show: BiConsumer<EntryActionTarget, Entry>) {
        synchronized(VaultSession.MutationLock) {
            if (encryptionKey == null || VaultSession.getKey() !== encryptionKey
                    || position < 0 || position >= presentation.size()) return
            val entry = presentation.get(position)
            show.accept(EntryActionTarget(entry, VaultSession.generation()), entry)
        }
    }

    /** Commands from the extracted dialogs re-resolve identity and authority before mutation. */
    private fun withTarget(target: EntryActionTarget, command: Consumer<Entry>) {
        synchronized(VaultSession.MutationLock) {
            if (encryptionKey == null || VaultSession.getKey() !== encryptionKey) return
            val entry = target.resolve(entries, VaultSession.generation())
            if (entry != null && entry.areDetailsVisible()) command.accept(entry)
        }
    }

    private fun notifyEntryChanged(entry: Entry) {
        if (presentation.indexOf(entry) >= 0) notifyDataSetChanged()
    }

    private fun permitsEntryModal(action: String, entry: Entry): Boolean =
        com.fairuniversal.offlineotp.ui.portable.EntryModalPresentation.plan(action,
            entries.indexOf(entry).toLong(), entry.getType().name, entry.areDetailsVisible(), false, false,
            encryptionKey != null && VaultSession.getKey() === encryptionKey, false) != null

    private fun setCounter(position: Int) {
        showActionDialog(position, BiConsumer { target, entry ->
            if (!permitsEntryModal("counter", entry)) return@BiConsumer
            dialogs.counter(entry.getCounter(), java.util.function.LongConsumer { value ->
                withTarget(target, Consumer { actual ->
                    actual.setCounter(value)
                    notifyEntryChanged(actual)
                    saveEntries(settings.getAutoBackupEncryptedFullEnabled())
                })
            })
        })
    }

    /**
     * Swaps two entries within the selected tab, only in the unsorted, unfiltered view.
     *
     * The decision is `EntryMovePolicy` in `:shared-domain` — the same rule the desktop's
     * `DesktopEntryMove` and the iPhone's `VaultStore` run — so this controller does not carry a
     * second opinion about when a row may move, which row a press names or what a refusal is. What
     * stays here is Android's own persistence: swap the live list, publish the reorder, save.
     */
    fun onItemMove(fromPosition: Int, toPosition: Int): Boolean {
        if (!validDisplayedPosition(fromPosition) || !validDisplayedPosition(toPosition)) return false
        val displayed = (0 until presentation.size()).map { presentation.get(it).getListId() }
        val decision = EntryMovePolicy.plan(
            stored = entries.getEntries().map { EntryMoveRow(it.getListId(), it.getType().name) },
            displayed = displayed,
            selection = currentSelection(),
            request = EntryMoveRequest(displayed[fromPosition], toPosition - fromPosition)
        )
        if (decision !is EntryMoveDecision.Swap) return false
        entries.swapEntries(decision.fromSource, decision.toSource)

        presentation.showReorderedEntries()
        notifyDataSetChanged()

        saveEntries(false)
        return true
    }

    /** This host's selection in the shared model, so the move gate is the shared gate. */
    private fun currentSelection(): EntryListSelection {
        val selection = presentation.selection()
        return EntryListSelection(selection.category?.name, selection.query,
            selection.includes.map { it.name })
    }

    fun establishPIN(position: Int) {
        showActionDialog(position, BiConsumer { target, entry ->
            if (!permitsEntryModal("pin", entry)) return@BiConsumer
            dialogs.pin(entry.getPin(), Consumer { value ->
                withTarget(target, Consumer { actual ->
                    actual.setPin(value)
                    actual.updateOTP(true)
                    // Persist the updated mOTP PIN immediately so a reload or failed save cannot lose it.
                    saveEntries(settings.getAutoBackupEncryptedFullEnabled())
                    notifyEntryChanged(actual)
                })
            })
        })
    }

    fun removeItem(position: Int) {
        showActionDialog(position, BiConsumer { target, entry ->
            // Name the entry the way the desktop and iOS prompts do: the label, or the issuer
            // when the label is blank, rather than an empty pair of quotes.
            dialogs.delete(entry.privacyTitle(), Runnable {
                withTarget(target, Consumer { actual ->
                    val index = entries.indexOf(actual)
                    val displayedIndex = presentation.indexOf(actual)
                    if (displayedIndex >= 0) {
                        presentation.removeDisplayed(displayedIndex)
                        notifyDataSetChanged()
                    }
                    entries.removeEntry(index)
                    try {
                        // saveAndRefresh, not a bare save: the removed entry may have carried the
                        // last use of a tag, so the drawer row (and its entry count) would
                        // otherwise stay selectable and filter the list down to nothing.
                        saveAndRefresh(settings.getAutoBackupEncryptedFullEnabled())
                    } finally {
                        actual.destroy()
                    }
                })
            })
        })
    }

    /**
     * Sends the current token as an ACTION_SEND intent of type "text/x-keystrokes", which apps
     * such as KDE Connect can pick up (e.g. to type it on a connected device).
     */
    private fun sendKeystrokes(entry: Entry) {
        val otp = entry.getCurrentOTP()
        if (otp.isNullOrEmpty()) return
        val sendIntent = Intent(Intent.ACTION_SEND)
        sendIntent.setType("text/x-keystrokes")
        sendIntent.putExtra(Intent.EXTRA_TEXT, otp)
        if (sendIntent.resolveActivity(this.context.getPackageManager()) == null) {
            showFeedback(R.string.toast_no_keystroke_receiver)
            return
        }
        try {
            this.context.startActivity(sendIntent)
            // The stamping rule is shared with the desktop copy action, so the counters agree.
            EntryUsage.recordUse(entry, System.currentTimeMillis())
            saveEntries(false)
        } catch (_: ActivityNotFoundException) {
            showFeedback(R.string.toast_no_keystroke_receiver)
        }
    }

    /** Shows the entry as a QR code (if the type can be encoded). */
    private fun showQRCode(pos: Int) {
        if (!validDisplayedPosition(pos) || !presentation.get(pos).hasOtpUri()) return
        val uri: Uri? = Uri.parse(presentation.get(pos).toUriString())
        if (uri != null) {
            val bitmap: Bitmap
            try {
                bitmap = BarcodeEncoder().encodeBitmap(uri.toString(), BarcodeFormat.QR_CODE, 0, 0)
            } catch (ignored: Exception) {
                showFeedback(R.string.toast_qr_failed_to_generate)
                return
            }
            val activity = context as? Activity ?: return
            activeQrDialog?.dismiss()
            var host: QrCodeComposeView? = null
            val closeHost = {
                val h = host
                if (activeQrDialog === h) activeQrDialog = null
                h?.dismiss()
                Unit
            }
            host = QrCodeComposeView(
                activity = activity,
                title = context.getString(R.string.dialog_title_qr_code),
                bitmap = bitmap,
                confirmLabel = context.getString(R.string.button_ok),
                onDismiss = closeHost
            )
        retireActivityPrompts?.invoke()
            activeQrDialog = host
            host.show()
        } else {
            showFeedback(R.string.toast_qr_unsupported)
        }
    }

    override fun getFilter(): Filter {
        var current = filter
        if (current == null) {
            current = EntryFilter()
            filter = current
        }

        return current
    }

    /** Drops the current search filter. */
    fun clearFilter() {
        presentation.invalidateSearch()
        filter = null
    }

    /** Search filter that applies the configured search fields. */
    inner class EntryFilter : Filter() {
        private val epoch: Long = VaultSession.generation()
        private val filterValues: List<Constants.SearchIncludes> = settings.getSearchValues()

        override fun performFiltering(constraint: CharSequence?): FilterResults {
            val filtered = presentation.search(constraint, filterValues)

            val filterResults = FilterResults()
            filterResults.count = filtered.size()
            filterResults.values = filtered

            return filterResults
        }

        override fun publishResults(constraint: CharSequence?, results: FilterResults) {
            if (results.values !is EntryListPresentation.SearchResult) return
            val projection = results.values as EntryListPresentation.SearchResult
            synchronized(VaultSession.MutationLock) {
                if (filter !== this || !VaultSession.isCurrent(epoch) || encryptionKey == null
                        || VaultSession.getKey() !== encryptionKey) {
                    projection.close()
                    return
                }
                if (presentation.publishSearch(projection)) notifyDataSetChanged()
            }
        }
    }

    fun interface Changes {
        fun changed()
    }

    fun notifyDataSetChanged() = changes.changed()

    private companion object {
        /** What a concealed card still answers to; a tap decides by its configured mode. */
        val CONCEALED_COMMANDS = setOf(AndroidCardCommand.TOGGLE_REVEAL, AndroidCardCommand.MOVE_UP,
            AndroidCardCommand.MOVE_DOWN, AndroidCardCommand.SINGLE_TAP, AndroidCardCommand.DOUBLE_TAP)
    }
}
