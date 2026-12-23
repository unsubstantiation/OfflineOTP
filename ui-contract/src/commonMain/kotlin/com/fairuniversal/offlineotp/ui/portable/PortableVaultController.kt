package com.fairuniversal.offlineotp.ui.portable

/** Portable presentation decisions. Hosts execute effects; this does not authorize vault mutations.
 * Drafts may contain credentials: snapshots must not be logged or retained by renderers.
 * Clearing releases references, not physically wipes immutable strings. Confined to the presentation thread.
 */
class PortableVaultController {
    /** Every message this controller hands a host. A host assigns its own value to translate them. */
    var strings: VaultControllerStrings = VaultControllerStrings()

    /**
     * Every catalogue the surfaces this controller builds read. One assignment translates all of them;
     * before it existed, each surface the controller constructed fell back to its English default and a
     * translated host rendered English dialogs.
     */
    var surfaceStrings: VaultSurfaceStrings = VaultSurfaceStrings()

    private fun operations(): VaultOperationSurfaces =
        VaultOperationSurfaces().also { it.strings = surfaceStrings.operations }

    private fun hardware(): VaultHardwareSurfaces =
        VaultHardwareSurfaces().also { it.strings = surfaceStrings.hardware }

    private fun exports(): VaultExportSurfaces =
        VaultExportSurfaces().also { it.strings = surfaceStrings.exports }

    private fun preferences(): VaultPreferenceSurfaces =
        VaultPreferenceSurfaces().also { it.strings = surfaceStrings.preferences }

    private fun sshBoss(): VaultSshBossSurfaces =
        VaultSshBossSurfaces().also { it.strings = surfaceStrings.sshBoss }

    val navigation = PortableSurfaceNavigation()
    private var draft: Map<String, String> = emptyMap()
    private class RetainedEditor(val key: String, val child: String, val generation: Long, val values: Map<String, String>) {
        override fun toString() = "RetainedEditor(redacted)"
    }
    private var retainedEditor: RetainedEditor? = null
    val activeEditorKind: EntryEditKind? get() = when {
        navigation.key == VaultSurfaceKeys.EDITOR -> EntryEditKind.MANUAL
        navigation.key.startsWith("passwordEdit:") -> EntryEditKind.PASSWORD
        navigation.key == VaultSurfaceKeys.EMAIL_EDIT -> EntryEditKind.EMAIL_ACCOUNT
        navigation.key == VaultSurfaceKeys.EMAIL_SETTINGS_EDIT -> EntryEditKind.EMAIL_CONNECTIONS
        navigation.key == VaultSurfaceKeys.EMAIL_PASSWORD_EDIT -> EntryEditKind.EMAIL_CREDENTIALS
        else -> null
    }

    private var pending: PortableSubmitRequest? = null
    private var filePreviewPassword: String? = null
    private var filePreviewReady = false
    private var fileSource: String? = null
    private var sshBossImportCandidates: List<PortableInterchangeCandidate>? = null
    private var sshBossExport: PortableSshBossExportSnapshot? = null
    private var emailExport: PortableEmailExportSnapshot? = null
    var submitError: String = ""
        private set
    val submitting: Boolean get() = pending != null

    private fun resetSubmission() {
        if (pending is PortableFilePreviewRequest) {
            filePreviewPassword = null
            filePreviewReady = false
        }
        pending?.discard()
        pending = null
        submitError = ""
    }

    internal fun ownsSubmission(request: PortableSubmitRequest): Boolean = pending === request &&
        navigation.key == request.surface && navigation.generation == request.generation

    private fun acceptCompletion(request: PortableSubmitRequest, sessionGeneration: Long, authorized: Boolean): Boolean {
        if (pending !== request) return false
        request.discard()
        if (!authorized || navigation.key != request.surface || navigation.generation != sessionGeneration ||
            request.generation != sessionGeneration) {
            resetSubmission()
            return false
        }
        pending = null
        return true
    }

    fun autoLockSurface(currentSeconds: Long, currentRelock: Boolean): PortableSurfaceState =
        preferences().autoLock(currentSeconds, currentRelock, draft).copy(
            busy = submitting, message = submitError, confirmLabel = if (submitting) strings.progressSaving else strings.actionSave
        )

    fun beginAutoLock(currentRelock: Boolean, sessionGeneration: Long, authorized: Boolean): PortableAutoLockRequest? {
        if (submitting) return null
        submitError = ""
        if (!authorized || navigation.key != "autoLock" || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return null
        }
        val seconds = draft["seconds"]?.toLongOrNull()
        if (seconds == null || seconds < 0) {
            submitError = strings.autoLockDelayInvalid
            return null
        }
        if (seconds > Int.MAX_VALUE) {
            submitError = strings.autoLockDelayUnsupported
            return null
        }
        val relock = draft["relockOnBackground"] ?: currentRelock.toString()
        if (relock != "true" && relock != "false") {
            submitError = strings.autoLockPolicyInvalid
            return null
        }
        return PortableAutoLockRequest(seconds, relock == "true", sessionGeneration).also { pending = it }
    }

