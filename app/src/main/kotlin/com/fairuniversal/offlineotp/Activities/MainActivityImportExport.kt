package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.portable.PortablePayloadImportController
import com.fairuniversal.offlineotp.ui.portable.PortablePayloadImportPort
import com.fairuniversal.offlineotp.ui.portable.PortablePayloadImportContext
import com.fairuniversal.offlineotp.ui.portable.PortablePayloadImportReply
import com.fairuniversal.offlineotp.ui.portable.PortablePayloadImportRequest
import com.fairuniversal.offlineotp.ui.portable.PayloadImportPresentation

import com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
import com.fairuniversal.offlineotp.ui.AndroidSharedProgressStrings
import com.fairuniversal.offlineotp.ui.AndroidEmailImportStrings
import com.fairuniversal.offlineotp.ui.AndroidUriImportStrings
import com.fairuniversal.offlineotp.ui.AndroidArchiveExportStrings
import com.fairuniversal.offlineotp.ui.AndroidPasswordExportStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedPasswordImportStrings
import com.fairuniversal.offlineotp.ui.host.ArchiveExportComposeView
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
import com.fairuniversal.offlineotp.ui.host.EmailImportPasswordComposeView
import com.fairuniversal.offlineotp.ui.host.CredentialExportSelectionComposeView
import com.fairuniversal.offlineotp.ui.host.PasswordExportComposeView
import com.fairuniversal.offlineotp.ui.host.PasswordImportComposeView
import com.fairuniversal.offlineotp.ui.host.UriImportComposeView
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.text.TextUtils
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.Utilities.PasswordCsvExport
import com.fairuniversal.offlineotp.Utilities.PasswordImport
import com.fairuniversal.offlineotp.Utilities.ThunderbirdCsv
import com.fairuniversal.offlineotp.Utilities.ThunderbirdImport
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.Utilities.GoogleAuthenticatorMigration
import com.fairuniversal.offlineotp.Utilities.MigrationBatchCollector
import com.fairuniversal.offlineotp.Utilities.MigrationBatchStatus
import com.fairuniversal.offlineotp.Utilities.MigrationError
import com.fairuniversal.offlineotp.Utilities.MigrationParseResult
import com.fairuniversal.offlineotp.Utilities.PendingMigrationImport
import com.fairuniversal.offlineotp.Utilities.PendingEntryImport
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.Utilities.VaultSession
import java.util.Locale
import com.fairuniversal.offlineotp.domain.AccountName
import com.fairuniversal.offlineotp.domain.ExportFileNames
import com.fairuniversal.offlineotp.domain.MigrationDuplicateIssuerPolicy

    /**
     * The confirmation text for an externally supplied entry: the account plus the parameters that
     * change its codes, so the user can see what is about to be added before it is committed.
     */
    internal fun MainActivity.importPreviewText(entry: Entry): String {
        val details = if (entry.getType() == Entry.OTPType.MOTP)
            getString(R.string.security_import_motp_details)
        else
            getString(R.string.security_import_details, entry.getType().name,
                entry.getDigits(), entry.getAlgorithm().name)
        val lines = arrayListOf(entry.getIssuer() ?: "", entry.getLabel() ?: "", details)
        if (entry.hasNonDefaultTokenStep())
            lines.add(getString(R.string.security_import_period, entry.getTokenStepSeconds()))
        return lines.filter { it.isNotEmpty() }.joinToString("\n")
    }

    // Controls for the updater background task

    internal fun MainActivity.chooseEmailImport() {
        if (VaultSession.getKey() == null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_EMAIL_IMPORT) }
        catch (_: Exception) { showVaultFeedback(R.string.email_import_failed) }
    }


    internal fun MainActivity.chooseEmailExport() {
        val emailEntries = adapter?.getEntries()?.filter { it.isEmail() } ?: emptyList()
        if (emailEntries.isEmpty()) {
            showVaultFeedback(R.string.email_export_empty)
            return
        }
        val checklistWords = com.fairuniversal.offlineotp.ui.AndroidCredentialExportStrings.of(this)
        val checklist = com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.describe(
            "fairEmailExportSelect", false, checklistWords)
        val selectionGeneration = VaultSession.generation()
        val labels = emailEntries.map { com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.label(
            "fairEmailExportSelect", it.getIssuer(), it.getLabel(), checklistWords) }
        showTrackedPrompt({ emailExportSelectionDialog }, { emailExportSelectionDialog = it }) { closeHost, isOwned ->
            CredentialExportSelectionComposeView(
            activity = this,
            title = checklist.title,
            message = checklist.message,
            items = labels,
            confirmLabel = checklist.confirmLabel,
            dismissLabel = checklist.dismissLabel,
            initialSelected = com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.initialSelection(labels.size),
            onConfirm = { selectedIndices ->
                val owned = isOwned()
                closeHost()
                if (!owned) return@CredentialExportSelectionComposeView
                if (!VaultSession.isCurrent(selectionGeneration) || VaultSession.getKey() == null) return@CredentialExportSelectionComposeView
                val chosen = emailEntries.filterIndexed { index, _ -> index in selectedIndices }
                if (chosen.isEmpty()) return@CredentialExportSelectionComposeView
                val accounts = try { chosen.map { it.getEmailAccount() } }
                    catch (_: Exception) { showVaultFeedback(R.string.email_export_failed, selectionGeneration); return@CredentialExportSelectionComposeView }
                val file = try { EmailMaterial.exportBackup(accounts) }
                    catch (_: Exception) { showVaultFeedback(R.string.email_export_failed, selectionGeneration); return@CredentialExportSelectionComposeView }
                val uriIntent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE, ExportFileNames.FAIR_EMAIL_ACCOUNTS)
                try {
                    emailExportPending = file
                    emailExportGeneration = VaultSession.generation()
                    startActivityForResult(uriIntent, Constants.INTENT_MAIN_EMAIL_EXPORT)
                } catch (_: Exception) {
                    file.fill(0); emailExportPending = null; emailExportGeneration = -1L
                    showVaultFeedback(R.string.email_export_failed, selectionGeneration)
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedProgressStrings.of(this)
            )
        }
    }


    internal fun MainActivity.resumeEmailImport() {
        val uri = emailImportPendingUri ?: return
        if (!vaultResumeReady(adapter)) return
        emailImportPendingUri = null
        importEmailDocument(uri)
    }


    internal fun MainActivity.importEmailDocument(uri: Uri) {
        val generation = VaultSession.generation()
        val current = adapter ?: return
        if (VaultSession.getKey() == null || current.encryptionKey !== VaultSession.getKey()) return
        val bytes = try {
            getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, 8 * 1024 * 1024) }
        } catch (_: Exception) {
            showVaultFeedback(R.string.email_import_failed, generation)
            return
        }
        try {
            importEmailBytes(bytes, null, generation)
            bytes.fill(0)
        } catch (_: Exception) {
            // FairEmail's normal export can be password encrypted. Prompt only when a plain/gzip
            // import did not parse; the shared Compose form never retains view state across lock.
            clearEmailImportState()
            emailImportBytes = bytes
            val pending = object { var host: ComposeDialogHost? = null }
            val cleanup = {
                bytes.fill(0)
                if (emailImportBytes === bytes) emailImportBytes = null
                pending.host?.dismiss()
                if (emailImportPrompt === pending.host) emailImportPrompt = null
            }
            val view = EmailImportPasswordComposeView(
                activity = this,
                onRead = { password ->
                    if (emailImportPrompt !== pending.host || emailImportBytes !== bytes ||
                        adapter !== current || !VaultSession.isCurrent(generation) ||
                        VaultSession.getKey() == null || current.encryptionKey !== VaultSession.getKey()) false
                    else try {
                        importEmailBytes(bytes, password, generation)
                        cleanup()
                        true
                    } catch (_: Exception) {
                        false // The shared password form renders the retry failure.
                    }
                },
                onDismiss = cleanup,
                strings = AndroidEmailImportStrings.of(this)
            ).apply {
                isSaveEnabled = false
            }
            pending.host = view
            emailImportPrompt = view
            view.show()
        }
    }


    internal fun MainActivity.importEmailBytes(bytes: ByteArray, password: String?, generation: Long) {
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null ||
            adapter?.encryptionKey !== VaultSession.getKey()) throw IllegalStateException("Session changed")
        val incoming = ArrayList<Entry>()
        try {
            for (account in EmailMaterial.importBackup(bytes, password))
                incoming.add(Entry.email(account.account, account.identity, account.identities))
            val result = adapter?.importEntries(incoming)
            if (result == null) throw IllegalStateException("Vault unavailable")
            showVaultFeedback(R.string.email_import_success, generation)
            adapter?.setCategory(EntryListPresentation.Category.EMAILS)
        } catch (error: Exception) {
            incoming.forEach { it.destroy() }
            throw error
        }
    }


    /**
     * Shared tail of every pending plaintext export saved through the system picker: wipe the
     * snapshot, delete a partial file on failure and report the outcome. The fields holding the
     * snapshot are cleared by the specific save before this runs, so the helper only needs the
     * bytes and the generation the snapshot was captured against.
     */
    internal fun MainActivity.completePendingExport(uri: Uri, bytes: ByteArray, generation: Long, successToast: Int, failureToast: Int) {
        val authorized = VaultSession.isCurrent(generation) && VaultSession.getKey() != null
        val saved = authorized && try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                VaultSession.isCurrent(generation) && VaultSession.getKey() != null
            })
        } catch (_: Exception) { false }
        bytes.fill(0)
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) successToast else failureToast, generation)
    }


    internal fun MainActivity.saveEmailExport(uri: Uri) {
        val bytes = emailExportPending ?: return
        emailExportPending = null
        val generation = emailExportGeneration
        emailExportGeneration = -1L
        completePendingExport(uri, bytes, generation, R.string.email_export_success, R.string.email_export_failed)
    }


    internal fun MainActivity.clearPasswordImportState() {
        passwordImportPending = false
        passwordImportBytes?.fill(0)
        passwordImportBytes = null
        passwordImportPreview?.forEach { it.destroy() }
        passwordImportPreview = null
        passwordImportPrompt?.dismiss()
        passwordImportPrompt = null
    }


    internal fun MainActivity.clearThunderbirdImportState() {
        thunderbirdImportPreview?.forEach { it.destroy() }
        thunderbirdImportPreview = null
        thunderbirdImportPrompt?.dismiss()
        thunderbirdImportPrompt = null
    }


    internal fun MainActivity.clearEmailImportState() {
        emailImportBytes?.fill(0)
        emailImportBytes = null
        emailImportPrompt?.dismiss()
        emailImportPrompt = null
    }


    internal fun MainActivity.choosePasswordImport() {
        if (VaultSession.getKey() == null) return
        clearPasswordImportState()
        passwordExportName = null
        passwordExportDigest = null
        passwordImportPending = true
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_PASSWORD_IMPORT) }
        catch (_: Exception) {
            passwordImportPending = false
            showVaultFeedback(R.string.password_import_failed)
        }
    }


    /** Starts an explicit user-confirmed export of a revealed stored password archive. */
    internal fun MainActivity.requestPasswordArchiveExport(entry: Entry) {
        val current = adapter ?: return
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val digest = current.passwordArchiveDigest(entry, generation)
        if (digest == null) {
            showVaultFeedback(R.string.password_export_failed, generation)
            return
        }
        val title = entry.getLabel().ifBlank { "passwords.bin" }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE, title)
        try {
            passwordImportPending = false
            passwordExportName = entry.getLabel()
            passwordExportDigest = digest
            startActivityForResult(intent, Constants.INTENT_MAIN_PASSWORD_EXPORT)
        } catch (_: Exception) {
            passwordExportName = null
            passwordExportDigest = null
            showVaultFeedback(R.string.password_export_failed, generation)
        }
    }


    /** A picker may outlive a lock/recreation. Only resume after a fresh vault unlock. */
    internal fun MainActivity.resumePasswordOperation() {
        val uri = passwordPendingUri ?: return
        val current = adapter ?: return
        if (!vaultResumeReady(current)) return
        passwordPendingUri = null
        if (passwordImportPending) {
            passwordImportPending = false
            openPasswordImportDialog(uri)
            return
        }
        val name = passwordExportName
        val digest = passwordExportDigest
        passwordExportName = null
        passwordExportDigest = null
        val generation = VaultSession.generation()
        val entry = if (name != null && digest != null) current.findPasswordArchive(name, digest) else null
        val bytes = if (entry != null) current.passwordArchiveForExport(entry, generation) else null
        val saved = if (bytes == null) false else try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                !inactivityRelockExpired() && current.canExportPasswordArchive(entry!!, generation)
            })
        } finally { bytes.fill(0) }
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) R.string.password_export_success else R.string.password_export_failed, generation)
    }


    internal fun MainActivity.openPasswordImportDialog(uri: Uri) {
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val bytes = try {
            getContentResolver().openInputStream(uri).use {
                BoundedInputReader.read(it, BrowserPasswordCsv.MAX_FILE_BYTES)
            }
        } catch (_: Exception) {
            showVaultFeedback(R.string.password_import_failed, generation)
            return
        }
        val filename = StorageAccessHelper.getContentFileName(this, uri).ifBlank { "passwords.csv" }
        clearPasswordImportState()
        passwordImportBytes = bytes
        val pending = object { var host: ComposeDialogHost? = null }
        val cleanup = {
            bytes.fill(0)
            if (passwordImportBytes === bytes) passwordImportBytes = null
            passwordImportPreview?.forEach { it.destroy() }
            passwordImportPreview = null
            pending.host?.dismiss()
            if (passwordImportPrompt === pending.host) passwordImportPrompt = null
        }
        val view = PasswordImportComposeView(
            activity = this,
            onRead = { mode ->
                passwordImportPreview?.forEach { it.destroy() }
                passwordImportPreview = null
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) null
                else try {
                    val incoming = PasswordImport.prepare(bytes, filename, mode)
                    passwordImportPreview = incoming
                    incoming.size
                } catch (_: Exception) {
                    null
                }
            },
            onConfirm = {
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) {
                    cleanup()
                    false
                } else {
                    val incoming = passwordImportPreview
                    passwordImportPreview = null
                    if (incoming == null) {
                        false
                    } else try {
                        val outcome = adapter?.importEntries(ArrayList(incoming)) ?: run {
                            incoming.forEach { it.destroy() }
                            throw IllegalStateException()
                        }
                        cleanup()
                        showVaultFeedback(R.string.password_import_success, generation)
                        adapter?.setCategory(EntryListPresentation.Category.PASSWORDS)
                        outcome != null
                    } catch (_: Exception) {
                        false // The shared import form renders the retry failure.
                    }
                }
            },
            onDismiss = cleanup,
            strings = AndroidSharedPasswordImportStrings.of(this)
        ).apply {
            isSaveEnabled = false
        }
        pending.host = view
        passwordImportPrompt = view
        view.show()
    }


    internal fun MainActivity.chooseThunderbirdImport() {
        if (VaultSession.getKey() == null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_THUNDERBIRD_IMPORT) }
        catch (_: Exception) { showVaultFeedback(R.string.thunderbird_import_failed) }
    }


    internal fun MainActivity.resumeThunderbirdOperation() {
        val uri = thunderbirdPendingUri ?: return
        if (!vaultResumeReady(adapter)) return
        thunderbirdPendingUri = null
        importThunderbirdDocument(uri)
    }


    internal fun MainActivity.importThunderbirdDocument(uri: Uri) {
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        var bytes: ByteArray? = null
        val incoming: List<Entry>
        try {
            bytes = getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, ThunderbirdCsv.MAX_FILE_BYTES) }
            incoming = ThunderbirdImport.prepare(bytes)
        } catch (_: Exception) {
            showVaultFeedback(R.string.thunderbird_import_failed, generation)
            return
        } finally { bytes?.fill(0) }
        clearThunderbirdImportState()
        thunderbirdImportPreview = incoming
        val pending = object { var host: ComposeDialogHost? = null }
        val cleanup = {
            if (thunderbirdImportPreview === incoming) {
                incoming.forEach { it.destroy() }
                thunderbirdImportPreview = null
            }
            pending.host?.dismiss()
            if (thunderbirdImportPrompt === pending.host) thunderbirdImportPrompt = null
        }
        val view = com.fairuniversal.offlineotp.ui.host.ThunderbirdImportComposeView(
            activity = this,
            count = incoming.size,
            strings = com.fairuniversal.offlineotp.ui.AndroidThunderbirdImportStrings.of(this),
            onConfirm = {
                if (thunderbirdImportPrompt !== pending.host || thunderbirdImportPreview !== incoming)
                    return@ThunderbirdImportComposeView
                thunderbirdImportPreview = null
                pending.host?.dismiss()
                if (thunderbirdImportPrompt === pending.host) thunderbirdImportPrompt = null
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) {
                    incoming.forEach { it.destroy() }
                    return@ThunderbirdImportComposeView
                }
                try {
                    adapter?.importEntries(ArrayList(incoming)) ?: run {
                        incoming.forEach { it.destroy() }
                        throw IllegalStateException()
                    }
                    showVaultFeedback(R.string.thunderbird_import_success, generation)
                    adapter?.setCategory(EntryListPresentation.Category.EMAILS)
                } catch (_: Exception) {
                    showVaultFeedback(R.string.thunderbird_import_failed, generation)
                }
            },
            onDismiss = cleanup
        )
        pending.host = view
        thunderbirdImportPrompt = view
        view.show()
    }


    internal fun MainActivity.chooseThunderbirdExport() {
        val entries = adapter?.getEntries()?.filter { ThunderbirdImport.isExportable(it) } ?: emptyList()
        if (entries.isEmpty()) {
            showVaultFeedback(R.string.thunderbird_export_empty)
            return
        }
        val checklistWords = com.fairuniversal.offlineotp.ui.AndroidCredentialExportStrings.of(this)
        val checklist = com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.describe(
            "thunderbirdExportSelect", false, checklistWords)
        val selectionGeneration = VaultSession.generation()
        val labels = entries.map { com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.label(
            "thunderbirdExportSelect", it.getIssuer(), it.getLabel(), checklistWords) }
        showTrackedPrompt({ thunderbirdExportSelectionDialog }, { thunderbirdExportSelectionDialog = it }) { closeHost, isOwned ->
            CredentialExportSelectionComposeView(
            activity = this,
            title = checklist.title,
            message = checklist.message,
            items = labels,
            confirmLabel = checklist.confirmLabel,
            dismissLabel = checklist.dismissLabel,
            initialSelected = com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.initialSelection(labels.size),
            onConfirm = { selectedIndices ->
                val owned = isOwned()
                closeHost()
                if (!owned) return@CredentialExportSelectionComposeView
                if (!VaultSession.isCurrent(selectionGeneration) || VaultSession.getKey() == null) return@CredentialExportSelectionComposeView
                val chosen = entries.filterIndexed { index, _ -> index in selectedIndices }
                if (chosen.isEmpty()) return@CredentialExportSelectionComposeView
                val file = try { ThunderbirdImport.exportCsv(chosen) }
                    catch (_: Exception) { showVaultFeedback(R.string.thunderbird_export_failed, selectionGeneration); return@CredentialExportSelectionComposeView }
                val uriIntent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/csv").putExtra(Intent.EXTRA_TITLE, ExportFileNames.THUNDERBIRD_CREDENTIALS)
                try {
                    thunderbirdExportPending = file
                    thunderbirdExportGeneration = VaultSession.generation()
                    startActivityForResult(uriIntent, Constants.INTENT_MAIN_THUNDERBIRD_EXPORT)
                } catch (_: Exception) {
                    file.fill(0); thunderbirdExportPending = null; thunderbirdExportGeneration = -1L
                    showVaultFeedback(R.string.thunderbird_export_failed, selectionGeneration)
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedProgressStrings.of(this)
            )
        }
    }


    internal fun MainActivity.saveThunderbirdExport(uri: Uri) {
        val bytes = thunderbirdExportPending ?: return
        thunderbirdExportPending = null
        val generation = thunderbirdExportGeneration
        thunderbirdExportGeneration = -1L
        completePendingExport(uri, bytes, generation, R.string.thunderbird_export_success, R.string.thunderbird_export_failed)
    }


    internal fun MainActivity.chooseSshBossImport() {
        if (VaultSession.getKey() == null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_SSHBOSS_IMPORT) }
        catch (_: Exception) { showVaultFeedback(R.string.sshboss_import_failed) }
    }


    internal fun MainActivity.resumeSshBossOperation() {
        val uri = sshBossPendingUri ?: return
        if (!vaultResumeReady(adapter)) return
        sshBossPendingUri = null
        importSshBossDocument(uri)
    }


    internal fun MainActivity.importSshBossDocument(uri: Uri) {
        val promptGeneration = VaultSession.generation()
        val bytes = try {
            getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, SshBossCredentials.MAX_FILE_BYTES) }
        } catch (_: Exception) {
            showVaultFeedback(R.string.sshboss_import_failed, promptGeneration)
            return
        }
        if (!SshBossCredentials.isEncryptedVault(bytes)) {
            bytes.fill(0)
            showVaultFeedback(R.string.sshboss_import_failed, promptGeneration)
            return
        }
        promptSshBossSecret(bytes, R.string.sshboss_backup_password) { secretText ->
            if (!VaultSession.isCurrent(promptGeneration) || VaultSession.getKey() == null) return@promptSshBossSecret
            finishSshBossImport(SshBossCredentials.importBytes(bytes, password = secretText), promptGeneration)
        }
    }


    internal fun MainActivity.promptSshBossSecret(bytes: ByteArray, titleRes: Int, onSubmitted: (String) -> Unit) {
        val view = composeVaultView
        val generation = VaultSession.generation()
        if (view == null || VaultSession.getKey() == null) { bytes.fill(0); return }
        val request = Any()
        view.showSshBossRead(request, getString(titleRes), dispose = { bytes.fill(0) }) { secret ->
            if (!view.ownsSshBossRead(request) || composeVaultView !== view ||
                !VaultSession.isCurrent(generation) || VaultSession.getKey() == null) {
                com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller.sshBossImportStale
            } else try {
                onSubmitted(secret)
                null
            } catch (_: Exception) {
                // The shared form clears the submitted secret. Keep bytes for an explicit retry.
                com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller.sshBossReadFailed
            }
        }
    }


    internal fun MainActivity.finishSshBossImport(incoming: ArrayList<Entry>, generation: Long) {
        val view = composeVaultView
        val current = adapter
        val flow = com.fairuniversal.offlineotp.ui.portable.FileImportPreviewFlow(generation)
        val dispose = { flow.close(); incoming.forEach { it.destroy() }; incoming.clear() }
        if (view == null || current == null || !VaultSession.isCurrent(generation) || VaultSession.getKey() == null ||
            current.encryptionKey !== VaultSession.getKey()) { dispose(); return }
        if (incoming.isEmpty() || incoming.any { !it.isSshKey() && !it.isPassword() }) {
            dispose()
            // Protected input reports through its retry form; plain input through page feedback.
            throw IllegalArgumentException("No importable entries")
        }
        val request = Any()
        var attached = false
        val authority = object : com.fairuniversal.offlineotp.ui.portable.RestorePreviewAuthority {
            override fun generation() = VaultSession.generation()
            override fun authorized() = composeVaultView === view && adapter === current &&
                (!attached || view.ownsSshBossImport(request)) && VaultSession.getKey() != null &&
                current.encryptionKey === VaultSession.getKey()
        }
        val ticket = flow.beginRead(authority)
        if (ticket == 0L || !flow.decoded(ticket, authority, incoming.size)) { dispose(); return }
        val labels = incoming.map { com.fairuniversal.offlineotp.ui.portable.SshBossCandidatePresentation.label(
            if (it.isSshKey()) "SSH_KEY" else "PASSWORD", it.getIssuer(), it.getLabel()) }
        view.showSshBossImport(request, labels, dispose) { selected ->
            val words = com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller
            val indices = flow.beginInstall(authority, selected)
            if (indices == null) {
                if (flow.revoked) words.sshBossImportStale else words.sshBossImportSelectionMissing
            } else {
                // Storage consumes detached copies. Originals remain owned by this preview for
                // explicit retry; the common owner decides whether retry is still admitted.
                val chosen = ArrayList<Entry>()
                val prepared = try {
                    indices.forEach { chosen.add(incoming[it].detachedCopy()) }
                    true
                } catch (_: Exception) {
                    chosen.forEach { it.destroy() }; chosen.clear(); false
                }
                val hasKeys = chosen.any { it.isSshKey() }
                val result = if (prepared) try { current.importEntries(chosen) } catch (_: Exception) { null } else null
                if (!flow.complete(authority, result != null, previewRetained = true)) words.sshBossImportStale
                else if (result == null) words.sshBossImportFailed
                else {
                    showVaultFeedback(R.string.sshboss_import_success, generation)
                    val category = if (hasKeys) EntryListPresentation.Category.SSH_KEYS else EntryListPresentation.Category.PASSWORDS
                    current.setCategory(category)
                    null
                }
            }
        }
        attached = true
    }


    internal fun MainActivity.chooseSshBossExport() {
        val entries = adapter?.getEntries()?.filter { it.isSshKey() || it.isPassword() } ?: emptyList()
        if (entries.isEmpty()) {
            showVaultFeedback(R.string.sshboss_export_empty)
            return
        }
        val view = composeVaultView ?: return
        if (VaultSession.getKey() == null) return
        val selectionGeneration = VaultSession.generation()
        val request = Any()
        val labels = entries.map { entry ->
            com.fairuniversal.offlineotp.ui.portable.SshBossCandidatePresentation.label(
                if (entry.isSshKey()) "SSH_KEY" else "PASSWORD", entry.getIssuer(), entry.getLabel())
        }
        view.showSshBossExport(request, labels) { selected, plainText, password, confirmation ->
            if (!view.ownsSshBossExport(request) || composeVaultView !== view ||
                !VaultSession.isCurrent(selectionGeneration) || VaultSession.getKey() == null) {
                com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller.sshBossExportStaleSelection
            } else {
                val error = com.fairuniversal.offlineotp.ui.portable.SshBossExportInput.validationError(
                    selected.toList(), entries.indices.toSet(), plainText, password, confirmation)
                if (error != null) error else {
                    val chosen = entries.filterIndexed { index, _ -> index in selected }
                    if (prepareSshBossExport(chosen, selectionGeneration, if (plainText) null else password)) null
                    else com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller.sshBossExportFailed
                }
            }
        }
    }


    internal fun MainActivity.prepareSshBossExport(chosen: List<Entry>, generation: Long, password: String?): Boolean {
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return false
        val current = adapter?.getEntries() ?: return false
        if (chosen.isEmpty() || chosen.any { selected -> current.none { it === selected } }) return false
        val plainText = password == null // Only explicit plain-text selection passes null; blank is not opt-in.
        val bytes = try {
            if (plainText) SshBossCredentials.exportPlain(chosen) else SshBossCredentials.exportVault(chosen, password!!)
        } catch (_: Exception) {
            return false // The shared export form renders the retry failure.
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if (plainText) "application/json" else "application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE, SshBossCredentials.exportFilename(plainText = plainText))
        try {
            sshBossExportPending?.fill(0); sshBossExportPending = bytes
            sshBossExportGeneration = generation
            startActivityForResult(intent, Constants.INTENT_MAIN_SSHBOSS_EXPORT)
            return true
        } catch (_: Exception) {
            bytes.fill(0); sshBossExportPending = null; sshBossExportGeneration = -1L
            return false
        }
    }


    internal fun MainActivity.saveSshBossExport(uri: Uri) {
        val bytes = sshBossExportPending ?: return
        sshBossExportPending = null
        val generation = sshBossExportGeneration
        sshBossExportGeneration = -1L
        completePendingExport(uri, bytes, generation, R.string.sshboss_export_success, R.string.sshboss_export_failed)
    }


    /**
     * Exports revealed browser-imported passwords by dialect/column snapshot group (or stored
     * password archives when only archives are revealed). Single-entry exports are not offered;
     * [entry] must be null.
     */
    internal fun MainActivity.requestPasswordCsvExport(entry: Entry?) {
        if (entry != null) return
        val current = adapter ?: return
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val revealed = current.getEntries().filter { current.isEntryRevealed(it) }
        val candidates = revealed.map { it to PasswordCsvExport.support(it) }
        val exportable = candidates.filter { it.second is PasswordCsvExport.Support.Exportable }
        val archives = revealed.filter { it.isPasswordArchive() }
        val foreignCount = candidates.count { it.second === PasswordCsvExport.Support.Foreign }
        if (exportable.isEmpty()) {
            if (archives.isNotEmpty()) {
                showTrackedPrompt({ passwordExportPrompt }, { passwordExportPrompt = it }) { closeArchiveHost, _ ->
                    ArchiveExportComposeView(
                    activity = this,
                    labels = archives.map { it.getLabel().ifBlank { "passwords.bin" } },
                    strings = AndroidArchiveExportStrings.of(this),
                    onSelect = { index ->
                        closeArchiveHost()
                        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return@ArchiveExportComposeView
                        val chosenArchive = archives.getOrNull(index) ?: return@ArchiveExportComposeView
                        if (current.isEntryRevealed(chosenArchive)) {
                            requestPasswordArchiveExport(chosenArchive)
                        }
                    },
                    onDismiss = closeArchiveHost
                    )
                }
                return
            }
            showVaultFeedback(R.string.password_export_csv_foreign, generation)
            return
        }
        val grouped = linkedMapOf<Pair<PasswordCsvExport.Dialect, List<String>>, MutableList<Entry>>()
        for ((item, support) in exportable) {
            val dialect = (support as PasswordCsvExport.Support.Exportable).dialect
            val columns = item.getPasswordFields().columns().map { it.trim().lowercase(Locale.ROOT) }
            grouped.getOrPut(dialect to columns) { ArrayList() }.add(item)
        }
        val groupList = grouped.entries.toList()
        fun confirmGroupExport(groupEntries: List<Entry>, dialect: PasswordCsvExport.Dialect) {
            val browser = PasswordCsvExport.browserName(dialect)
            val title = getString(R.string.password_export_csv, browser)
            showTrackedPrompt({ passwordExportPrompt }, { passwordExportPrompt = it }) { closeHost, _ ->
                DeleteConfirmationComposeView(
                activity = this,
                title = title,
                message = getString(R.string.password_export_csv_warning, browser),
                confirmLabel = getString(R.string.button_ok),
                dismissLabel = getString(R.string.button_cancel),
                onConfirm = {
                    closeHost()
                    if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return@DeleteConfirmationComposeView
                    val chosen = groupEntries.filter { current.isEntryRevealed(it) }
                    if (chosen.isEmpty()) {
                        showVaultFeedback(R.string.password_export_csv_foreign, generation)
                        return@DeleteConfirmationComposeView
                    }
                    val bytes = try { PasswordCsvExport.exportCsv(chosen, dialect) }
                        catch (_: Exception) {
                            showVaultFeedback(R.string.password_export_csv_failed, generation)
                            return@DeleteConfirmationComposeView
                        }
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/csv")
                        .putExtra(Intent.EXTRA_TITLE, if (entry != null) "${entry.getLabel()}.csv" else ExportFileNames.BROWSER_PASSWORDS)
                    try {
                        passwordCsvExportPending = bytes
                        passwordCsvExportGeneration = generation
                        startActivityForResult(intent, Constants.INTENT_MAIN_PASSWORD_CSV_EXPORT)
                    } catch (_: Exception) {
                        bytes.fill(0)
                        passwordCsvExportPending = null
                        passwordCsvExportGeneration = -1L
                        showVaultFeedback(R.string.password_export_csv_failed, generation)
                    }
                },
                onDismiss = closeHost
                )
            }
        }
        if (groupList.size == 1 && foreignCount == 0 && archives.isEmpty()) {
            val only = groupList[0]
            confirmGroupExport(only.value, only.key.first)
            return
        }
        val chooserStrings = AndroidPasswordExportStrings.of(this)
        showTrackedPrompt({ passwordExportPrompt }, { passwordExportPrompt = it }) { closeChooser, _ ->
            PasswordExportComposeView(
            activity = this,
            groups = groupList.mapIndexed { index, group ->
                chooserStrings.groupLabel(
                    index + 1, PasswordCsvExport.browserName(group.key.first), group.value.size
                )
            },
            foreign = foreignCount,
            archives = archives.size,
            strings = chooserStrings,
            onSelect = { index ->
                closeChooser()
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return@PasswordExportComposeView
                val selected = groupList.getOrNull(index) ?: return@PasswordExportComposeView
                confirmGroupExport(selected.value, selected.key.first)
            },
            onDismiss = closeChooser
            )
        }
    }


    internal fun MainActivity.savePasswordCsvExport(uri: Uri) {
        val bytes = passwordCsvExportPending ?: return
        passwordCsvExportPending = null
        val generation = passwordCsvExportGeneration
        passwordCsvExportGeneration = -1L
        completePendingExport(uri, bytes, generation, R.string.password_export_csv_success, R.string.password_export_csv_failed)
    }

    @Suppress("SameParameterValue")

    internal fun MainActivity.showOpenFileSelector(intentId: Int, reportFailure: Boolean = true): Boolean {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.setType("image/*")
        return try {
            startActivityForResult(intent, intentId)
            true
        } catch (error: ActivityNotFoundException) {
            if (reportFailure) showVaultFeedback(R.string.backup_toast_file_selection_failed)
            false
        } catch (error: SecurityException) {
            if (reportFailure) showVaultFeedback(R.string.backup_toast_file_selection_failed)
            false
        }
    }


    /** Imports a standard provisioning QR or a Google Authenticator export QR. */
    internal fun MainActivity.addQRCode(result: String?, allowAdditional: Boolean = false) {
        if (TextUtils.isEmpty(result)) {
            if (migrationCollector != null) showMigrationProgress()
            return
        }
        if (GoogleAuthenticatorMigration.isMigration(result)) {
            addMigrationQRCode(result, allowAdditional)
            return
        }
        if (migrationCollector != null) {
            showMigrationProgress(R.string.google_import_expected_qr)
            return
        }
        var parsedEntry: Entry? = null
        val epoch = VaultSession.generation()
        try {
            val entry = Entry(result)
            parsedEntry = entry
            synchronized(VaultSession.MutationLock) {
                val currentAdapter = adapter
                val key = VaultSession.getKey()
                if (!VaultSession.isCurrent(epoch) || key == null || currentAdapter == null ||
                        currentAdapter.encryptionKey !== key) {
                    entry.destroy()
                } else {
                    val issuer = entry.getIssuer().trim()
                    if (currentAdapter.hasIssuer(issuer)) {
                        showDuplicateIssuerConfirmation(entry, issuer)
                    } else {
                        saveImportedEntry(entry, epoch, R.string.toast_invalid_qr_code)
                    }
                }
                parsedEntry = null // The dialog or save path has consumed the entry.
            }
        } catch (_: Exception) {
            parsedEntry?.destroy()
            showVaultFeedback(R.string.toast_invalid_qr_code, epoch)
        }
    }


    /** Opens the shared Compose OTP/migration URI import dialog from the creation flow. */
    internal fun MainActivity.openUriImportDialog() {
        if (isFinishing() || VaultSession.getKey() == null || adapter?.encryptionKey !== VaultSession.getKey()) return
        uriImportPrompt?.dismiss()
        uriImportPrompt = null
        val epoch = VaultSession.generation()
        val originalKey = VaultSession.getKey()
        val flow = PortablePayloadImportController()
        flow.strings = com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings(
            linkMissing = getString(R.string.toast_invalid_qr_code),
            linkImportFailed = getString(R.string.toast_invalid_qr_code),
            payloadDuplicatePart = getString(R.string.google_import_already_scanned),
            payloadDifferentExport = getString(R.string.google_import_wrong_batch),
            payloadExpectedMigration = getString(R.string.google_import_expected_qr))
        var handingOff = false
        var host: UriImportComposeView? = null
        var ready: ArrayList<Entry>? = null
        var readyAllowsAdditional = false
        var importedCategory: com.fairuniversal.offlineotp.View.EntryListPresentation.Category? = null
        var ownedCollector = migrationCollector
        fun clearReady() { ready?.forEach { it.destroy() }; ready = null }
        fun authorized() = !isFinishing() && host != null && uriImportPrompt === host &&
            VaultSession.isCurrent(epoch) && originalKey != null && VaultSession.getKey() === originalKey && adapter?.encryptionKey === originalKey
        val closeHost = {
            val old = host
            if (uriImportPrompt === old) uriImportPrompt = null
            old?.dismiss()
            Unit
        }
        val port = object : PortablePayloadImportPort {
            override fun payloadContext() = PortablePayloadImportContext(VaultSession.generation(), authorized())
            override fun cancelPayloadMigration() {
                clearReady()
                if (migrationCollector === ownedCollector) dismissMigrationImport()
            }
            override fun confirmPayloadMigration(generation: Long) =
                PortablePayloadImportReply(if (generation == epoch && ready != null && authorized()) "migration-confirmation" else "failed", null)
            override fun executePayload(request: PortablePayloadImportRequest): PortablePayloadImportReply {
                val text = request.takePayload() ?: return PortablePayloadImportReply("failed", null)
                return synchronized(VaultSession.MutationLock) {
                    if (!authorized() || request.generation != epoch) return@synchronized PortablePayloadImportReply("failed", null)
                    if (GoogleAuthenticatorMigration.isMigration(text)) {
                        readMigrationPart(text, epoch, request.allowAdditional) { entries, allowAdditional ->
                            ready = entries; readyAllowsAdditional = allowAdditional
                        }.also { it.collecting = migrationCollector != null; ownedCollector = migrationCollector }
                    } else if (migrationCollector != null) PortablePayloadImportReply("expected-migration", null)
                    else {
                        var candidate: Entry? = null
                        val current = checkNotNull(adapter)
                        try {
                            val entry = Entry(text); candidate = entry
                            if (!request.allowAdditional && current.hasIssuer(entry.getIssuer().trim()))
                                PortablePayloadImportReply("duplicate-issuer", null)
                            else {
                                val category = com.fairuniversal.offlineotp.View.EntryListPresentation.categoryOf(entry)
                                val result = current.importEntries(arrayListOf(entry), publishCategory = false)
                                if ((result?.added ?: 0) > 0) {
                                    importedCategory = category; candidate = null
                                    refreshEntryProjection()
                                    PortablePayloadImportReply("added", null)
                                } else PortablePayloadImportReply(if ((result?.skipped ?: 0) > 0) "duplicate-entry" else "save-failed", null)
                            }
                        } catch (_: Exception) { PortablePayloadImportReply("failed", null) }
                        finally { candidate?.let { if (!current.retainsEntry(it)) it.destroy() } }
                    }
                }
            }
        }
        fun nextSource(image: Boolean, allowAdditional: Boolean) {
            handingOff = PayloadImportPresentation.retainBatchForSource(migrationCollector != null)
            awaitingMigrationQr = handingOff
            closeHost()
            // The first code may arrive from a native picker instead of the text submission port.
            // Capture this choice after closing the form (its dismiss callback may clear stale work).
            if (migrationCollector == null) migrationScanAllowAdditional = allowAdditional
            if (image) {
                val opened = showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE, reportFailure = !handingOff)
                if (!opened) {
                    migrationScanAllowAdditional = null
                    if (handingOff) {
                        awaitingMigrationQr = false
                        showMigrationProgress(R.string.backup_toast_file_selection_failed)
                    }
                }
            } else try { scanQRCode() } catch (_: RuntimeException) {
                migrationScanAllowAdditional = null
                awaitingMigrationQr = false
                if (migrationCollector != null) showMigrationProgress(R.string.google_import_scan_failed)
                else showVaultFeedback(R.string.google_import_scan_failed, epoch)
            }
        }
        val dialog = UriImportComposeView(activity = this, strings = AndroidUriImportStrings.of(this),
            allowAdditionalInitially = migrationCollector?.allowAdditional ?: false,
            onChooseImage = { allow -> nextSource(true, allow) }, onScanCamera = { allow -> nextSource(false, allow) },
            onSubmit = { text, allow ->
                val completion = flow.submit(port, text, allow)
                host?.collectingBatch = flow.collecting || migrationCollector != null
                if (completion.accepted && completion.closeSurface) {
                    val entries = ready; ready = null
                    handingOff = entries != null
                    importedCategory?.let { adapter?.setCategory(it) }; importedCategory = null
                    closeHost()
                    if (entries != null) try { showMigrationConfirmation(entries, epoch, readyAllowsAdditional) } catch (_: RuntimeException) {
                        entries.forEach { it.destroy() }
                        showVaultFeedback(R.string.google_import_invalid, epoch)
                    }
                    null
                } else {
                    if (!authorized()) clearReady()
                    completion.message.takeIf { it.isNotEmpty() }
                }
            }, onDismiss = closeHost)
        dialog.collectingBatch = migrationCollector != null
        dialog.setOnDismissListener {
            flow.cancel()
            clearReady()
            if (uriImportPrompt === dialog) uriImportPrompt = null
            if (!handingOff && migrationCollector === ownedCollector) dismissMigrationImport()
        }
        host = dialog; uriImportPrompt = dialog
        dialog.show()
    }

    /** Native parse/material capability. No prompt, navigation or outcome wording policy. */
    private fun MainActivity.readMigrationPart(contents: String, epoch: Long, allowAdditional: Boolean,
        onReady: (ArrayList<Entry>, Boolean) -> Unit): PortablePayloadImportReply {
        val parsed = GoogleAuthenticatorMigration.parse(contents)
        if (parsed is MigrationParseResult.Failure) return PortablePayloadImportReply("failed",
            getString(if (parsed.error == MigrationError.UNSUPPORTED) R.string.google_import_unsupported else R.string.google_import_invalid))
        val payload = (parsed as MigrationParseResult.Success).payload
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null || adapter?.encryptionKey !== key) {
                payload.close()
                return PortablePayloadImportReply("failed", null)
            }
            var collector = migrationCollector
            if (collector == null) {
                dismissPendingImport(); dismissMigrationImport()
                collector = MigrationBatchCollector(epoch, allowAdditional); migrationCollector = collector
            }
            return when (collector.add(payload, VaultSession.generation(), true)) {
                MigrationBatchStatus.ADDED -> PortablePayloadImportReply("migration-progress",
                    getString(R.string.google_import_progress, collector.received, collector.expected)).also {
                        it.received = collector.received; it.expected = collector.expected; it.collecting = true
                    }
                MigrationBatchStatus.DUPLICATE -> PortablePayloadImportReply("duplicate-part", null).also { it.collecting = true }
                MigrationBatchStatus.DIFFERENT_EXPORT -> PortablePayloadImportReply("different-export", null).also { it.collecting = true }
                MigrationBatchStatus.TOO_MANY -> { dismissMigrationImport(); PortablePayloadImportReply("failed", getString(R.string.google_import_too_many)) }
                MigrationBatchStatus.STALE -> { dismissMigrationImport(); PortablePayloadImportReply("failed", null) }
                MigrationBatchStatus.COMPLETE -> {
                    val batchAllowsAdditional = collector.allowAdditional
                    val accounts = try { collector.takeAccounts(VaultSession.generation(), true) } catch (_: RuntimeException) { null }
                    migrationCollector = null
                    collector.close()
                    if (accounts == null) return PortablePayloadImportReply("failed", null)
                    val entries = ArrayList<Entry>()
                    try {
                        accounts.forEach { entries.add(Entry(it)) }
                        onReady(entries, batchAllowsAdditional)
                        PortablePayloadImportReply("migration-ready", null)
                    } catch (_: RuntimeException) {
                        entries.forEach { it.destroy() }; PortablePayloadImportReply("failed", null)
                    } finally { accounts.forEach { it.close() } }
                }
            }
        }
    }

    /** Accumulates only matching export parts and never commits a partial batch. */
    internal fun MainActivity.addMigrationQRCode(contents: String?, allowAdditional: Boolean = false) {
        val epoch = VaultSession.generation()
        val key = VaultSession.getKey()
        var ready: ArrayList<Entry>? = null
        var readyAllowsAdditional = false
        var ownedCollector = migrationCollector
        val flow = PortablePayloadImportController()
        flow.strings = com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings(
            payloadDuplicatePart = getString(R.string.google_import_already_scanned),
            payloadDifferentExport = getString(R.string.google_import_wrong_batch),
            payloadExpectedMigration = getString(R.string.google_import_expected_qr))
        val port = object : PortablePayloadImportPort {
            override fun payloadContext() = PortablePayloadImportContext(VaultSession.generation(),
                !isFinishing() && key != null && VaultSession.isCurrent(epoch) && VaultSession.getKey() === key && adapter?.encryptionKey === key)
            override fun executePayload(request: PortablePayloadImportRequest): PortablePayloadImportReply {
                val text = request.takePayload() ?: return PortablePayloadImportReply("failed", null)
                return readMigrationPart(text, request.generation, request.allowAdditional) { entries, allowsAdditional ->
                    ready = entries; readyAllowsAdditional = allowsAdditional
                }.also { it.collecting = migrationCollector != null; ownedCollector = migrationCollector }
            }
            override fun confirmPayloadMigration(generation: Long) =
                PortablePayloadImportReply(if (generation == epoch && ready != null) "migration-confirmation" else "failed", null)
            override fun cancelPayloadMigration() {
                ready?.forEach { it.destroy() }; ready = null
                if (migrationCollector === ownedCollector) dismissMigrationImport()
            }
        }
        val completion = flow.submit(port, contents.orEmpty(), allowAdditional)
        val entries = ready; ready = null
        if (!completion.accepted) entries?.forEach { it.destroy() }
        else if (completion.closeSurface && entries != null) try { showMigrationConfirmation(entries, epoch, readyAllowsAdditional) } catch (_: RuntimeException) {
            entries.forEach { it.destroy() }; showVaultFeedback(R.string.google_import_invalid, epoch)
        }
        else if (migrationCollector != null) showMigrationProgress(feedbackText = completion.message)
        else if (completion.message.isNotEmpty()) showVaultFeedback(completion.message, epoch)
        flow.cancel()
    }


    /** Offers either camera or image input for the next part; cancellation wipes the batch. */
    internal fun MainActivity.showMigrationProgress(feedbackId: Int? = null, feedbackText: String? = null) {
        val collector = migrationCollector ?: return
        if (isFinishing() || VaultSession.getKey() == null || adapter?.encryptionKey !== VaultSession.getKey()) {
            dismissMigrationImport()
            return
        }
        val previous = activeMigrationDialog
        activeMigrationDialog = null
        previous?.dismiss()
        val epoch = VaultSession.generation()
        lateinit var dialog: SingleChoiceSelectionComposeView
        val cancel = {
            if (activeMigrationDialog === dialog) {
                activeMigrationDialog = null
                dismissMigrationImport()
            }
            dialog.dismiss()
        }
        dialog = SingleChoiceSelectionComposeView(this,
            title = getString(R.string.google_import_title),
            message = getString(R.string.google_import_progress, collector.received, collector.expected) +
                (feedbackText?.takeIf { it.isNotEmpty() }?.let { "\n\n" + it }
                    ?: feedbackId?.let { "\n\n" + getString(it) } ?: ""),
            items = listOf(getString(R.string.button_scan_qr), getString(R.string.button_qr_from_image)),
            initialSelected = 0, confirmLabel = getString(R.string.button_ok), dismissLabel = getString(R.string.button_cancel),
            onConfirm = { index ->
                if (activeMigrationDialog === dialog && migrationCollector === collector && !isFinishing() &&
                    VaultSession.isCurrent(epoch) && VaultSession.getKey() != null && adapter?.encryptionKey === VaultSession.getKey()) {
                    activeMigrationDialog = null
                    dialog.dismiss()
                    awaitingMigrationQr = true
                    if (index == 0) {
                        try { scanQRCode() } catch (_: RuntimeException) {
                            awaitingMigrationQr = false
                            showMigrationProgress(R.string.google_import_scan_failed)
                        }
                    } else if (!showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE, reportFailure = false)) {
                        awaitingMigrationQr = false
                        showMigrationProgress(R.string.backup_toast_file_selection_failed)
                    }
                } else cancel()
            }, onDismiss = cancel)
        activeMigrationDialog = dialog
        dialog.setOnDismissListener { if (activeMigrationDialog === dialog) { activeMigrationDialog = null; dismissMigrationImport() } }
        dialog.show()
    }


    /** Displays account names but never the exported secrets. */
    internal fun MainActivity.migrationPreview(entries: List<Entry>): String {
        // One line per imported account through the shared name rule: a name carrying a line or
        // paragraph separator would otherwise forge an extra line in this list. The 100-character
        // bound is this preview's own, because twelve rows share one message.
        val names = entries.take(12).map { entry ->
            AccountName.of(entry.getIssuer(), entry.getLabel(),
                getString(R.string.google_import_unnamed), maxChars = 100)
        }.toMutableList()
        if (entries.size > names.size) names.add(getString(R.string.google_import_more, entries.size - names.size))
        return getString(R.string.google_import_confirm, entries.size) + "\n\n" + names.joinToString("\n") +
            "\n\n" + getString(R.string.google_import_duplicate_notice)
    }


    /** Owns the complete batch until confirmation, dismissal, activity destruction or lock. */
    internal fun MainActivity.showMigrationConfirmation(entries: ArrayList<Entry>, epoch: Long, allowAdditional: Boolean = false) {
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null || adapter?.encryptionKey !== key) {
                entries.forEach { it.destroy() }
                return
            }
            val previous = activeMigrationDialog
            activeMigrationDialog = null
            previous?.dismiss()
            val pending = PendingMigrationImport(entries, epoch, allowAdditional)
            try {
                lateinit var dialog: DeleteConfirmationComposeView
                dialog = DeleteConfirmationComposeView(this,
                    title = getString(R.string.google_import_title), message = migrationPreview(entries),
                    confirmLabel = getString(R.string.google_import_button), dismissLabel = getString(R.string.button_cancel),
                    onConfirm = {
                        if (activeMigrationDialog !== dialog || pendingMigrationImport !== pending) return@DeleteConfirmationComposeView
                        synchronized(VaultSession.MutationLock) {
                            val currentKey = VaultSession.getKey()
                            val currentAdapter = adapter
                            val authorized = !isFinishing() && currentKey != null &&
                                currentAdapter != null && currentAdapter.encryptionKey === currentKey
                            val confirmed = pending.take(VaultSession.generation(), authorized)
                            if (confirmed != null && currentAdapter != null) {
                                try {
                                    val issuerSelection = MigrationDuplicateIssuerPolicy().plan(
                                        existingIssuers = currentAdapter.getEntries().map { it.getIssuer() },
                                        importedIssuers = confirmed.map { it.getIssuer() },
                                        allowAdditional = pending.allowAdditional)
                                    val acceptedIndices = issuerSelection.acceptedIndices.toSet()
                                    val accepted = ArrayList<Entry>(acceptedIndices.size)
                                    confirmed.forEachIndexed { index, entry ->
                                        if (index in acceptedIndices) accepted.add(entry) else entry.destroy()
                                    }
                                    val outcome = try { currentAdapter.importEntries(accepted) }
                                    finally { accepted.forEach { if (!currentAdapter.retainsEntry(it)) it.destroy() } }
                                    if (outcome == null) {
                                        showVaultFeedback(R.string.google_import_save_failed, epoch)
                                    } else {
                                        refreshEntryProjection()
                                        showVaultFeedback(getString(R.string.google_import_finished,
                                            outcome.added, outcome.skipped + issuerSelection.skipped), epoch)
                                    }
                                } catch (_: RuntimeException) {
                                    confirmed.forEach { if (!currentAdapter.retainsEntry(it)) it.destroy() }
                                    showVaultFeedback(R.string.google_import_save_failed, epoch)
                                }
                            } else {
                                confirmed?.forEach { it.destroy() }
                            }
                            migrationScanAllowAdditional = null
                        }
                        pending.close()
                        if (pendingMigrationImport === pending) pendingMigrationImport = null
                        if (activeMigrationDialog === dialog) activeMigrationDialog = null
                        dialog.dismiss()
                    }
                    , onDismiss = {
                        pending.close()
                        if (pendingMigrationImport === pending) pendingMigrationImport = null
                        if (activeMigrationDialog === dialog) activeMigrationDialog = null
                        dialog.dismiss()
                    })
                pendingMigrationImport = pending
                activeMigrationDialog = dialog
                dialog.setOnDismissListener {
                    pending.close()
                    if (pendingMigrationImport === pending) pendingMigrationImport = null
                    if (activeMigrationDialog === dialog) activeMigrationDialog = null
                }
                dialog.show()
            } catch (error: RuntimeException) {
                if (pendingMigrationImport === pending) dismissMigrationImport() else pending.close()
                throw error
            }
        }
    }


    /** Clears every owned account before a dialog can deliver a delayed callback. */
    internal fun MainActivity.dismissMigrationImport() {
        awaitingMigrationQr = false
        migrationScanAllowAdditional = null
        migrationCollector?.close()
        migrationCollector = null
        pendingMigrationImport?.close()
        pendingMigrationImport = null
        val dialog = activeMigrationDialog
        activeMigrationDialog = null
        dialog?.dismiss()
    }


    internal fun MainActivity.showDuplicateIssuerConfirmation(entry: Entry, issuer: String) {
        showImportConfirmation(entry, VaultSession.generation(), R.string.dialog_title_duplicate_issuer,
            getString(R.string.dialog_msg_duplicate_issuer, issuer), R.string.button_add_anyway,
            R.string.toast_invalid_qr_code)
    }


    /** Owns the parsed entry until it is confirmed, cancelled, dismissed, locked or destroyed. */
    internal fun MainActivity.showImportConfirmation(entry: Entry, epoch: Long, title: Int, message: String,
                                       positiveButton: Int, failureMessage: Int) {
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null ||
                    adapter?.encryptionKey !== key) {
                entry.destroy()
                return
            }
            dismissPendingImport()
            val pending = PendingEntryImport(entry, epoch)
            try {
                var dialogRef: DeleteConfirmationComposeView? = null
                val dialog = DeleteConfirmationComposeView(
                    activity = this,
                    title = getString(title),
                    message = message,
                    confirmLabel = getString(positiveButton),
                    dismissLabel = getString(R.string.button_cancel),
                    onConfirm = {
                        synchronized(VaultSession.MutationLock) {
                            val currentKey = VaultSession.getKey()
                            val authorized = !isFinishing() && currentKey != null &&
                                    adapter?.encryptionKey === currentKey
                            val confirmed = pending.take(VaultSession.generation(), authorized)
                            dialogRef?.dismiss()
                            if (confirmed != null) saveImportedEntry(confirmed, epoch, failureMessage)
                        }
                    },
                    onDismiss = { dialogRef?.dismiss() }
                )
                dialogRef = dialog
                pendingImport = pending
                activeImportDialog = dialog
                dialog.setOnDismissListener {
                    pending.close()
                    if (pendingImport === pending) pendingImport = null
                    if (activeImportDialog === dialog) activeImportDialog = null
                }
                dialog.show()
            } catch (error: RuntimeException) {
                if (pendingImport === pending) dismissPendingImport() else pending.close()
                throw error
            }
        }
    }


    /** Clears the secret before dismissing; Android may deliver the dismiss callback later. */
    internal fun MainActivity.dismissPendingImport() {
        pendingImport?.close()
        pendingImport = null
        val dialog = activeImportDialog
        activeImportDialog = null
        dialog?.dismiss()
    }


    /** Takes ownership and rechecks the original session at the mutation boundary. */
    internal fun MainActivity.saveImportedEntry(entry: Entry, epoch: Long, failureMessage: Int) {
        var transferredToAdapter = false
        try {
            synchronized(VaultSession.MutationLock) {
                val currentAdapter = adapter
                val key = VaultSession.getKey()
                if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null ||
                        currentAdapter == null || currentAdapter.encryptionKey !== key) {
                    entry.destroy()
                    return
                }
                EntryUsage.markImported(entry)
                currentAdapter.addEntry(entry)
                transferredToAdapter = true
                refreshEntryProjection()
            }
        } catch (_: Exception) {
            if (!transferredToAdapter) entry.destroy()
            showVaultFeedback(failureMessage, epoch)
        }
    }

