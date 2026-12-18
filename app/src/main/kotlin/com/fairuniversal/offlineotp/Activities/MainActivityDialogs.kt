package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.AndroidSharedProgressStrings
import com.fairuniversal.offlineotp.ui.portable.VaultModalKind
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
import com.fairuniversal.offlineotp.ui.host.PasswordChangeComposeView
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.AuthenticationOutcome
import com.fairuniversal.offlineotp.Tasks.AuthenticationTask
import com.fairuniversal.offlineotp.Tasks.ChangeCredentialsTask
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.Constants.AuthMethod
import com.fairuniversal.offlineotp.Utilities.Constants.EncryptionType
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.VaultSession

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


    /**
     * The native half of the shared modal policy: which slot a catalogue kind belongs to here.
     *
     * [com.fairuniversal.offlineotp.ui.portable.VaultModalNavigation] decides *when* a form is
     * retired; this says *what* on Android carries it. The editor families belong to the vault
     * controller, so they are forwarded to it instead of being dismissed twice.
     */
    internal fun MainActivity.dismissModal(kind: VaultModalKind) {
        when (kind) {
            VaultModalKind.AUTO_LOCK ->
                dismissSlot({ autoLockPrompt }, { autoLockPrompt = it })
            VaultModalKind.LAYOUT ->
                dismissSlot({ cardDisplayPrompt }, { cardDisplayPrompt = it })
            VaultModalKind.SEARCH ->
                dismissSlot({ searchFieldsPrompt }, { searchFieldsPrompt = it })
            VaultModalKind.APPEARANCE ->
                dismissSlot({ appearancePrompt }, { appearancePrompt = it })
            VaultModalKind.LANGUAGE ->
                dismissSlot({ languagePrompt }, { languagePrompt = it })
            VaultModalKind.STORAGE ->
                dismissSlot({ storagePrompt }, { storagePrompt = it })
            VaultModalKind.BACKUP ->
                dismissSlot({ automaticBackupPrompt }, { automaticBackupPrompt = it })
            // Workers and the hardware page are not ephemeral forms on either host: the desktop
            // says the same, and transfer/hardware admission has its own owner.
            VaultModalKind.TRANSFER,
            VaultModalKind.HARDWARE -> Unit
            else -> adapter?.dismissModal(kind)
        }
    }

    /**
     * The Activity's settings prompts, retired when the vault raises an overlay of its own.
     *
     * Transfer and teardown slots are deliberately not part of it: a pending export and a running
     * password change are not ephemeral settings forms on either host, so neither is dropped just
     * because an entry editor opened.
     */
    internal fun MainActivity.retireSettingsPrompts() {
        dismissModal(VaultModalKind.AUTO_LOCK)
        dismissModal(VaultModalKind.LAYOUT)
        dismissModal(VaultModalKind.SEARCH)
        dismissModal(VaultModalKind.APPEARANCE)
        dismissModal(VaultModalKind.LANGUAGE)
        dismissModal(VaultModalKind.STORAGE)
        dismissModal(VaultModalKind.BACKUP)
    }


    /** Clears the slot before dismissing, so the host's own dismiss listener cannot re-clear it. */
    private fun <T : ComposeDialogHost> MainActivity.dismissSlot(get: () -> T?, set: (T?) -> Unit) {
        val host = get()
        set(null)
        host?.dismiss()
    }


    internal fun MainActivity.openStorageLocationDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        vaultModalNavigation.open(VaultModalKind.STORAGE) {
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


    internal fun MainActivity.openCardDisplayDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        vaultModalNavigation.open(VaultModalKind.LAYOUT) {
            showTrackedPrompt({ cardDisplayPrompt }, { cardDisplayPrompt = it }) { closeHost, isOwned ->
                CardDisplayComposeView(this,
                    flow = com.fairuniversal.offlineotp.ui.AndroidCardDisplaySettings.flow(this, settings!!,
                        isAuthorized = {
                            if (inactivityRelockExpired()) VaultSession.lock()
                            isOwned() && !isFinishing()
                        }),
                    onSaved = {
                        recreateActivity = false
                        closeHost()
                        renderTokenTick()
                        adapter?.notifyDataSetChanged()
                    }, onDismiss = closeHost, strings = AndroidSharedCardLayoutStrings.of(this))
            }
        }
    }


    internal fun MainActivity.toggleHideIssuer() {
        val store = settings ?: return
        if (isFinishing() || VaultSession.getKey() == null) return
        store.setBoolean(R.string.settings_key_hide_issuer, !store.isHideIssuerEnabled())
        publishComposeVault()
    }


    internal fun MainActivity.openSearchFieldsDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        vaultModalNavigation.open(VaultModalKind.SEARCH) {
            showTrackedPrompt({ searchFieldsPrompt }, { searchFieldsPrompt = it }) { closeHost, isOwned ->
                com.fairuniversal.offlineotp.ui.host.SearchFieldsComposeView(this,
                    flow = com.fairuniversal.offlineotp.ui.AndroidSearchFields.flow(this, settings!!) {
                        isOwned() && !isFinishing()
                    },
                    onSaved = {
                        closeHost()
                        adapter?.clearFilter()
                        setFilterString(currentFilterText())
                    },
                    onDismiss = closeHost)
            }
        }
    }


    internal fun MainActivity.openAutoLockDialog() {
        if (VaultSession.getKey() == null || isFinishing() || settings!!.getAuthMethod() == AuthMethod.NONE) return
        vaultModalNavigation.open(VaultModalKind.AUTO_LOCK) {
            showTrackedPrompt({ autoLockPrompt }, { autoLockPrompt = it }) { closeHost, isOwned ->
                AutoLockComposeView(this,
                    flow = com.fairuniversal.offlineotp.ui.AndroidAutoLockSettings.flow(this, settings!!,
                        isAuthorized = {
                            if (inactivityRelockExpired()) VaultSession.lock()
                            isOwned() && !isFinishing()
                        },
                        activateTimer = { restartInactivityTimer(); true }),
                    onSaved = closeHost, onDismiss = closeHost,
                    strings = AndroidAutoLockStrings.of(this))
            }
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
            maxFieldChars = com.fairuniversal.offlineotp.ui.portable.PortableRekeyInput.MAX_PASSWORD_CHARS,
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
                } else if (com.fairuniversal.offlineotp.ui.portable.PortableRekeyInput.validationError(
                        current, next, confirmation) != null) {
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


    /** The appearance tools row: the shared appearance switch, over this host's stored choices. */
    internal fun MainActivity.openAppearanceDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        vaultModalNavigation.open(VaultModalKind.APPEARANCE) {
            showTrackedPrompt({ appearancePrompt }, { appearancePrompt = it }) { closeHost, isOwned ->
                com.fairuniversal.offlineotp.ui.host.AppearanceComposeView(this,
                    flow = com.fairuniversal.offlineotp.ui.AndroidAppearanceSettings.flow(this, settings!!) {
                        if (inactivityRelockExpired()) VaultSession.lock()
                        isOwned() && !isFinishing()
                    },
                    onSaved = { closeHost(); publishComposeVault() },
                    onDismiss = closeHost,
                    strings = com.fairuniversal.offlineotp.ui.vault.AppearanceStrings(
                        title = getString(R.string.settings_title_theme),
                        light = resources.getStringArray(R.array.settings_entries_theme)[0],
                        dark = resources.getStringArray(R.array.settings_entries_theme)[1],
                        black = resources.getStringArray(R.array.settings_entries_theme)[2],
                        blackInSystemDark = getString(R.string.settings_desc_theme_black_auto),
                        save = getString(R.string.button_ok),
                        cancel = getString(R.string.button_cancel)))
            }
        }
    }


    /** The language tools row: the shared language choice; saving recreates the activity, as the
     * settings page's own language row does. */
    internal fun MainActivity.openLanguageDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        vaultModalNavigation.open(VaultModalKind.LANGUAGE) {
            showTrackedPrompt({ languagePrompt }, { languagePrompt = it }) { closeHost, isOwned ->
                com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView(this,
                    flow = com.fairuniversal.offlineotp.ui.AndroidChoiceSettings.flow(this, settings!!,
                        com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.LANGUAGE,
                        isAuthorized = {
                            if (inactivityRelockExpired()) VaultSession.lock()
                            isOwned() && !isFinishing()
                        }),
                    onSaved = { recreateWindow ->
                        closeHost()
                        if (recreateWindow) recreate()
                    },
                    onDismiss = closeHost)
            }
        }
    }


    /** The automatic-backup tools row and backups-page row: the shared form over this host's
     * backup engine (see AndroidAutomaticBackupSettings). */
    internal fun MainActivity.openAutomaticBackupDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        val store = settings ?: return
        val inputKey = Any()
        vaultModalNavigation.open(VaultModalKind.BACKUP) {
            showTrackedPrompt({ automaticBackupPrompt }, { automaticBackupPrompt = it }) { closeHost, isOwned ->
                com.fairuniversal.offlineotp.ui.host.AutomaticBackupComposeView(this,
                    initialFolder = if (store.isBackupLocationSet()) store.getBackupLocation().toString() else "",
                    surfaceForFolder = { folder ->
                        com.fairuniversal.offlineotp.ui.AndroidAutomaticBackupSettings.surface(this, store, inputKey, folder,
                            isAuthorized = {
                                if (inactivityRelockExpired()) VaultSession.lock()
                                isOwned() && !isFinishing() && VaultSession.getKey() != null
                            },
                            onChooseFolder = { requestAutomaticBackupFolder() },
                            onRunNow = { runAutomaticBackupNow() },
                            onDismiss = closeHost)
                    })
            }
        }
    }


    /** "Run now" on the shared form: stage a fresh pending marker past any reverted-change drop
     * and let the same retry path that completes save-triggered backups run it now. */
    internal fun MainActivity.runAutomaticBackupNow() {
        if (VaultSession.getKey() == null || isFinishing()) return
        try {
            com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup.clear(this)
            com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup.stage(this, null)
        } catch (_: Exception) { }
        adapter?.retryPendingAutomaticBackup()
    }


    /** Asks for a folder (Storage Access Framework) for the automatic-backup form. */
    internal fun MainActivity.requestAutomaticBackupFolder() {
        if (isFinishing()) return
        val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT_TREE)
        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                or android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                or android.content.Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
        val store = settings
        if (store != null && store.isBackupLocationSet()) {
            intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, store.getBackupLocation())
        }
        try {
            startActivityForResult(intent, Constants.INTENT_MAIN_BACKUP_FOLDER)
        } catch (_: android.content.ActivityNotFoundException) {
            showVaultFeedback(R.string.backup_toast_file_selection_failed)
        } catch (_: SecurityException) {
            showVaultFeedback(R.string.backup_toast_location_access_failed)
        }
    }