    /** A late result may not close or overwrite a newer form/session. Ports still enforce write admission. */
    fun completeAutoLock(request: PortableAutoLockRequest, outcome: String, sessionGeneration: Long,
                         authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (outcome == "saved") {
            close()
            return PortableSubmitCompletion(true, true, strings.autoLockSaved)
        }
        submitError = if (outcome == "invalid") strings.autoLockDelayUnsupported
            else strings.autoLockSaveFailed
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun biometricSurface(): PortableSurfaceState = operations().biometricEnable(draft).copy(
        busy = submitting, message = submitError, confirmLabel = if (submitting) strings.progressEnabling else strings.actionEnable
    )

    fun beginBiometric(sessionGeneration: Long, authorized: Boolean): PortableBiometricRequest? {
        if (submitting) return null
        submitError = ""
        if (!authorized || navigation.key != "biometricEnable" || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return null
        }
        // Presence, not non-emptiness, matches the credential service's admission contract.
        val password = draft["password"]
        if (password == null) {
            submitError = strings.quickUnlockEnableFailed
            return null
        }
        draft = draft - "password"
        return PortableBiometricRequest(password, sessionGeneration).also { pending = it }
    }

    /** Only documented user-safe port errors may be supplied, never raw exception descriptions. */
    fun completeBiometric(request: PortableBiometricRequest, saved: Boolean, safeError: String?,
                          sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (saved) {
            close()
            return PortableSubmitCompletion(true, true, strings.quickUnlockEnabled)
        }
        submitError = safeError ?: strings.quickUnlockEnableFailed
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun deleteSurface(issuer: String?, label: String): PortableSurfaceState =
        operations().deleteEntry(issuer, label).copy(
            busy = submitting, message = submitError, confirmLabel = if (submitting) strings.progressRemoving else strings.actionDelete
        )

    /** No entry content enters the controller. The host checks the opened identity snapshot.
     * Dismissal is an effect so native cleanup runs before navigation is cleared.
     */
    fun beginDelete(entryIndex: Long, entryMatches: Boolean, sessionGeneration: Long,
                    authorized: Boolean): PortableDeleteSubmission {
        if (submitting) return PortableDeleteSubmission(null, "", false)
        submitError = ""
        if (!authorized || navigation.key != "delete" || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return PortableDeleteSubmission(null, submitError, false)
        }
        if (entryIndex < 0) {
            submitError = strings.deleteFailed
            return PortableDeleteSubmission(null, submitError, false)
        }
        if (!entryMatches) {
            submitError = strings.deleteStale
            return PortableDeleteSubmission(null, submitError, true)
        }
        val request = PortableDeleteRequest(entryIndex, sessionGeneration)
        pending = request
        return PortableDeleteSubmission(request, "", false)
    }

    fun completeDelete(request: PortableDeleteRequest, saved: Boolean, safeError: String?,
                       sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (saved) {
            close()
            return PortableSubmitCompletion(true, true, strings.entryRemoved)
        }
        submitError = safeError ?: strings.deleteFailed
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun artworkSurface(selected: String, defaultName: String, catalog: List<String>): PortableSurfaceState =
        operations().artwork(selected, defaultName, catalog).copy(busy = submitting, message = submitError)

    fun beginArtwork(entryIndex: Long, entryMatches: Boolean, catalog: List<String>, sessionGeneration: Long,
                     authorized: Boolean): PortableArtworkSubmission {
        if (submitting) return PortableArtworkSubmission(null, "", false)
        submitError = ""
        if (!authorized || navigation.key != "thumbnailEdit" || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return PortableArtworkSubmission(null, submitError, false)
        }
        if (entryIndex < 0 || !entryMatches) {
            submitError = strings.artworkStale
            return PortableArtworkSubmission(null, submitError, true)
        }
        val chosen = draft["thumbnail"].orEmpty()
        if (chosen.isNotEmpty() && chosen !in catalog) {
            submitError = strings.artworkUnknownName
            return PortableArtworkSubmission(null, submitError, false)
        }
        val request = PortableArtworkRequest(entryIndex, chosen, sessionGeneration)
        pending = request
        return PortableArtworkSubmission(request, "", false)
    }

    fun completeArtwork(request: PortableArtworkRequest, saved: Boolean, safeError: String?,
                        sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (saved) {
            close()
            return PortableSubmitCompletion(true, true, strings.artworkUpdated)
        }
        submitError = safeError ?: strings.artworkSaveFailed
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun backupExportSurface(): PortableSurfaceState = operations().backupExport(draft).copy(
        busy = submitting, message = submitError, confirmLabel = if (submitting) strings.progressExporting else strings.actionExport
    )

    private fun backupExportAllowed(sessionGeneration: Long, authorized: Boolean): Boolean {
        if (submitting) return false
        submitError = ""
        if (!authorized || navigation.key != VaultSurfaceKeys.BACKUP_EXPORT_DIALOG || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return false
        }
        return true
    }

    fun beginBackupExport(sessionGeneration: Long, authorized: Boolean): PortableBackupExportRequest? {
        if (!backupExportAllowed(sessionGeneration, authorized)) return null
        val password = draft["backupPassword"].orEmpty()
        EncryptedExportInput.validationError(password, draft["backupConfirm"].orEmpty(), strings)?.let {
            submitError = it
            return null
        }
        draft = draft - setOf("backupPassword", "backupConfirm", "migrationPassword")
        return PortableBackupExportRequest(password, sessionGeneration, BackupExportMode.PASSWORD).also { pending = it }
    }

    fun beginBackupSnapshot(migrating: Boolean, sessionGeneration: Long, authorized: Boolean): PortableBackupExportRequest? {
        if (!backupExportAllowed(sessionGeneration, authorized)) return null
        val password = if (migrating) draft["migrationPassword"].orEmpty() else null
        draft = draft - setOf("backupPassword", "backupConfirm", "migrationPassword")
        if (password != null) EncryptedExportInput.validationError(password, password, strings)?.let {
            submitError = it
            return null
        }
        return PortableBackupExportRequest(password, sessionGeneration,
            if (migrating) BackupExportMode.MIGRATE_VAULT_COPY else BackupExportMode.FULL_VAULT_COPY).also { pending = it }
    }

    /** A successful completion permits offering the encrypted result to a file/share capability.
     * It does not claim that the user has saved the file; stale results must never be offered.
     */
    fun completeBackupExport(request: PortableBackupExportRequest, generated: Boolean, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (pending !== request) return PortableSubmitCompletion(false, false, "")
        val allowed = authorized
        val accepted = request.flow.complete(object : BackupExportAuthority {
            override fun generation() = sessionGeneration
            override fun authorized() = allowed && ownsSubmission(request)
        }, if (generated) null else EncryptedBackupExportFailure.EXPORT)
        val succeeded = accepted && request.flow.succeeded
        if (!accepted) {
            resetSubmission()
            return PortableSubmitCompletion(false, false, "")
        }
        request.discard()
        pending = null
        if (succeeded) {
            close()
            return PortableSubmitCompletion(true, true, "")
        }
        submitError = safeError ?: strings.backupWriteFailed
        return PortableSubmitCompletion(true, false, submitError)
    }

    /** Rendering snapshots are decorated by the same submit owner, not platform-local flags. */
    fun withSubmissionState(state: PortableSurfaceState): PortableSurfaceState {
        if (state.key !in PREFERENCE_OPERATIONS && state.key !in FILE_IMPORT_OPERATIONS && state.key !in EMAIL_EXPORT_OPERATIONS &&
            state.key != "automaticBackup" && state.key != "sshBossImport" && state.key != "sshBossExport" && state.key != "restore" && state.key != "passwordChange" && state.key != "editor" && state.key != "appearance" && state.key != "emailEditor" && state.key != "emailSettingsEdit" && state.key != "emailEdit" && state.key != "emailPasswordEdit" && state.key != "passwordCreate" && !state.key.startsWith("passwordEdit:")) return state
        return state.copy(busy = submitting && navigation.key == state.key,
            message = if (navigation.key == state.key && submitError.isNotEmpty()) submitError else state.message)
    }

    fun searchSurface(currentSelected: List<String>): PortableSurfaceState {
        val selected = if ("selectedIndices" in draft) preferences().searchSelection(draft["selectedIndices"].orEmpty()) else currentSelected
        return withSubmissionState(preferences().searchFields(selected))
    }

    fun beginPreferences(sessionGeneration: Long, authorized: Boolean, hasImportData: Boolean): PortablePreferenceRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        if (!authorized || operation !in PREFERENCE_OPERATIONS || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return null
        }
        val surfaces = preferences()
        val values = when (operation) {
            "cardLayout" -> surfaces.cardChanges(draft)
            "appearance" -> surfaces.appearanceChanges(draft)
            "backupRetention" -> surfaces.backupRetentionChanges(draft)
            else -> emptyMap()
        }
        if (values == null) {
            submitError = when (operation) {
                "appearance" -> strings.appearanceInvalid
                "backupRetention" -> strings.backupRetentionInvalid
                else -> strings.cardDisplayInvalid
            }
            return null
        }
        val selection = if (operation == "searchIncludes") surfaces.searchSelection(draft["selectedIndices"].orEmpty()) else emptyList()
        if (operation == "searchIncludes" && selection.isEmpty()) {
            submitError = surfaces.searchSelectionError
            return null
        }
        if (operation == "prefsConfirm" && !hasImportData) {
            submitError = strings.preferencesUnreadable
            return null
        }
        return PortablePreferenceRequest(operation, values, selection, sessionGeneration).also { pending = it }
    }

    /** Outcome is saved, invalid or failed. Imported count is meaningful only after a successful apply. */
    fun completePreferences(request: PortablePreferenceRequest, outcome: String, importedCount: Long,
                            sessionGeneration: Long, authorized: Boolean): PortablePreferenceCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortablePreferenceCompletion(false, false, "", false, false, false)
        val operation = request.operation
        if (outcome != "saved" || (operation == "prefsConfirm" && importedCount < 0)) {
            submitError = when (operation) {
                "cardLayout" -> if (outcome == "invalid") strings.cardDisplayInvalid
                    else strings.cardDisplaySaveFailed
                "appearance" -> if (outcome == "invalid") strings.appearanceInvalid
                    else strings.appearanceSaveFailed
                "prefsExportConfirm" -> strings.preferencesExportFailed
                "prefsConfirm" -> if (outcome == "invalid") strings.preferencesUnreadable
                    else strings.preferencesImportFailed
                "searchIncludes" -> strings.searchSettingsSaveFailed
                "backupRetention" -> if (outcome == "invalid") strings.backupRetentionInvalid
                    else surfaceStrings.preferences.settingSaveFailed
                else -> surfaceStrings.preferences.settingSaveFailed
            }
            return PortablePreferenceCompletion(true, false, submitError, false, false, false)
        }
        val message = when (operation) {
            "cardLayout" -> strings.cardLayoutUpdated
            "searchIncludes" -> preferences().searchSavedMessage
            "prefsConfirm" -> strings.settingsImported(importedCount)
            else -> ""
        }
        close()
        return PortablePreferenceCompletion(true, true, message,
            operation == "cardLayout" || operation == "prefsConfirm", operation == "prefsConfirm", operation == "prefsExportConfirm")
    }

    fun automaticBackupSurface(state: PortableAutomaticBackupState): PortableSurfaceState =
        withSubmissionState(PortableAutomaticBackupSurfaces().also { it.strings = surfaceStrings.automaticBackup }.settings(state, draft))

    fun automaticBackupActionAllowed(action: String, state: PortableAutomaticBackupState, sessionGeneration: Long,
                                     authorized: Boolean): Boolean = !submitting && authorized && navigation.key == "automaticBackup" &&
        navigation.generation == sessionGeneration && when (action) {
            "chooseFolder" -> !state.enabled
            "run" -> state.enabled && !state.workerBusy
            else -> false
        }

    fun beginAutomaticBackup(action: String, state: PortableAutomaticBackupState, sessionGeneration: Long,
                             authorized: Boolean): PortableAutomaticBackupRequest? {
        if (submitting) return null
        submitError = ""
        val password = draft["automaticPassword"].orEmpty()
        val confirmation = draft["automaticConfirmation"].orEmpty()
        clearBackupCredentials()
        if (!authorized || navigation.key != "automaticBackup" || navigation.generation != sessionGeneration || action !in setOf("enable", "disable")) {
            submitError = strings.automaticBackupReopen
            return null
        }
        if (action == "disable") return PortableAutomaticBackupRequest(action, true, 15, 10, "", sessionGeneration).also { pending = it }
        if (state.enabled || state.workerBusy) {
            submitError = strings.automaticBackupBusy
            return null
        }
        val minutes = (draft["automaticMinutes"] ?: state.minutes.toString()).toLongOrNull()
        val keep = (draft["automaticKeep"] ?: state.keep.toString()).toLongOrNull()
        val copy = draft["automaticVaultCopy"]?.let { it == "true" } ?: state.vaultCopy
        if (minutes == null || minutes !in 1..1440 || keep == null || keep !in 1..100) {
            submitError = strings.automaticBackupBounds
            return null
        }
        if (!copy && (password.length !in 1..PortableInputBounds.MAX_TEXT_CHARS || password != confirmation)) {
            submitError = strings.automaticBackupPasswords
            return null
        }
        return PortableAutomaticBackupRequest(action, copy, minutes, keep, if (copy) "" else password, sessionGeneration).also { pending = it }
    }

    fun completeAutomaticBackup(request: PortableAutomaticBackupRequest, succeeded: Boolean, enabled: Boolean,
                                sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!succeeded || enabled != (request.action == "enable") || (request.action == "enable" && !request.consumed)) {
            submitError = if (request.action == "disable") strings.automaticBackupRemovalFailed
                else strings.automaticBackupEnableFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        if (request.action == "disable") draft = draft - setOf("automaticMinutes", "automaticKeep", "automaticVaultCopy")
        return PortableSubmitCompletion(true, false, "")
    }

    fun bindFileImportSource(source: String, previewCount: Long = -1) {
        resetSubmission()
        fileSource = source
        filePreviewPassword = null
        filePreviewReady = navigation.key == "thunderbirdConfirm" && previewCount in 1..Int.MAX_VALUE.toLong()
        draft = draft - "previewCount"
        if (filePreviewReady) draft = draft + ("previewCount" to previewCount.toString())
    }

    fun beginFilePreview(source: String, hasData: Boolean, sessionGeneration: Long, authorized: Boolean): PortableFilePreviewRequest? {
        if (submitting) return null
        submitError = ""
        filePreviewPassword = null
        filePreviewReady = false
        val password = draft["password"].orEmpty()
        draft = draft - setOf("password", "previewCount")
        if (!authorized || !hasData || source.isEmpty() || source != fileSource || navigation.generation != sessionGeneration ||
            navigation.key !in setOf("fairEmailImport", "passwordImportChoice") || password.length > PortableInputBounds.MAX_TEXT_CHARS) {
            submitError = strings.fileImportReselect
            return null
        }
        filePreviewPassword = if (navigation.key == "fairEmailImport") password else null
        return PortableFilePreviewRequest(navigation.key, source, draft["passwordImportMode"] == "archive",
            filePreviewPassword, sessionGeneration).also { pending = it }
    }

    fun completeFilePreview(request: PortableFilePreviewRequest, count: Long, safeError: String?, source: String,
                            sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (pending !== request) return PortableSubmitCompletion(false, false, "")
        if (!acceptCompletion(request, sessionGeneration, authorized)) {
            filePreviewPassword = null
            filePreviewReady = false
            return PortableSubmitCompletion(false, false, "")
        }
        if (source != request.source || source != fileSource || count !in 1..Int.MAX_VALUE.toLong() ||
            (request.operation == "fairEmailImport" && !request.consumed)) {
            filePreviewPassword = null
            filePreviewReady = false
            submitError = safeError?.takeIf { it.isNotBlank() } ?: strings.fileImportReadFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        filePreviewReady = true
        draft = draft + ("previewCount" to count.toString())
        return PortableSubmitCompletion(true, false, "")
    }

    fun beginFileImport(sessionGeneration: Long, authorized: Boolean, hasData: Boolean, source: String): PortableFileImportRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        if (!authorized || operation !in FILE_IMPORT_OPERATIONS || navigation.generation != sessionGeneration) {
            filePreviewPassword = null
            filePreviewReady = false
            draft = draft - "previewCount"
            submitError = strings.vaultLockedOrBackgrounded
            return null
        }
        if (!hasData || source.isEmpty() || source != fileSource || !filePreviewReady) {
            filePreviewPassword = null
            filePreviewReady = false
            draft = draft - "previewCount"
            submitError = strings.fileImportReread
            return null
        }
        val password = filePreviewPassword?.takeIf { it.isNotEmpty() }
        filePreviewPassword = null
        filePreviewReady = false
        draft = if (operation == "thunderbirdConfirm") draft - "password" else draft - setOf("password", "previewCount")
        return PortableFileImportRequest(operation, draft["passwordImportMode"] == "archive", password, source,
            sessionGeneration).also { pending = it }
    }

    fun completeFileImport(request: PortableFileImportRequest, saved: Boolean, addedCount: Long, safeError: String?,
                           sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!saved || addedCount < 0) {
            if (request.operation == "thunderbirdConfirm") filePreviewReady = true else draft = draft - "previewCount"
            submitError = safeError?.takeIf { it.isNotBlank() } ?: fileImportError(request.operation)
            return PortableSubmitCompletion(true, false, submitError)
        }
        val summary = if (addedCount == 0L) strings.importNoNewEntries
            else strings.mergedEntries(addedCount)
        close()
        return PortableSubmitCompletion(true, true, summary)
    }

    private fun fileImportError(operation: String): String = when (operation) {
        "fairEmailImport" -> strings.fairEmailReadFailed
        "thunderbirdConfirm" -> strings.thunderbirdInvalid
        else -> strings.passwordFileImportFailed
    }

    fun otpFieldSurface(entryIndex: Long): PortableSurfaceState {
        val forms = operations()
        val state = if (navigation.key == "pinEdit") forms.pin(entryIndex, draft) else forms.counter(draft)
        return state.copy(busy = submitting, message = submitError, confirmLabel = if (submitting) strings.progressSaving else strings.actionSave)
    }

    fun beginOtpField(entryIndex: Long, entryMatches: Boolean, entryKind: String, sessionGeneration: Long,
                      authorized: Boolean): PortableOtpFieldRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        if (!authorized || operation !in setOf("pinEdit", "counterEdit") || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return null
        }
        val pinEdit = operation == "pinEdit"
        if (entryIndex < 0 || !entryMatches || entryKind != if (pinEdit) "MOTP" else "HOTP") {
            submitError = if (pinEdit) strings.pinStale
                else strings.counterStale
            return null
        }
        var counter = 0L
        val pin = if (pinEdit) draft["pin"] else null
        if (pinEdit) {
            if (pin == null || pin.length > PortableInputBounds.MAX_PIN_CHARS) {
                submitError = strings.pinSaveFailed
                return null
            }
        } else {
            val parsed = (draft["counter"] ?: "0").trim().toLongOrNull()
            if (parsed == null) {
                submitError = strings.counterNotANumber
                return null
            }
            if (!PortableOtpFieldInput.validCounter(parsed)) {
                submitError = strings.counterSaveFailed
                return null
            }
            counter = parsed
        }
        if (pinEdit) draft = draft - "pin"
        return PortableOtpFieldRequest(operation, entryIndex, counter, pin, sessionGeneration).also { pending = it }
    }

