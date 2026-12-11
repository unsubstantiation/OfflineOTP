package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.AndroidSharedProgressStrings
import com.fairuniversal.offlineotp.ui.AndroidArchiveExportStrings
import com.fairuniversal.offlineotp.ui.AndroidAutoLockStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedCardLayoutStrings
import com.fairuniversal.offlineotp.ui.AndroidStorageLocationStrings
import com.fairuniversal.offlineotp.ui.AndroidPasswordChangeStrings
import com.fairuniversal.offlineotp.ui.host.StorageLocationComposeView
import com.fairuniversal.offlineotp.ui.host.ArchiveExportComposeView
import com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
import com.fairuniversal.offlineotp.ui.host.CardDisplayComposeView
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.EntryDetailsComposeView
import com.fairuniversal.offlineotp.ui.host.MultiChoiceSelectionComposeView
import com.fairuniversal.offlineotp.ui.host.PasswordChangeComposeView
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.AuthenticationOutcome
import com.fairuniversal.offlineotp.Tasks.AuthenticationTask
import com.fairuniversal.offlineotp.Tasks.ChangeCredentialsTask
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.Constants.AuthMethod
import com.fairuniversal.offlineotp.Utilities.Constants.EncryptionType
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyAutoLockSettings
import com.fairuniversal.offlineotp.Utilities.applyCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.setSearchValues

    /**
     * The tracked-prompt scaffold MainActivity repeats per slot: dismisses the slot's previous host,
     * builds its replacement and installs it, handing it [closeHost] (identity-checked clear +
     * dismiss) and [isOwned] (true while the slot still tracks the host). The installed dismiss
     * listener clears the slot on every dismiss path — back, tap-outside or programmatic — so a
     * host dismissed elsewhere is never mistaken for the live one, and [onClose] runs exactly once
     * per dismissal, for dialogs that own something to release beyond the slot.
     */
    internal fun <T : ComposeDialogHost> MainActivity.showTrackedPrompt(
        slotGet: () -> T?,
        slotSet: (T?) -> Unit,
        onClose: (() -> Unit)? = null,
        build: (closeHost: () -> Unit, isOwned: () -> Boolean) -> T
    ) {
        slotGet()?.dismiss()
        var host: T? = null
        val closeHost = {
            val h = host
            if (slotGet() === h) slotSet(null)
            h?.dismiss()
            Unit
        }
        val isOwned = { slotGet() === host }
        val created = build(closeHost, isOwned)
        host = created
        slotSet(created)
        created.show()
        created.setOnDismissListener {
            if (slotGet() === created) slotSet(null)
            onClose?.invoke()
        }
    }


    internal fun MainActivity.openStorageLocationDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        showTrackedPrompt({ storagePrompt }, { storagePrompt = it }) { closeHost, _ ->
            StorageLocationComposeView(
            activity = this,
            directory = getFilesDir().absolutePath,
            filenames = listOf(Constants.FILENAME_ENCRYPTED_KEY, Constants.FILENAME_DATABASE,
                Constants.FILENAME_DATABASE_BACKUP),
            title = getString(R.string.settings_title_storage_location),
            onDismiss = closeHost,
            strings = AndroidStorageLocationStrings.of(this)
            )
        }
    }


    /** Independent of browser CSV availability: mixed revealed selections can export archives. */
    internal fun MainActivity.openArchiveExportDialog() {
        val current = adapter ?: return
        val generation = VaultSession.generation()
        if (VaultSession.getKey() == null || isFinishing()) return
        val archives = current.getEntries().filter { it.isPasswordArchive() && current.isEntryRevealed(it) }
        if (archives.isEmpty()) {
            showVaultFeedback(R.string.password_export_failed, generation)
            return
        }
        showTrackedPrompt({ passwordExportPrompt }, { passwordExportPrompt = it }) { closeHost, _ ->
            ArchiveExportComposeView(this,
            labels = archives.map { it.getLabel().ifBlank { "passwords.bin" } },
            strings = AndroidArchiveExportStrings.of(this),
            onSelect = { index ->
                closeHost()
                if (VaultSession.isCurrent(generation) && VaultSession.getKey() != null && !isFinishing()) {
                    archives.getOrNull(index)?.let { archive ->
                        if (current.isEntryRevealed(archive)) requestPasswordArchiveExport(archive)
                    }
                }
            }, onDismiss = closeHost)
        }
    }


    internal fun MainActivity.openCardDisplayDialog(failed: Boolean = false) {
        if (VaultSession.getKey() == null || isFinishing()) return
        val generation = VaultSession.generation()
        showTrackedPrompt({ cardDisplayPrompt }, { cardDisplayPrompt = it }) { closeHost, _ ->
            CardDisplayComposeView(
            activity = this,
            current = settings!!.currentCardDisplaySelection(this),
            failed = failed,
            onSave = { selection ->
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) {
                    closeHost()
                } else if (!settings!!.applyCardDisplaySelection(this, selection)) {
                    closeHost()
                    openCardDisplayDialog(failed = true)
                } else {
                    recreateActivity = false
                    closeHost()
                    renderTokenTick()
                    adapter?.notifyDataSetChanged()
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedCardLayoutStrings.of(this)
            )
        }
    }


    /**
     * Flip the stored "hide issuer" preference from the tools row that names it, the same key the
     * settings page's switch writes and the same one this activity already listens to. The cards are
     * republished so the new value is visible immediately, as the card-layout dialog does.
     */
    internal fun MainActivity.toggleHideIssuer() {
        val store = settings ?: return
        if (isFinishing() || VaultSession.getKey() == null) return
        store.setBoolean(R.string.settings_key_hide_issuer, !store.isHideIssuerEnabled())
        publishComposeVault()
    }


    internal fun MainActivity.openSearchFieldsDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        val generation = VaultSession.generation()
        val options = Constants.SearchIncludes.values().toList()
        val arrayLabels = resources.getStringArray(R.array.settings_entries_search_includes)
        val labels = if (arrayLabels.size >= options.size) {
            options.indices.map { arrayLabels[it] }
        } else {
            listOf(
                getString(R.string.label_label),
                getString(R.string.label_issuer),
                getString(R.string.label_tags)
            )
        }
        val active = settings!!.getSearchValues().toSet()
        val initialSelected = options.indices.filter { options[it] in active }.toSet()
            .ifEmpty { setOf(0) }
        showTrackedPrompt({ searchFieldsPrompt }, { searchFieldsPrompt = it }) { closeHost, _ ->
            MultiChoiceSelectionComposeView(
            activity = this,
            title = getString(R.string.menu_main_search_fields),
            message = getString(R.string.settings_desc_search_includes),
            items = labels,
            confirmLabel = getString(R.string.button_ok),
            dismissLabel = getString(R.string.button_cancel),
            initialSelected = initialSelected,
            onConfirm = { indices ->
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) {
                    closeHost()
                } else {
                    val chosen = indices.sorted().mapNotNull { options.getOrNull(it) }
                    if (chosen.isNotEmpty() && settings!!.setSearchValues(this, chosen)) {
                        closeHost()
                        adapter?.clearFilter()
                        setFilterString(currentFilterText())
                    }
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedProgressStrings.of(this)
            )
        }
    }


    internal fun MainActivity.openAutoLockDialog(failed: Boolean = false) {
        if (VaultSession.getKey() == null || isFinishing()) return
        if (settings!!.getAuthMethod() == AuthMethod.NONE) return
        val generation = VaultSession.generation()
        showTrackedPrompt({ autoLockPrompt }, { autoLockPrompt = it }) { closeHost, _ ->
            AutoLockComposeView(
            activity = this,
            currentSeconds = settings!!.currentAutoLockSeconds(),
            relockOnBackground = settings!!.getRelockOnBackground(),
            failed = failed,
            strings = AndroidAutoLockStrings.of(this),
            onSave = { seconds, relockOnBackground ->
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) {
                    closeHost()
                } else if (!settings!!.applyAutoLockSettings(this, seconds, relockOnBackground)) {
                    closeHost()
                    openAutoLockDialog(failed = true)
                } else {
                    closeHost()
                    restartInactivityTimer()
                }
            },
            onDismiss = closeHost
            )
        }
    }


    internal fun MainActivity.cancelActivePasswordChangeTask() {
        val running = activePasswordChangeTask
        activePasswordChangeTask = null
        if (running != null) {
            running.setOutcomeCallback(null)
            running.cancel()
        }
    }


    internal fun MainActivity.openPasswordChangeDialog() {
        val currentSettings = settings ?: return
        if (VaultSession.getKey() == null || isFinishing()) return
        if (currentSettings.getEncryption() != EncryptionType.PASSWORD ||
            currentSettings.getAuthMethod() != AuthMethod.PASSWORD) return
        if ((passwordChangePrompt as? PasswordChangeComposeView)?.busy == true) return
        cancelActivePasswordChangeTask()
        passwordChangePrompt?.dismiss()
        var host: PasswordChangeComposeView? = null
        val closeHost = {
            val h = host
            if (h?.busy != true) {
                cancelActivePasswordChangeTask()
                if (passwordChangePrompt === h) passwordChangePrompt = null
                h?.dismiss()
            }
            Unit
        }
        host = PasswordChangeComposeView(
            activity = this,
            maxFieldChars = InputPolicy.MAX_TEXT_CHARS,
            requiresUnlock = false,
            strings = AndroidPasswordChangeStrings.of(this),
            onSubmit = { current, next, confirmation ->
                val dialog = host
                val activeKey = VaultSession.getKey()
                val generation = VaultSession.generation()
                if (dialog == null || passwordChangePrompt !== dialog || activeKey == null || isFinishing() ||
                    currentSettings.getEncryption() != EncryptionType.PASSWORD ||
                    currentSettings.getAuthMethod() != AuthMethod.PASSWORD) {
                    closeHost()
                } else if (current.isEmpty() || next.isEmpty() || next == current || next != confirmation ||
                    current.length > InputPolicy.MAX_TEXT_CHARS || next.length > InputPolicy.MAX_TEXT_CHARS ||
                    com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(current) ||
                    com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(next)) {
                    dialog.updateState(busy = false, invalid = true, errorText = null, resetFields = true)
                } else {
                    var existingAuth = currentSettings.getAuthCredentials()
                    var isUpgrade = false
                    if (existingAuth.isEmpty()) {
                        existingAuth = currentSettings.getOldCredentials(AuthMethod.PASSWORD)
                        isUpgrade = true
                    }
                    if (existingAuth.isEmpty()) {
                        dialog.updateState(
                            busy = false,
                            invalid = false,
                            errorText = getString(R.string.auth_toast_password_missing),
                            resetFields = true
                        )
                    } else {
                        dialog.updateState(busy = true, invalid = false, errorText = null, result = null)
                        cancelActivePasswordChangeTask()
                        val verifyTask = AuthenticationTask(this, isUpgrade, existingAuth, current)
                        activePasswordChangeTask = verifyTask
                        verifyTask.setOutcomeCallback { verifyOutcome ->
                            if (activePasswordChangeTask !== verifyTask) {
                                verifyTask.disposeOutcome(verifyOutcome)
                                return@setOutcomeCallback
                            }
                            activePasswordChangeTask = null
                            if (verifyOutcome !is TaskOutcome.Value) {
                                verifyTask.disposeOutcome(verifyOutcome)
                                if (passwordChangePrompt === dialog && !isFinishing()) {
                                    dialog.updateState(
                                        busy = false,
                                        invalid = false,
                                        errorText = getString(R.string.settings_toast_encryption_change_failed),
                                        resetFields = true
                                    )
                                }
                                return@setOutcomeCallback
                            }
                            val authResult = verifyOutcome.value
                            if (authResult !is AuthenticationOutcome.Verified) {
                                if (passwordChangePrompt === dialog && !isFinishing()) {
                                    dialog.updateState(
                                        busy = false,
                                        invalid = false,
                                        errorText = getString(R.string.settings_toast_biometric_wrong_password),
                                        resetFields = true
                                    )
                                }
                                return@setOutcomeCallback
                            }
                            try {
                                if (passwordChangePrompt !== dialog || isFinishing() ||
                                    !VaultSession.isCurrent(generation) || VaultSession.getKey() !== activeKey) {
                                    closeHost()
                                    return@setOutcomeCallback
                                }
                                val rekeyTask = ChangeCredentialsTask(
                                    this,
                                    EncryptionType.PASSWORD,
                                    activeKey,
                                    AuthMethod.PASSWORD,
                                    next
                                )
                                activePasswordChangeTask = rekeyTask
                                rekeyTask.setOutcomeCallback { rekeyOutcome ->
                                    if (activePasswordChangeTask !== rekeyTask) {
                                        rekeyTask.disposeOutcome(rekeyOutcome)
                                        return@setOutcomeCallback
                                    }
                                    activePasswordChangeTask = null
                                    val changed = (rekeyOutcome as? TaskOutcome.Value)?.value
                                    val nextKey = changed?.newEncryptionKey
                                    if (changed != null && changed.success && nextKey != null) {
                                        val activated = synchronized(VaultSession.MutationLock) {
                                            if (VaultSession.isCurrent(generation) &&
                                                VaultSession.activate(nextKey, generation) is SessionCommandResult.Applied) {
                                                adapter?.encryptionKey = nextKey
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        if (activated) {
                                            publishComposeVault()
                                            if (passwordChangePrompt === dialog && !isFinishing()) {
                                                dialog.updateState(
                                                    busy = false,
                                                    invalid = false,
                                                    errorText = null,
                                                    result = getString(R.string.settings_toast_encryption_change_success)
                                                )
                                            }
                                        } else {
                                            VaultSession.lock()
                                        }
                                    } else {
                                        rekeyTask.disposeOutcome(rekeyOutcome)
                                        if (passwordChangePrompt === dialog && !isFinishing()) {
                                            dialog.updateState(
                                                busy = false,
                                                invalid = false,
                                                errorText = getString(R.string.settings_toast_encryption_change_failed),
                                                resetFields = true
                                            )
                                        }
                                    }
                                }
                                rekeyTask.execute()
                            } finally {
                                authResult.close()
                            }
                        }
                        verifyTask.execute()
                    }
                }
            },
            onDismiss = closeHost
        )
        passwordChangePrompt = host
        host.show()
    }


    internal fun MainActivity.showUsedTokensDialog() {
        showTrackedPrompt({ usedTokensPrompt }, { usedTokensPrompt = it },
            onClose = { settings!!.setUsedTokensDialogShown(true) }) { closeHost, _ ->
            EntryDetailsComposeView(
            activity = this,
            title = getString(R.string.dialog_title_used_tokens),
            body = getString(R.string.dialog_msg_used_tokens),
            confirmLabel = getString(R.string.button_ok),
            onDismiss = closeHost
            )
        }
    }