    fun completeOtpField(request: PortableOtpFieldRequest, saved: Boolean, safeError: String?,
                         sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!saved) {
            submitError = safeError ?: if (request.operation == "pinEdit") strings.pinSaveFailed else strings.counterSaveFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        val message = if (request.operation == "pinEdit") strings.pinUpdated else strings.counterUpdated
        close()
        return PortableSubmitCompletion(true, true, message)
    }

    fun openSshBossImport(generation: Long) {
        open("sshBossImport", generation, false)
    }

    fun sshBossImportSurface(keySelected: Boolean): PortableSurfaceState = withSubmissionState(sshBoss().importScreen(
        sshBossImportCandidates.orEmpty(), draft["selectedIndices"].orEmpty().split(','), keySelected,
        draft["sshBossPassword"].orEmpty(), ""))

    fun acceptsSshBossSource(sessionGeneration: Long, authorized: Boolean): Boolean = authorized && !submitting &&
        navigation.key == "sshBossImport" && navigation.generation == sessionGeneration

    fun invalidateSshBossRead(): Boolean {
        if (navigation.key != "sshBossImport" || submitting) return false
        sshBossImportCandidates = null
        draft = draft - "selectedIndices"
        submitError = ""
        return true
    }

    fun beginSshBossRead(hasFile: Boolean, keyByteCount: Long, sessionGeneration: Long,
                        authorized: Boolean): PortableSshBossReadRequest? {
        if (submitting) return null
        val password = draft["sshBossPassword"].orEmpty()
        draft = draft - setOf("sshBossPassword", "selectedIndices")
        sshBossImportCandidates = null
        submitError = ""
        if (!acceptsSshBossSource(sessionGeneration, authorized) || !hasFile) {
            submitError = strings.sshBossImportStale
            return null
        }
        if (keyByteCount !in 0..4096 || password.length > PortableInputBounds.MAX_TEXT_CHARS) {
            submitError = strings.sshBossOversized
            return null
        }
        return PortableSshBossReadRequest(password, sessionGeneration).also { pending = it }
    }

    fun completeSshBossRead(request: PortableSshBossReadRequest, candidates: List<PortableInterchangeCandidate>,
                           decoded: Boolean, sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!decoded || candidates.isEmpty() || candidates.withIndex().any { (index, candidate) ->
                candidate.index != index || candidate.kind !in setOf("SSH_KEY", "PASSWORD") }) {
            sshBossImportCandidates = null
            submitError = if (decoded && candidates.isEmpty()) strings.sshBossNothingFound
                else strings.sshBossReadFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        sshBossImportCandidates = candidates.toList()
        return PortableSubmitCompletion(true, false, "")
    }

    fun beginSshBossImport(candidateCount: Long, sessionGeneration: Long, authorized: Boolean): PortableSshBossImportRequest? {
        if (submitting) return null
        submitError = ""
        val candidates = sshBossImportCandidates
        val indices = draft["selectedIndices"].orEmpty().split(',').map { it.toIntOrNull() }
        val selected = candidates?.let { ImportSelectionPolicy.indices(indices, it.size) }
        if (!acceptsSshBossSource(sessionGeneration, authorized) || candidates == null || candidateCount != candidates.size.toLong() ||
            selected == null) {
            submitError = strings.sshBossImportSelectionMissing
            return null
        }
        return PortableSshBossImportRequest(selected.map { it.toString() }, sessionGeneration).also { pending = it }
    }

    fun completeSshBossImport(request: PortableSshBossImportRequest, saved: Boolean, addedCount: Long, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!saved || addedCount < 0) {
            submitError = safeError?.takeIf { it.isNotBlank() } ?: strings.sshBossImportFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        val summary = if (addedCount == 0L) strings.importNoNewEntries
            else strings.mergedEntries(addedCount)
        close()
        return PortableSubmitCompletion(true, true, summary)
    }

    fun openSshBossExport(candidates: List<PortableInterchangeCandidate>, revision: Long, generation: Long) {
        require(candidates.all { it.index >= 0 } && candidates.map { it.index }.distinct().size == candidates.size)
        open("sshBossExport", generation, false)
        sshBossExport = PortableSshBossExportSnapshot(candidates.filter { it.kind == "SSH_KEY" || it.kind == "PASSWORD" }, revision)
    }

    fun sshBossExportSurface(): PortableSurfaceState = withSubmissionState(sshBoss().exportScreen(
        sshBossExport?.candidates.orEmpty(), draft["selectedIndices"].orEmpty().split(','), draft))

    fun toggleSshBossExport(index: Long): Boolean {
        if (submitting || navigation.key != "sshBossExport" || sshBossExport?.candidates?.any { it.index.toLong() == index } != true) return false
        val selected = draft["selectedIndices"].orEmpty().split(',').filter { it.isNotEmpty() }.toMutableSet()
        if (!selected.remove(index.toString())) selected.add(index.toString())
        draft = draft + ("selectedIndices" to selected.joinToString(","))
        submitError = ""
        return true
    }

    fun beginSshBossExport(currentRevision: Long, eligibleIndices: List<String>, sessionGeneration: Long,
                          authorized: Boolean): PortableSshBossExportRequest? {
        if (submitting) return null
        submitError = ""
        val password = draft["sshBossExportPassword"].orEmpty()
        val confirmation = draft["sshBossExportConfirm"].orEmpty()
        draft = draft - setOf("sshBossExportPassword", "sshBossExportConfirm")
        val snapshot = sshBossExport
        if (!authorized || snapshot == null || navigation.key != "sshBossExport" || navigation.generation != sessionGeneration ||
            snapshot.revision != currentRevision) {
            submitError = strings.sshBossExportStaleSelection
            return null
        }
        val indices = draft["selectedIndices"].orEmpty().split(',').map { it.toIntOrNull() }
        val plain = draft["sshBossPlain"] == "true"
        val eligible = snapshot.candidates.map { it.index }.toSet().intersect(eligibleIndices.mapNotNull { it.toIntOrNull() }.toSet())
        val error = SshBossExportInput.validationError(indices, eligible, plain, password, confirmation, strings)
        if (error != null) {
            submitError = error
            return null
        }
        return PortableSshBossExportRequest(indices.map { it.toString() }, currentRevision, sessionGeneration, plain,
            if (plain) "" else password).also { pending = it }
    }

    fun completeSshBossExport(request: PortableSshBossExportRequest, generated: Boolean, safeError: String?, currentRevision: Long,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (currentRevision != request.revision || !generated) {
            submitError = if (currentRevision != request.revision) strings.sshBossExportStaleSelection
                else safeError?.takeIf { it.isNotBlank() } ?: strings.sshBossExportFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "")
    }

    fun openEmailExport(operation: String, choices: List<PortableEmailExportChoice>, revision: Long, generation: Long) {
        require(operation in EMAIL_EXPORT_OPERATIONS)
        require(choices.all { it.entryIndex >= 0 } && choices.map { it.entryIndex }.distinct().size == choices.size)
        open(operation, generation, false)
        emailExport = PortableEmailExportSnapshot(operation, choices.toList(), revision)
        draft = mapOf("selectedIndices" to CredentialExportChecklist.initialSelection(choices.size)
            .joinToString(",") { choices[it].entryIndex.toString() })
    }

    fun emailExportSurface(): PortableSurfaceState {
        val snapshot = emailExport
        val operation = snapshot?.operation ?: navigation.key
        return withSubmissionState(operations().emailExport(operation, snapshot?.choices.orEmpty(), draft["selectedIndices"]))
    }

    fun beginEmailExport(currentRevision: Long, eligibleIndices: List<String>, sessionGeneration: Long,
                         authorized: Boolean): PortableEmailExportRequest? {
        if (submitting) return null
        submitError = ""
        val snapshot = emailExport
        if (!authorized || snapshot == null || navigation.key != snapshot.operation || navigation.generation != sessionGeneration ||
            currentRevision != snapshot.revision) {
            submitError = strings.sshBossExportStale
            return null
        }
        val raw = draft["selectedIndices"].orEmpty()
        val indices = if (raw.isBlank()) emptyList() else raw.split(',').map { it.trim().toLongOrNull() }
        val allowed = snapshot.choices.map { it.entryIndex }.toSet()
        val eligible = eligibleIndices.mapNotNull { it.toLongOrNull() }.toSet()
        if (indices.isEmpty() || indices.any { it == null || it !in allowed || it !in eligible } || indices.distinct().size != indices.size) {
            submitError = if (snapshot.operation == "fairEmailExportSelect") strings.emailExportNoAccounts
                else strings.emailExportNoCredentials
            return null
        }
        return PortableEmailExportRequest(snapshot.operation, indices.map { it.toString() }, currentRevision,
            sessionGeneration).also { pending = it }
    }

    /** Selection is not serialization or disclosure consent. Consume the selection capability and
     * transfer it to the common, revision-bound plaintext confirmation owner before native reads. */
    fun confirmEmailExportSelection(request: PortableEmailExportRequest, currentRevision: Long,
                                    sessionGeneration: Long, authorized: Boolean): PlaintextExportConsent? {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return null
        if (currentRevision != request.revision) {
            submitError = strings.sshBossExportStale
            return null
        }
        val consent = PlaintextExportConsent(
            if (request.operation == "fairEmailExportSelect") PlaintextExportKind.EMAIL else PlaintextExportKind.THUNDERBIRD,
            sessionGeneration, currentRevision, request.indices.size)
        close()
        return consent
    }

    fun completeEmailExport(request: PortableEmailExportRequest, generated: Boolean, safeError: String?, currentRevision: Long,
                            sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (currentRevision != request.revision) {
            submitError = strings.sshBossExportStale
            return PortableSubmitCompletion(true, false, submitError)
        }
        if (!generated) {
            submitError = safeError ?: if (request.operation == "fairEmailExportSelect") strings.fairEmailWriteFailed
                else strings.thunderbirdWriteFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "")
    }

    fun restoreSurface(): PortableSurfaceState = withSubmissionState(operations().restore(draft))

    private fun restoreFormat(): String? {
        val format = draft["restoreFormat"] ?: "vault-copy"
        if (format !in setOf("auto", "vault-copy", "andotp")) {
            submitError = strings.backupFormatUnsupported
            return null
        }
        return format
    }

    fun beginRestorePreview(hasFile: Boolean, sessionGeneration: Long, authorized: Boolean): PortableRestorePreviewRequest? {
        if (submitting) return null
        submitError = ""
        val password = draft["password"].orEmpty()
        draft = draft - setOf("password", "previewCount")
        if (!authorized || navigation.key != "restore" || navigation.generation != sessionGeneration || !hasFile) {
            submitError = strings.restoreReselect
            return null
        }
        val format = restoreFormat() ?: return null
        if (password.length > PortableInputBounds.MAX_TEXT_CHARS || password.isEmpty()) {
            submitError = strings.backupPasswordInvalid
            return null
        }
        return PortableRestorePreviewRequest(format, password, sessionGeneration).also { pending = it }
    }

    fun completeRestorePreview(request: PortableRestorePreviewRequest, count: Long, safeError: String?,
                               sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (count <= 0 || count > Int.MAX_VALUE) {
            draft = draft - "previewCount"
            submitError = safeError ?: strings.backupReadFailed
            return PortableSubmitCompletion(true, false, submitError)
        }
        draft = draft + ("previewCount" to count.toString())
        return PortableSubmitCompletion(true, false, "")
    }

    fun beginRestore(hasFile: Boolean, previewReady: Boolean, sessionGeneration: Long, authorized: Boolean): PortableRestoreRequest? {
        if (submitting) return null
        submitError = ""
        draft = draft - "password"
        if (!authorized || navigation.key != "restore" || navigation.generation != sessionGeneration || !hasFile || !previewReady ||
            draft["previewCount"]?.toLongOrNull()?.let { it in 1..Int.MAX_VALUE.toLong() } != true) {
            draft = draft - "previewCount"
            submitError = strings.restoreRepreview
            return null
        }
        val format = restoreFormat() ?: return null
        val replace = draft["replace"] ?: "false"
        if (replace !in setOf("true", "false")) { submitError = strings.restoreModeMissing; return null }
        return PortableRestoreRequest(replace == "true", format, sessionGeneration).also { pending = it }
    }

    fun completeRestore(request: PortableRestoreRequest, saved: Boolean, addedCount: Long, resultCount: Long,
                        safeError: String?, sessionGeneration: Long, authorized: Boolean): PortableRestoreCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableRestoreCompletion(false, false, "", false, false)
        // The decoded ticket was consumed even when installation failed. Retry must preview again.
        draft = draft - "previewCount"
        if (!saved || addedCount < 0 || resultCount < 0 || addedCount > resultCount) {
            submitError = safeError ?: strings.restoreFailed
            return PortableRestoreCompletion(true, false, submitError, false, true)
        }
        val summary = if (request.replace) strings.restoredEntries(resultCount)
            else if (addedCount == 0L) strings.importNoNewEntries
            else strings.mergedEntries(addedCount)
        close()
        return PortableRestoreCompletion(true, true, summary, true, true)
    }

    fun rekeySurface(): PortableSurfaceState = withSubmissionState(operations().passwordChange(draft))

    fun beginRekey(sessionGeneration: Long, authorized: Boolean): PortableRekeyRequest? {
        if (submitting) return null
        submitError = ""
        val current = draft["current"].orEmpty()
        val next = draft["next"].orEmpty()
        val confirmation = draft["confirmation"].orEmpty()
        draft = draft - setOf("current", "next", "confirmation")
        if (!authorized || navigation.key != "passwordChange" || navigation.generation != sessionGeneration) {
            submitError = strings.vaultLockedOrBackgrounded
            return null
        }
        PortableRekeyInput.validationError(current, next, confirmation)?.let { submitError = it; return null }
        return PortableRekeyRequest(current, next, sessionGeneration).also { pending = it }
    }

    /** Only the immediate authority transition during the synchronous rekey handoff is expected.
     * The host still revokes all native hardware/backup capabilities on this transition.
     */
    fun preservesExecutingRekey(nextGeneration: Long): Boolean {
        val request = pending as? PortableRekeyRequest ?: return false
        return request.executing && request.generation < Long.MAX_VALUE && nextGeneration == request.generation + 1 &&
            navigation.key == request.surface && navigation.generation == request.generation
    }

    fun completeRekey(request: PortableRekeyRequest, outcome: String, safeError: String?, sessionGeneration: Long,
                      authorized: Boolean): PortableRekeyCompletion {
        if (pending !== request) return PortableRekeyCompletion(false, false, "", false)
        val unchanged = sessionGeneration == request.generation
        val transitioned = preservesExecutingRekey(sessionGeneration)
        val valid = navigation.key == request.surface && navigation.generation == request.generation &&
            when (outcome) {
                "saved" -> transitioned && authorized
                "uncertain" -> transitioned && !authorized
                else -> unchanged && authorized
            }
        request.discard()
        if (!valid) { resetSubmission(); return PortableRekeyCompletion(false, false, "", false) }
        pending = null
        if (outcome == "saved" || outcome == "uncertain") {
            val message = if (outcome == "uncertain") strings.rekeyRecovery else
                (safeError ?: strings.vaultPasswordUpdated) + strings.rekeyFollowUp
            close()
            return PortableRekeyCompletion(true, true, message, outcome == "saved")
        }
        submitError = safeError ?: strings.rekeyFailed
        return PortableRekeyCompletion(true, false, submitError, false)
    }

    fun beginEntry(editing: Boolean, entryIndex: Long, entryMatches: Boolean, revealed: Boolean, existingKind: String?,
                   defaultKind: String, sessionGeneration: Long, authorized: Boolean): PortableEntryRequest? {
        if (submitting) return null
        submitError = ""
        val values = draft
        draft = draft - setOf("secret", "pin", "hiddenLabel", "privateKey", "sshPassword")
        if (!authorized || navigation.key != "editor" || navigation.generation != sessionGeneration ||
            (editing && (entryIndex < 0 || !entryMatches || !revealed || existingKind == null))) {
            submitError = strings.entryEditorStale
            return null
        }
        val kind = values["type"] ?: defaultKind
        if (kind !in setOf("TOTP", "HOTP", "STEAM", "MOTP", "NOTE", "SSH_KEY")) {
            submitError = strings.entryTypeInvalid
            return null
        }
        when (com.fairuniversal.offlineotp.domain.EntryDraftEditPolicy.transitionFailure(
            if (editing) existingKind else null, kind, values["secret"].orEmpty())) {
            com.fairuniversal.offlineotp.domain.EntryKindTransitionFailure.UNSUPPORTED -> {
                submitError = strings.entryTypeOtpOnly; return null
            }
            com.fairuniversal.offlineotp.domain.EntryKindTransitionFailure.SECRET_REQUIRED -> {
                submitError = strings.entrySecretRequired; return null
            }
            null -> Unit
        }
        val fields = values.filterKeys { it in ENTRY_FIELDS }
        return PortableEntryRequest(!editing, entryIndex, kind, fields, values["thumbnail"].orEmpty().trim(),
            sessionGeneration).also { pending = it }
    }

    private fun completeEditor(request: PortableSubmitRequest, generation: Long, authorized: Boolean,
                               outcome: EditorSubmissionOutcome, invalid: String, failed: String,
                               success: String, safeError: String?): PortableSubmitCompletion {
        if (!acceptCompletion(request, generation, authorized)) return PortableSubmitCompletion(false, false, "")
        val completion = EditorSubmissionPresentation.completion(outcome, invalid, failed, success, safeError)
        if (completion.closeSurface) close() else submitError = completion.message
        return completion
    }

    fun completeEntry(request: PortableEntryRequest, saved: Boolean, safeError: String?, sessionGeneration: Long,
                      authorized: Boolean): PortableSubmitCompletion {
        return completeEditor(request, sessionGeneration, authorized, EditorSubmissionPresentation.outcome(saved),
            strings.entryFieldsInvalid, strings.entrySaveFailed,
            strings.entrySaved, safeError)
    }

    fun emailAccountSurface(editing: Boolean, catalog: List<String>): PortableSurfaceState =
        withSubmissionState(operations().emailAccount(draft, editing, catalog))

    fun beginEmailAccount(editing: Boolean, entryIndex: Long, entryMatches: Boolean, revealed: Boolean,
                          sessionGeneration: Long, authorized: Boolean): PortableEmailAccountRequest? {
        if (submitting) return null
        submitError = ""
        val fields = draft.filterKeys { it in EMAIL_ACCOUNT_FIELDS }
        draft = draft - setOf("inPass", "outPass")
        if (!authorized || navigation.key != "emailEditor" || navigation.generation != sessionGeneration ||
            (editing && (entryIndex < 0 || !entryMatches || !revealed))) {
            submitError = strings.emailEditorStale
            return null
        }
        if (listOf("inPort", "outPort").any { fields[it]?.trim()?.toIntOrNull()?.let { port -> port in 1..65535 } != true }) {
            submitError = strings.emailPortInvalid
            return null
        }
        if (listOf("inAuth", "outAuth").any { key ->
                val value = (fields[key] ?: "1").trim()
                value.length !in 1..10 || value.any { it !in '0'..'9' }
            }) {
            submitError = strings.emailAuthInvalid
            return null
        }
        val address = fields["address"].orEmpty().trim()
        if (fields.any { (key, value) -> value.length > if (key in setOf("inPass", "outPass", "inUser", "outUser"))
                PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS else PortableInputBounds.MAX_TEXT_CHARS } ||
            listOf("inHost", "outHost").any { fields[it].isNullOrBlank() } ||
            address.count { it == '@' } != 1 || address.startsWith('@') || address.endsWith('@') || address.any { it.isWhitespace() } ||
            (fields["inProto"] ?: "0").toIntOrNull() !in 0..1 ||
            listOf("inEnc", "outEnc").any { (fields[it] ?: "0").toIntOrNull() !in 0..2 }) {
            submitError = strings.emailFieldsInvalid
            return null
        }
        return PortableEmailAccountRequest(!editing, entryIndex, fields, draft["thumbnail"].orEmpty().trim(),
            sessionGeneration).also { pending = it }
    }

    fun completeEmailAccount(request: PortableEmailAccountRequest, outcome: String, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        return completeEditor(request, sessionGeneration, authorized, EditorSubmissionPresentation.outcome(outcome == "saved", outcome == "invalid"),
            strings.emailFieldsInvalid, strings.emailAccountSaveFailed,
            strings.emailAccountSaved, safeError)
    }

    fun emailSettingsSurface(): PortableSurfaceState = withSubmissionState(operations().emailSettings(draft))

    fun beginEmailSettings(entryIndex: Long, entryMatches: Boolean, revealed: Boolean, initial: PortableEmailSettingsDraft?,
                          sessionGeneration: Long, authorized: Boolean): PortableEmailSettingsRequest? {
        if (submitting) return null
        submitError = ""
        val values = draft
        draft = draft.filterKeys { !it.startsWith("addPass:") }
        if (!authorized || navigation.key != "emailSettingsEdit" || navigation.generation != sessionGeneration ||
            entryIndex < 0 || !entryMatches || !revealed || initial == null) {
            submitError = strings.emailEditorStale
            return null
        }
        val input = try { PortableEmailSettingsInput.merge(initial, values) } catch (_: IllegalArgumentException) {
            submitError = strings.emailSettingsFieldsFailed
            return null
        }
        return PortableEmailSettingsRequest(entryIndex, input, sessionGeneration).also { pending = it }
    }

    fun completeEmailSettings(request: PortableEmailSettingsRequest, outcome: String, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        return completeEditor(request, sessionGeneration, authorized, EditorSubmissionPresentation.outcome(outcome == "saved", outcome == "invalid"),
            strings.emailSettingsFieldsFailed, strings.emailSettingsSaveFailed,
            strings.emailSettingsSaved, safeError)
    }

    /**
     * The five per-entry surfaces: the action sheet, the details page, both copy pickers, the password
     * editor and the QR overlay. A host fills a [PortableEntrySummary] from its own store and draws what
     * comes back; the rows, their order, their conditions and their wording are the contract's.
     */
    fun entryActionsSurface(summary: PortableEntrySummary): PortableSurfaceState =
        withSubmissionState(operations().entryActions(summary))

    fun entryDetailsSurface(summary: PortableEntrySummary, secretsVisible: Boolean): PortableSurfaceState =
        withSubmissionState(operations().entryDetails(summary, secretsVisible))

    /**
     * The two hardware surfaces that change the vault's relationship with the key: enroll it as a
     * second way in and remove that enrollment. The reader, the transport and the FIDO call stay in
     * the host; it fills a [PortableHardwareSummary] here.
     */
    fun hardwareEnrollSurface(summary: PortableHardwareSummary): PortableSurfaceState =
        hardware().enroll(summary)

    fun hardwareRemoveSurface(summary: PortableHardwareSummary): PortableSurfaceState =
        hardware().remove(summary)

    /** The two hardware surfaces that move OATH material between the vault and the key. */
    fun hardwareOathSurface(summary: PortableHardwareSummary): PortableSurfaceState =
        hardware().oath(summary)

    fun hardwareSeedCopySurface(summary: PortableHardwareSummary): PortableSurfaceState =
        hardware().seedCopy(summary)

    /** A key this build does not answer, and the email editor's vanished entry: empty with a way out. */
    fun unsupportedSurface(key: String): PortableSurfaceState = operations().unsupported(key)

    fun staleEmailEditSurface(): PortableSurfaceState = operations().staleEmailEdit()

    /**
     * The four export prompts: preferences out, preferences in, plaintext browser passwords out and a
     * password archive out. The host counts, inspects and names; the rows and the words are here.
     */
    fun preferencesExportSurface(): PortableSurfaceState = exports().preferencesExport()

    fun preferencesImportSurface(summary: PortableExportSummary): PortableSurfaceState =
        withSubmissionState(exports().preferencesImport(summary))

    fun passwordExportSurface(summary: PortableExportSummary): PortableSurfaceState =
        withSubmissionState(exports().passwords(summary))

    fun archiveExportSurface(summary: PortableExportSummary): PortableSurfaceState =
        exports().archives(summary)

    /**
     * The two copy pickers. Named `select…` rather than `copy…` because Objective-C puts every method
     * whose name starts with `copy` in its `copy` family, and Kotlin/Native re-exports those under a
     * different Swift name: the iOS host called `copySelectSurface(summary:)` and the compiler
     * answered "value of type 'PortableVaultController' has no member 'copySelectSurface'". The
     * surface *keys* (`copySelect:…`) still start with it; those are values, not selectors.
     */
    fun selectCopySurface(summary: PortableEntrySummary): PortableSurfaceState =
        withSubmissionState(operations().copySelect(summary))

    fun selectPasswordCopySurface(summary: PortableEntrySummary): PortableSurfaceState =
        withSubmissionState(operations().copyPasswordSelect(summary))

    fun passwordEditSurface(summary: PortableEntrySummary, catalog: List<String>): PortableSurfaceState =
        withSubmissionState(operations().passwordEdit(draft, summary, catalog))

    fun qrSurface(payload: String, matrixSize: Int, matrixBits: String, key: String = VaultSurfaceKeys.QR): PortableSurfaceState =
        withSubmissionState(operations().qr(payload, matrixSize, matrixBits, key))

    /**
     * The add/edit OTP / note / SSH-key surface. The form's values are already in [draft]; the host supplies
     * only what it alone knows: whether this is the edit form, the artwork catalogue, and the QR matrix when
     * the form is showing one.
     */
    fun manualEntrySurface(editing: Boolean, catalog: List<String>, canShowQr: Boolean = false,
                           qrSize: Int = 0, qrBits: String = ""): PortableSurfaceState =
        withSubmissionState(operations().manualEntry(draft, editing, catalog, canShowQr, qrSize, qrBits))

    fun emailEditSurface(initial: PortableEmailEditDraft, catalog: List<String>): PortableSurfaceState =
        withSubmissionState(operations().emailEdit(initial, draft, catalog))

    fun beginEmailEdit(entryIndex: Long, entryMatches: Boolean, revealed: Boolean, initial: PortableEmailEditDraft?,
                      sessionGeneration: Long, authorized: Boolean): PortableEmailEditRequest? {
        if (submitting) return null
        submitError = ""
        val values = draft
        // Every field may contain private imported extensions, not just a field named password.
        draft = draft.filterKeys { !it.startsWith("acctVal:") && !it.startsWith("idVal:") }
        if (!authorized || navigation.key != "emailEdit" || navigation.generation != sessionGeneration ||
            entryIndex < 0 || !entryMatches || !revealed || initial == null) {
            submitError = strings.emailEditorStale
            return null
        }
        if (initial.identities.size !in 1..PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES ||
            initial.account.size > 32768 || initial.identities.any { it.size > 32768 }) {
            submitError = strings.emailEntryInvalid
            return null
        }
        val allowed = initial.account.indices.map { "acctVal:$it" }.toSet() +
            initial.identities.flatMapIndexed { i, fields -> fields.indices.map { "idVal:$i:$it" } }
        if (values.keys.any { (it.startsWith("acctVal:") || it.startsWith("idVal:")) && it !in allowed } ||
            values.filterKeys { it in allowed }.values.any { it.length > PortableInputBounds.MAX_EMAIL_BYTES }) {
            submitError = strings.emailEntryInvalid
            return null
        }
        fun fields(source: List<PortableEmailField>, prefix: String): List<PortableEmailField> {
            var result = source.toList()
            for (index in source.indices) values["$prefix$index"]?.let {
                result = PortableEmailField.updated(result, index, it)
            }
            return result
        }
        val input = initial.copy(issuer = values["issuer"] ?: initial.issuer,
            label = values["label"] ?: initial.label, hiddenLabel = values["hiddenLabel"] ?: initial.hiddenLabel,
            thumbnail = values["thumbnail"] ?: initial.thumbnail,
            account = fields(initial.account, "acctVal:"),
            identities = initial.identities.mapIndexed { i, fields -> fields(fields, "idVal:$i:") })
        return PortableEmailEditRequest(entryIndex, input, sessionGeneration).also { pending = it }
    }

    fun completeEmailEdit(request: PortableEmailEditRequest, outcome: String, safeError: String?,
                         sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        return completeEditor(request, sessionGeneration, authorized, EditorSubmissionPresentation.outcome(outcome == "saved", outcome == "invalid"),
            strings.emailEntryInvalid, strings.emailEntrySaveFailed,
            strings.emailEntrySaved, safeError)
    }

    fun emailPasswordSurface(): PortableSurfaceState =
        withSubmissionState(operations().emailPasswords(draft["identityCount"].orEmpty()))

    fun beginEmailPasswords(entryIndex: Long, entryMatches: Boolean, revealed: Boolean, identityCount: Int,
                            sessionGeneration: Long, authorized: Boolean): PortableEmailPasswordsRequest? {
        if (submitting) return null
        submitError = ""
        val incoming = draft["inPass"].orEmpty()
        val outgoingFields = draft.filterKeys { it.startsWith("outPass:") }
        draft = draft.filterKeys { it != "inPass" && !it.startsWith("outPass:") }
        if (!authorized || navigation.key != "emailPasswordEdit" || navigation.generation != sessionGeneration ||
            entryIndex < 0 || !entryMatches || !revealed || identityCount !in 1..PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES) {
            submitError = strings.emailEditorStale
            return null
        }
        val outgoing = List(identityCount) { outgoingFields["outPass:$it"].orEmpty() }
        if (incoming.length > PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS ||
            outgoing.any { it.length > PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS } ||
            outgoingFields.keys.any { key -> (0 until identityCount).none { key == "outPass:$it" } }) {
            submitError = strings.emailCredentialsInvalid
            return null
        }
        return PortableEmailPasswordsRequest(entryIndex, incoming, outgoing, sessionGeneration).also { pending = it }
    }

    fun completeEmailPasswords(request: PortableEmailPasswordsRequest, outcome: String, safeError: String?,
                               sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        return completeEditor(request, sessionGeneration, authorized, EditorSubmissionPresentation.outcome(outcome == "saved", outcome == "invalid"),
            strings.emailCredentialsSaveFailed, strings.emailCredentialsRetained,
            strings.emailCredentialsSaved, safeError)
    }

    private fun releasePasswordDraft() {
        draft = draft.filterKeys { it != "password" && !it.startsWith("pwColVal:") }
    }

    fun beginPasswordEntry(entryIndex: Long, entryMatches: Boolean, revealed: Boolean,
                           sessionGeneration: Long, authorized: Boolean): PortablePasswordEntryRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        val creating = operation == "passwordCreate"
        val fields = draft.filterKeys { it in setOf("issuer", "label", "url", "username", "password", "note") ||
            it.startsWith("pwColVal:") }
        releasePasswordDraft()
        if (!authorized || (!creating && !operation.startsWith("passwordEdit:")) || navigation.generation != sessionGeneration) {
            submitError = if (creating) strings.vaultLocked
                else strings.entryEditorStale
            return null
        }
        if (!creating && (entryIndex < 0 || !entryMatches || !revealed)) {
            submitError = strings.entryEditorStale
            return null
        }
        if (creating && fields["password"].isNullOrEmpty()) {
            submitError = strings.passwordEmpty
            return null
        }
        if (creating && listOf("issuer", "url", "username").all { fields[it].isNullOrBlank() }) {
            submitError = strings.passwordFieldsMissing
            return null
        }
        return PortablePasswordEntryRequest(operation, creating, entryIndex, fields,
            draft["thumbnail"].orEmpty().trim(), sessionGeneration).also { pending = it }
    }

    fun completePasswordEntry(request: PortablePasswordEntryRequest, outcome: String, safeError: String?,
                              sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        return completeEditor(request, sessionGeneration, authorized, EditorSubmissionPresentation.outcome(outcome == "saved", outcome == "invalid"),
            if (request.creating) strings.passwordAddFailed else strings.passwordUpdateEmpty, if (request.creating) strings.passwordAddFailed else strings.passwordSaveFailed,
            if (request.creating) strings.passwordEntryAdded else strings.passwordEntryUpdated, safeError)
    }

    fun draftSnapshot(): Map<String, String> = draft.toMap()

    fun replaceDraft(values: Map<String, String>) {
        resetSubmission()
        filePreviewPassword = null
        filePreviewReady = false
        draft = values.toMap()
    }

    fun clearBackupCredentials() {
        draft = draft - setOf("automaticPassword", "automaticConfirmation")
    }

    /** Global confirmation epoch policy for portable surfaces. Operation-specific owners still
     * recheck entry identity and native storage authority immediately before effects. */
    fun confirmSurfaceAdmission(sessionGeneration: Long): PortableSubmitCompletion {
        val guarded = navigation.key in CURRENT_SESSION_CONFIRMATIONS || navigation.key.startsWith("passwordEdit:")
        return if (guarded && navigation.generation != sessionGeneration)
            PortableSubmitCompletion(false, true, strings.confirmationSessionChanged)
        else PortableSubmitCompletion(true, false, "")
    }

    /** Entry-only subnavigation has no native worker cleanup. The common editor policy decides
     * whether draft references survive the child; native entry identity is still checked at use. */
    fun openEditorChild(action: EntryEditorAction, entryIndex: Long, entryMatches: Boolean,
                        sessionGeneration: Long, authorized: Boolean): Boolean {
        if (submitting || !authorized || !entryMatches || entryIndex < 0 || navigation.generation != sessionGeneration) return false
        val kind = activeEditorKind ?: return false
        val transition = EntryEditorTransitions.resolve(kind, action) ?: return false
        val child = when (action) {
            EntryEditorAction.DETAILS -> "details:$entryIndex"
            EntryEditorAction.QR -> VaultSurfaceKeys.QR_FROM_EDIT
            EntryEditorAction.DELETE -> VaultSurfaceKeys.DELETE
            else -> return false
        }
        val parent = if (transition.retainEditor) RetainedEditor(navigation.key, child, sessionGeneration, draft.toMap()) else null
        open(child, sessionGeneration, false)
        retainedEditor = parent
        return true
    }

    fun returnFromEditorChild(entryMatches: Boolean, sessionGeneration: Long, authorized: Boolean): Boolean {
        val parent = retainedEditor ?: return false
        retainedEditor = null // Consume even when entry/session currency was lost.
        if (!authorized || !entryMatches || submitting || parent.generation != sessionGeneration ||
            navigation.generation != sessionGeneration || navigation.key != parent.child) return false
        open(parent.key, parent.generation, false)
        draft = parent.values
        return true
    }

    /** Native cleanup effects must execute before publishing a transition. */
    fun open(key: String, generation: Long, keepDraft: Boolean) {
        retainedEditor = null
        resetSubmission()
        filePreviewPassword = null
        filePreviewReady = false
        fileSource = null
        emailExport = null
        sshBossExport = null
        sshBossImportCandidates = null
        if (!keepDraft) draft = emptyMap()
        navigation.open(key, generation)
    }

    fun close() {
        retainedEditor = null
        resetSubmission()
        filePreviewPassword = null
        filePreviewReady = false
        fileSource = null
        emailExport = null
        sshBossExport = null
        sshBossImportCandidates = null
        draft = emptyMap()
        navigation.close()
    }

    /** Action rows cycle the same options the common editor exposes. Native hosts supply only
     * their fallback model kind; they do not own ordering, wrapping or draft mutation. */
    fun cycleEditorOption(action: String, fallbackKind: String, sessionGeneration: Long, authorized: Boolean): Boolean {
        if (submitting || !authorized || navigation.generation != sessionGeneration) return false
        val field: String
        val options: List<String>
        val fallback: String
        when (action) {
            "type" -> {
                if (navigation.key != VaultSurfaceKeys.EDITOR) return false
                field = "type"
                options = com.fairuniversal.offlineotp.domain.EntryDraftCodec().offerableKinds()
                fallback = fallbackKind
            }
            "emailCycleProto", "emailCycleInEnc", "emailCycleOutEnc" -> {
                if (navigation.key != VaultSurfaceKeys.EMAIL_EDITOR) return false
                field = when (action) { "emailCycleProto" -> "inProto"; "emailCycleInEnc" -> "inEnc"; else -> "outEnc" }
                options = if (action == "emailCycleProto") listOf("0", "1") else listOf("0", "1", "2")
                fallback = "0"
            }
            else -> return false
        }
        val current = draft[field].orEmpty().ifEmpty { fallback }
        val position = options.indexOf(current).takeIf { it >= 0 } ?: options.indexOf(fallback).coerceAtLeast(0)
        draft = draft + (field to options[(position + 1) % options.size])
        submitError = ""
        return true
    }

    fun change(field: String, value: String, active: Boolean, hardwareBusy: Boolean): PortableFormChange {
        val surface = navigation.key
        if (!active || (pending?.surface == surface)) return PortableFormChange(false, false)
        if ((surface == "sshBossExport" && field == "sshBossSelectedIndices") ||
            (surface == "sshBossImport" && field == "sshBossImportSelected")) {
            draft = draft + ("selectedIndices" to value)
            submitError = ""
            return PortableFormChange(true, false)
        }
        if (surface == "sshBossExport" && field in setOf("sshBossExportPassword", "sshBossExportConfirm", "sshBossPlain")) {
            if (field == "sshBossPlain" && value !in setOf("true", "false")) return PortableFormChange(false, false)
            draft = draft + (field to value)
            submitError = ""
            return PortableFormChange(true, false)
        }
        // Changing backup mode cancels credential work even when no new value is published.
        val invalidate = surface == "automaticBackup" && field == "automaticVaultCopy"
        if (invalidate) clearBackupCredentials()
        if (surface == "hardwareSeedCopy" && hardwareBusy) {
            return PortableFormChange(false, invalidate)
        }
        val accepted = surface in EDITABLE || surface.startsWith("passwordEdit:")
        if (accepted) {
            submitError = ""
            if (surface == "emailSettingsEdit" && field == "addedCount") {
                value.toIntOrNull()?.takeIf { it in 0..PortableInputBounds.MAX_EMAIL_IDENTITIES }?.let { count ->
                    draft = draft.filterKeys { key ->
                        val addedField = key.substringBefore(':') in setOf("addName", "addAddr", "addHost", "addPort",
                            "addEnc", "addUser", "addAuth", "addPass")
                        !addedField || key.substringAfter(':', "").toIntOrNull()?.let { it in 0 until count } == true
                    }
                }
            }
            if ((surface == "fairEmailImport" && field == "password") || (surface == "passwordImportChoice" && field == "passwordImportMode")) {
                filePreviewPassword = null
                filePreviewReady = false
                draft = draft - "previewCount"
            }
            if (surface == "sshBossImport" && field == "sshBossPassword") invalidateSshBossRead()
            if (surface == "restore" && field in setOf("restoreFormat", "password")) draft = draft - "previewCount"
            if (surface == "sshBossExport" && field == "sshBossPlain") draft = draft - setOf("sshBossExportPassword", "sshBossExportConfirm")
            draft = draft + (field to value)
        }
        return PortableFormChange(accepted, invalidate,
            accepted && surface == "restore" && field in setOf("restoreFormat", "password"))
    }

    private companion object {
        val ENTRY_FIELDS = setOf("issuer", "label", "hiddenLabel", "secret", "digits", "period", "counter", "algorithm", "pin",
            "publicKey", "privateKey", "sshHost", "sshPort", "sshUsername", "sshPassword", "clearHiddenLabel", "clearPin", "clearSshPassword")
        val EMAIL_ACCOUNT_FIELDS = setOf("name", "address", "inProto", "inHost", "inPort", "inEnc", "inAuth", "inUser", "inPass",
            "outHost", "outPort", "outEnc", "outAuth", "outUser", "outPass")
        val EMAIL_EXPORT_OPERATIONS = setOf("fairEmailExportSelect", "thunderbirdExportSelect")
        val FILE_IMPORT_OPERATIONS = setOf("fairEmailImport", "thunderbirdConfirm", "passwordImportChoice")
        val PREFERENCE_OPERATIONS = setOf("cardLayout", "appearance", "searchIncludes", "backupRetention", "prefsExportConfirm", "prefsConfirm")
        val EDITABLE = setOf(
            "editor", "appearance", "emailEditor", "emailEdit", "passwordCreate", "emailPasswordEdit", "emailSettingsEdit",
            "backups", "backupExportDialog", "biometricEnable", "restore", "hardwareOath", "hardwareSeedCopy",
            "hardwareEnroll", "automaticBackup", "autoLock", "passwordChange", "pinEdit", "counterEdit",
            "uriImport", "sshBossImport", "sshBossExport", "fairEmailImport", "fairEmailExportSelect",
            "thunderbirdExportSelect", "cardLayout", "searchIncludes", "backupRetention", "passwordImportChoice", "thumbnailEdit"
        )
    }
}

/** Explicit effects avoid callbacks crossing the native ABI. Values are operation-scoped snapshots. */
class PortableFormChange(
    val accepted: Boolean,
    val invalidateCredentialWork: Boolean,
    val invalidatesRestorePreview: Boolean = false
)

/** A single pending slot binds every operation to its form, session and object identity. */
sealed class PortableSubmitRequest protected constructor(internal val surface: String, internal val generation: Long) {
    internal open fun discard() {}
    override fun toString(): String = "PortableSubmitRequest(redacted)"
}

/** Validated settings request; never contains form credentials. */
class PortableAutoLockRequest internal constructor(val seconds: Long, val relockOnBackground: Boolean,
                                                  generation: Long) : PortableSubmitRequest("autoLock", generation)
class PortableSubmitCompletion(val accepted: Boolean, val closeSurface: Boolean, val message: String)

/** Credential handoff is single-use. Clearing drops references; immutable strings cannot be wiped. */
class PortableBiometricRequest internal constructor(password: String, generation: Long) : PortableSubmitRequest("biometricEnable", generation) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}

/** The synchronous capability checks identity before mutation; this request is not write authority. */
class PortableDeleteRequest internal constructor(val entryIndex: Long, generation: Long) : PortableSubmitRequest("delete", generation)
class PortableDeleteSubmission(val request: PortableDeleteRequest?, val message: String, val closeSurface: Boolean)

class PortableArtworkRequest internal constructor(val entryIndex: Long, val name: String,
                                                 generation: Long) : PortableSubmitRequest("thumbnailEdit", generation)
class PortableArtworkSubmission(val request: PortableArtworkRequest?, val message: String, val closeSurface: Boolean)

enum class BackupExportMode { PASSWORD, FULL_VAULT_COPY, MIGRATE_VAULT_COPY }

class PortableBackupExportRequest internal constructor(password: String?, generation: Long, val mode: BackupExportMode) : PortableSubmitRequest("backupExportDialog", generation) {
    internal val flow = EncryptedBackupExportFlow(generation)
    private var password: String? = password
    init {
        // The controller has already admitted this exact surface/session. Common lifecycle starts
        // before the native capability may take credentials or generate an export.
        val authority = object : BackupExportAuthority {
            override fun generation() = this@PortableBackupExportRequest.generation
            override fun authorized() = true
        }
        check(flow.begin(authority) && flow.prepared(authority))
    }
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null; flow.close() }
}

/**
 * Only whitelisted settings and selection identifiers enter this request, not arbitrary drafts.
 *
 * It carries no "don't show this again" answer: the one hideable surface that asked for one was the
 * token-usage notice, deleted with the sort menu.
 */
class PortablePreferenceRequest internal constructor(val operation: String, val values: Map<String, String>,
    val selection: List<String>, generation: Long) : PortableSubmitRequest(operation, generation) {
    /**
     * The name the settings export is saved under. A mirror of `ExportFileNames.PREFERENCES` in
     * `:shared-domain`: this module states no engine dependency, so the string is repeated here rather
     * than imported, and `scripts/tests/test_cross_build_second_pass.py` fails if the two disagree.
     */
    val exportFilename: String get() = "offlineotp-preferences.json"
}
class PortablePreferenceCompletion(val accepted: Boolean, val closeSurface: Boolean, val message: String,
    val refreshDisplay: Boolean, val clearImport: Boolean, val offerExport: Boolean)

class PortableFileImportRequest internal constructor(val operation: String, val archive: Boolean,
    password: String?, val source: String, val authority: Long) : PortableSubmitRequest(operation, authority) {
    private var password: String? = password
    val filename: String get() = "passwords.csv"
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}

class PortableOtpFieldRequest internal constructor(val operation: String, val entryIndex: Long, val counter: Long,
    pin: String?, generation: Long) : PortableSubmitRequest(operation, generation) {
    private var pin: String? = pin
    fun takePin(): String? = pin.also { pin = null }
    internal override fun discard() { pin = null }
}

/** Shared form admission; the record codec independently enforces the same numeric bound. */
object PortableOtpFieldInput {
    fun validCounter(value: Long): Boolean = value >= 0 && value < Long.MAX_VALUE
    fun validCounterText(raw: String): Boolean = raw.trim().toLongOrNull()?.let(::validCounter) == true
}

/** Includes potentially secret foreign-column values. Never log or retain the consumed snapshot. */
class PortablePasswordEntryRequest internal constructor(operation: String, val creating: Boolean, val entryIndex: Long,
    fields: Map<String, String>, val thumbnail: String, generation: Long) : PortableSubmitRequest(operation, generation) {
    private var fields: Map<String, String>? = fields.toMap()
    fun takeFields(): Map<String, String>? = fields.also { fields = null }
    internal override fun discard() { fields = null }
}

/** Credential material is released on handoff, cancellation or completion; never log it. */
class PortableEmailPasswordsRequest internal constructor(val entryIndex: Long, incoming: String,
    outgoing: List<String>, generation: Long) : PortableSubmitRequest("emailPasswordEdit", generation) {
    private var credentials: PortableEmailPasswordDraft? = PortableEmailPasswordDraft(incoming, outgoing.toList())
    fun takeCredentials(): PortableEmailPasswordDraft? = credentials.also { credentials = null }
    internal override fun discard() { credentials = null }
}

/** A full email record can contain credentials in arbitrary imported fields. */
class PortableEmailEditRequest internal constructor(val entryIndex: Long, input: PortableEmailEditDraft,
    generation: Long) : PortableSubmitRequest("emailEdit", generation) {
    private var input: PortableEmailEditDraft? = input
    fun takeInput(): PortableEmailEditDraft? = input.also { input = null }
    internal override fun discard() { input = null }
}

class PortableEmailSettingsRequest internal constructor(val entryIndex: Long, input: PortableEmailSettingsDraft,
    generation: Long) : PortableSubmitRequest("emailSettingsEdit", generation) {
    private var input: PortableEmailSettingsDraft? = input
    fun takeInput(): PortableEmailSettingsDraft? = input.also { input = null }
    internal override fun discard() { input = null }
}

class PortableEmailAccountRequest internal constructor(val creating: Boolean, val entryIndex: Long,
    fields: Map<String, String>, val thumbnail: String,
    generation: Long) : PortableSubmitRequest("emailEditor", generation) {
    private var fields: Map<String, String>? = fields.toMap()
    fun takeFields(): Map<String, String>? = fields.also { fields = null }
    internal override fun discard() { fields = null }
}

class PortableEntryRequest internal constructor(val creating: Boolean, val entryIndex: Long, val kind: String,
    fields: Map<String, String>, val thumbnail: String,
    generation: Long) : PortableSubmitRequest("editor", generation) {
    private var fields: Map<String, String>? = fields.toMap()
    fun takeFields(): Map<String, String>? = fields.also { fields = null }
    internal override fun discard() { fields = null }
}

class PortableEmailExportChoice(val entryIndex: Long, val issuer: String, val label: String) {
    override fun toString() = "PortableEmailExportChoice(redacted)"
}
private class PortableEmailExportSnapshot(val operation: String, val choices: List<PortableEmailExportChoice>, val revision: Long)
class PortableEmailExportRequest internal constructor(val operation: String, val indices: List<String>, val revision: Long,
    val authority: Long) : PortableSubmitRequest(operation, authority)

private class PortableSshBossExportSnapshot(val candidates: List<PortableInterchangeCandidate>, val revision: Long)
class PortableSshBossExportRequest internal constructor(val indices: List<String>, val revision: Long,
    val authority: Long, val plainText: Boolean, password: String) : PortableSubmitRequest("sshBossExport", authority) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}

class PortableSshBossReadRequest internal constructor(password: String, val authority: Long) : PortableSubmitRequest("sshBossImport", authority) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}
class PortableSshBossImportRequest internal constructor(val indices: List<String>, val authority: Long) : PortableSubmitRequest("sshBossImport", authority)

class PortableFilePreviewRequest internal constructor(val operation: String, val source: String, val archive: Boolean,
    password: String?, val authority: Long) : PortableSubmitRequest(operation, authority) {
    private var password: String? = password
    internal var consumed = false
        private set
    fun takePassword(): String? = password.also { password = null; consumed = true }
    internal override fun discard() { password = null }
}

class PortableAutomaticBackupRequest internal constructor(val action: String, val vaultCopy: Boolean, val minutes: Long,
    val keep: Long, password: String, val authority: Long) : PortableSubmitRequest("automaticBackup", authority) {
    private var password: String? = password
    internal var consumed = false
        private set
    fun takePassword(): String? = password.also { password = null; if (it != null) consumed = true }
    internal override fun discard() { password = null }
}

private val CURRENT_SESSION_CONFIRMATIONS = setOf(
    VaultSurfaceKeys.PASSWORD_CHANGE, VaultSurfaceKeys.AUTO_LOCK, VaultSurfaceKeys.PREFS_EXPORT_CONFIRM,
    VaultSurfaceKeys.PREFS_CONFIRM, VaultSurfaceKeys.RESTORE, VaultSurfaceKeys.BACKUP_EXPORT_DIALOG,
    VaultSurfaceKeys.EDITOR, VaultSurfaceKeys.PASSWORD_CREATE, VaultSurfaceKeys.EMAIL_EDITOR,
    VaultSurfaceKeys.EMAIL_EDIT, VaultSurfaceKeys.EMAIL_PASSWORD_EDIT, VaultSurfaceKeys.EMAIL_SETTINGS_EDIT,
    VaultSurfaceKeys.DELETE, VaultSurfaceKeys.PIN_EDIT, VaultSurfaceKeys.COUNTER_EDIT,
    VaultSurfaceKeys.BIOMETRIC_ENABLE, VaultSurfaceKeys.URI_IMPORT, VaultSurfaceKeys.MIGRATION_REVIEW,
    VaultSurfaceKeys.FAIR_EMAIL_IMPORT,
    VaultSurfaceKeys.FAIR_EMAIL_EXPORT_SELECT, VaultSurfaceKeys.THUNDERBIRD_EXPORT_SELECT,
    VaultSurfaceKeys.THUNDERBIRD_CONFIRM, VaultSurfaceKeys.CARD_LAYOUT, VaultSurfaceKeys.SEARCH_INCLUDES,
    VaultSurfaceKeys.PASSWORD_IMPORT_CHOICE, VaultSurfaceKeys.THUMBNAIL_EDIT, VaultSurfaceKeys.APPEARANCE
)
