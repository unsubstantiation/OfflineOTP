package com.fairuniversal.offlineotp.ui.portable

/** Portable presentation decisions. Hosts execute effects; this does not authorize vault mutations.
 * Drafts may contain credentials: snapshots must not be logged or retained by renderers.
 * Clearing releases references, not physically wipes immutable strings. Confined to the presentation thread.
 */
class PortableVaultController {
    val navigation = PortableSurfaceNavigation()
    private var draft: Map<String, String> = emptyMap()
    private var pending: PortableSubmitRequest? = null
    private var filePreviewPassword: String? = null
    private var filePreviewReady = false
    private var fileSource: String? = null
    private var linScpImportCandidates: List<PortableInterchangeCandidate>? = null
    private var linScpExport: PortableLinScpExportSnapshot? = null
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
        VaultPreferenceSurfaces().autoLock(currentSeconds, currentRelock, draft).copy(
            busy = submitting, message = submitError, confirmLabel = if (submitting) "Saving…" else "Save"
        )

    fun beginAutoLock(currentRelock: Boolean, sessionGeneration: Long, authorized: Boolean): PortableAutoLockRequest? {
        if (submitting) return null
        submitError = ""
        if (!authorized || navigation.key != "autoLock" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        val seconds = draft["seconds"]?.toLongOrNull()
        if (seconds == null || seconds < 0) {
            submitError = "Enter a delay of zero or more seconds."
            return null
        }
        if (seconds > Int.MAX_VALUE) {
            submitError = "Choose a valid auto-lock delay."
            return null
        }
        val relock = draft["relockOnBackground"] ?: currentRelock.toString()
        if (relock != "true" && relock != "false") {
            submitError = "Choose a valid background lock policy."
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
            return PortableSubmitCompletion(true, true, "Auto-lock settings updated.")
        }
        submitError = if (outcome == "invalid") "Choose a valid auto-lock delay."
            else "The auto-lock settings could not be saved. The previous lock policy is still active."
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun biometricSurface(): PortableSurfaceState = VaultOperationSurfaces().biometricEnable(draft).copy(
        busy = submitting, message = submitError, confirmLabel = if (submitting) "Enabling…" else "Enable"
    )

    fun beginBiometric(sessionGeneration: Long, authorized: Boolean): PortableBiometricRequest? {
        if (submitting) return null
        submitError = ""
        if (!authorized || navigation.key != "biometricEnable" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        // Presence, not non-emptiness, matches the credential service's admission contract.
        val password = draft["password"]
        if (password == null) {
            submitError = "Quick unlock could not be enabled."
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
            return PortableSubmitCompletion(true, true, "Quick unlock enabled.")
        }
        submitError = safeError ?: "Quick unlock could not be enabled."
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun tagsSurface(entryTags: List<List<String>>): PortableSurfaceState =
        VaultOperationSurfaces().tags(entryTags, draft).copy(
            busy = submitting, message = submitError, confirmLabel = if (submitting) "Saving…" else "Save"
        )

    fun beginTags(entryIndex: Long, entryMatches: Boolean, sessionGeneration: Long,
                  authorized: Boolean): PortableTagsRequest? {
        if (submitting) return null
        submitError = ""
        if (!authorized || navigation.key != "tagEdit" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        val raw = draft["tags"]
        if (entryIndex < 0 || !entryMatches || raw == null) {
            submitError = "The entry changed or no tags were entered."
            return null
        }
        // Match comma/newline splitting. Keep whitespace and duplicates for the domain tag validator.
        val tags = raw.split(',', '\n', '\r', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029').filter { it.isNotEmpty() }
        return PortableTagsRequest(entryIndex, tags, sessionGeneration).also { pending = it }
    }

    fun completeTags(request: PortableTagsRequest, saved: Boolean, safeError: String?,
                     sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (saved) {
            close()
            return PortableSubmitCompletion(true, true, "Tags updated.")
        }
        submitError = safeError ?: "The tags could not be saved."
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun deleteSurface(issuer: String?, label: String): PortableSurfaceState =
        VaultOperationSurfaces().deleteEntry(issuer, label).copy(
            busy = submitting, message = submitError, confirmLabel = if (submitting) "Removing…" else "Delete"
        )

    /** No entry content enters the controller. The host checks the opened identity snapshot.
     * Dismissal is an effect so native cleanup runs before navigation is cleared.
     */
    fun beginDelete(entryIndex: Long, entryMatches: Boolean, sessionGeneration: Long,
                    authorized: Boolean): PortableDeleteSubmission {
        if (submitting) return PortableDeleteSubmission(null, "", false)
        submitError = ""
        if (!authorized || navigation.key != "delete" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return PortableDeleteSubmission(null, submitError, false)
        }
        if (entryIndex < 0) {
            submitError = "The entry could not be removed."
            return PortableDeleteSubmission(null, submitError, false)
        }
        if (!entryMatches) {
            submitError = "The entry changed. Close and reopen delete confirmation."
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
            return PortableSubmitCompletion(true, true, "Entry removed.")
        }
        submitError = safeError ?: "The entry could not be removed."
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun artworkSurface(selected: String, defaultName: String, catalog: List<String>): PortableSurfaceState =
        VaultOperationSurfaces().artwork(selected, defaultName, catalog).copy(busy = submitting, message = submitError)

    fun beginArtwork(entryIndex: Long, entryMatches: Boolean, catalog: List<String>, sessionGeneration: Long,
                     authorized: Boolean): PortableArtworkSubmission {
        if (submitting) return PortableArtworkSubmission(null, "", false)
        submitError = ""
        if (!authorized || navigation.key != "thumbnailEdit" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return PortableArtworkSubmission(null, submitError, false)
        }
        if (entryIndex < 0 || !entryMatches) {
            submitError = "The entry changed. Close and reopen the artwork picker."
            return PortableArtworkSubmission(null, submitError, true)
        }
        val chosen = draft["thumbnail"].orEmpty()
        if (chosen.isNotEmpty() && chosen !in catalog) {
            submitError = "Unknown brand logo name."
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
            return PortableSubmitCompletion(true, true, "Artwork updated.")
        }
        submitError = safeError ?: "The artwork could not be saved."
        return PortableSubmitCompletion(true, false, submitError)
    }

    fun backupExportSurface(): PortableSurfaceState = VaultOperationSurfaces().backupExport(draft).copy(
        busy = submitting, message = submitError, confirmLabel = if (submitting) "Exporting…" else "Export"
    )

    fun beginBackupExport(sessionGeneration: Long, authorized: Boolean): PortableBackupExportRequest? {
        if (submitting) return null
        submitError = ""
        if (!authorized || navigation.key != "backupExportDialog" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        val password = draft["backupPassword"].orEmpty()
        if (password.isEmpty()) {
            submitError = "Enter a backup password first."
            return null
        }
        if (password != draft["backupConfirm"].orEmpty()) {
            submitError = "The backup passwords do not match."
            return null
        }
        draft = draft - setOf("backupPassword", "backupConfirm")
        return PortableBackupExportRequest(password, sessionGeneration).also { pending = it }
    }

    /** A successful completion permits offering the encrypted result to a file/share capability.
     * It does not claim that the user has saved the file; stale results must never be offered.
     */
    fun completeBackupExport(request: PortableBackupExportRequest, generated: Boolean, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (generated) {
            close()
            return PortableSubmitCompletion(true, true, "")
        }
        submitError = safeError ?: "The backup could not be written."
        return PortableSubmitCompletion(true, false, submitError)
    }

    /** Rendering snapshots are decorated by the same submit owner, not platform-local flags. */
    fun withSubmissionState(state: PortableSurfaceState): PortableSurfaceState {
        if (state.key !in PREFERENCE_OPERATIONS && state.key !in FILE_IMPORT_OPERATIONS && state.key !in EMAIL_EXPORT_OPERATIONS &&
            state.key != "automaticBackup" && state.key != "linScpImport" && state.key != "linScpExport" && state.key != "restore" && state.key != "passwordChange" && state.key != "editor" && state.key != "emailEditor" && state.key != "emailSettingsEdit" && state.key != "emailEdit" && state.key != "emailPasswordEdit" && state.key != "passwordCreate" && !state.key.startsWith("passwordEdit:")) return state
        return state.copy(busy = submitting && navigation.key == state.key,
            message = if (navigation.key == state.key && submitError.isNotEmpty()) submitError else state.message)
    }

    fun searchSurface(currentSelected: List<String>): PortableSurfaceState {
        val selected = if ("selectedIndices" in draft) VaultPreferenceSurfaces().searchSelection(draft["selectedIndices"].orEmpty()) else currentSelected
        return withSubmissionState(VaultPreferenceSurfaces().searchFields(selected))
    }

    fun beginPreferences(sessionGeneration: Long, authorized: Boolean, hasImportData: Boolean): PortablePreferenceRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        if (!authorized || operation !in PREFERENCE_OPERATIONS || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        val surfaces = VaultPreferenceSurfaces()
        val values = if (operation == "cardLayout") surfaces.cardChanges(draft) else emptyMap()
        if (values == null) {
            submitError = "Choose valid card display settings."
            return null
        }
        val selection = if (operation == "searchIncludes") surfaces.searchSelection(draft["selectedIndices"].orEmpty()) else emptyList()
        if (operation == "searchIncludes" && selection.isEmpty()) {
            submitError = surfaces.searchSelectionError
            return null
        }
        if (operation == "prefsConfirm" && !hasImportData) {
            submitError = "That file is not an OfflineOTP preferences file this version can read."
            return null
        }
        return PortablePreferenceRequest(operation, values, selection,
            draft["dontShowAgain"] == "true", sessionGeneration).also { pending = it }
    }

    /** Outcome is saved, invalid or failed. Imported count is meaningful only after a successful apply. */
    fun completePreferences(request: PortablePreferenceRequest, outcome: String, importedCount: Long,
                            sessionGeneration: Long, authorized: Boolean): PortablePreferenceCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortablePreferenceCompletion(false, false, "", false, false, false)
        val operation = request.operation
        if (outcome != "saved" || (operation == "prefsConfirm" && importedCount < 0)) {
            submitError = when (operation) {
                "cardLayout" -> if (outcome == "invalid") "Choose valid card display settings."
                    else "The card display settings could not be saved. No changes were applied."
                "prefsExportConfirm" -> "The preferences could not be exported."
                "prefsConfirm" -> if (outcome == "invalid") "That file is not an OfflineOTP preferences file this version can read."
                    else "The preferences could not be saved. No settings were imported. Check available storage and try again."
                "searchIncludes" -> "The search settings could not be saved."
                else -> "The token usage preference could not be saved."
            }
            return PortablePreferenceCompletion(true, false, submitError, false, false, false)
        }
        val message = when (operation) {
            "cardLayout" -> "Card layout updated."
            "searchIncludes" -> VaultPreferenceSurfaces().searchSavedMessage
            "prefsConfirm" -> "$importedCount settings imported."
            else -> ""
        }
        close()
        return PortablePreferenceCompletion(true, true, message,
            operation == "cardLayout" || operation == "prefsConfirm", operation == "prefsConfirm", operation == "prefsExportConfirm")
    }

    fun automaticBackupSurface(state: PortableAutomaticBackupState): PortableSurfaceState =
        withSubmissionState(PortableAutomaticBackupSurfaces().settings(state, draft))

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
            submitError = "Reopen automatic backup settings."
            return null
        }
        if (action == "disable") return PortableAutomaticBackupRequest(action, true, 15, 10, "", sessionGeneration).also { pending = it }
        if (state.enabled || state.workerBusy) {
            submitError = "Automatic backups are already enabled or busy."
            return null
        }
        val minutes = (draft["automaticMinutes"] ?: state.minutes.toString()).toLongOrNull()
        val keep = (draft["automaticKeep"] ?: state.keep.toString()).toLongOrNull()
        val copy = draft["automaticVaultCopy"]?.let { it == "true" } ?: state.vaultCopy
        if (minutes == null || minutes !in 1..1440 || keep == null || keep !in 1..100) {
            submitError = "Choose an interval from 1–1440 minutes and retention from 1–100 files."
            return null
        }
        if (!copy && (password.length !in 1..PortableInputBounds.MAX_TEXT_CHARS || password != confirmation)) {
            submitError = "Enter matching backup passwords within the supported length."
            return null
        }
        return PortableAutomaticBackupRequest(action, copy, minutes, keep, if (copy) "" else password, sessionGeneration).also { pending = it }
    }

    fun completeAutomaticBackup(request: PortableAutomaticBackupRequest, succeeded: Boolean, enabled: Boolean,
                                sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!succeeded || enabled != (request.action == "enable") || (request.action == "enable" && !request.consumed)) {
            submitError = if (request.action == "disable") "Could not remove saved configuration. It may resume on a later unlock."
                else "Could not enable or remember backups. Check destination permissions, matching passwords, interval and retention."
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
            submitError = "Select and read this file again before importing."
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
            submitError = safeError?.takeIf { it.isNotBlank() } ?: "The file could not be read. Select it and read it again."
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
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        if (!hasData || source.isEmpty() || source != fileSource || !filePreviewReady) {
            filePreviewPassword = null
            filePreviewReady = false
            draft = draft - "previewCount"
            submitError = "Read this file again before importing."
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
        val summary = if (addedCount == 0L) "The backup had no entries the vault does not already hold."
            else "Merged $addedCount new ${if (addedCount == 1L) "entry" else "entries"} into the vault"
        close()
        return PortableSubmitCompletion(true, true, summary)
    }

    private fun fileImportError(operation: String): String = when (operation) {
        "fairEmailImport" -> "The FairEmail backup could not be read."
        "thunderbirdConfirm" -> "That file is not a valid Thunderbird CSV export."
        else -> "That password file could not be imported."
    }

    fun otpFieldSurface(entryIndex: Long): PortableSurfaceState {
        val forms = VaultOperationSurfaces()
        val state = if (navigation.key == "pinEdit") forms.pin(entryIndex, draft) else forms.counter(draft)
        return state.copy(busy = submitting, message = submitError, confirmLabel = if (submitting) "Saving…" else "Save")
    }

    fun beginOtpField(entryIndex: Long, entryMatches: Boolean, entryKind: String, sessionGeneration: Long,
                      authorized: Boolean): PortableOtpFieldRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        if (!authorized || operation !in setOf("pinEdit", "counterEdit") || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        val pinEdit = operation == "pinEdit"
        if (entryIndex < 0 || !entryMatches || entryKind != if (pinEdit) "MOTP" else "HOTP") {
            submitError = if (pinEdit) "The entry changed. Close and reopen the PIN prompt."
                else "The entry changed. Close and reopen the counter editor."
            return null
        }
        var counter = 0L
        val pin = if (pinEdit) draft["pin"] else null
        if (pinEdit) {
            if (pin == null || pin.length > PortableInputBounds.MAX_TAG_CHARS) {
                submitError = "The PIN could not be saved."
                return null
            }
        } else {
            val parsed = (draft["counter"] ?: "0").trim().toLongOrNull()
            if (parsed == null) {
                submitError = "HOTP counter must be a number"
                return null
            }
            if (!PortableOtpFieldInput.validCounter(parsed)) {
                submitError = "The counter could not be saved."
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
            submitError = safeError ?: if (request.operation == "pinEdit") "The PIN could not be saved." else "The counter could not be saved."
            return PortableSubmitCompletion(true, false, submitError)
        }
        val message = if (request.operation == "pinEdit") "PIN updated." else "Counter updated."
        close()
        return PortableSubmitCompletion(true, true, message)
    }

    fun openLinScpImport(generation: Long) {
        open("linScpImport", generation, false)
    }

    fun linScpImportSurface(keySelected: Boolean): PortableSurfaceState = withSubmissionState(VaultLinScpSurfaces().importScreen(
        linScpImportCandidates.orEmpty(), draft["selectedIndices"].orEmpty().split(','), keySelected,
        draft["linScpPassword"].orEmpty(), ""))

    fun acceptsLinScpSource(sessionGeneration: Long, authorized: Boolean): Boolean = authorized && !submitting &&
        navigation.key == "linScpImport" && navigation.generation == sessionGeneration

    fun invalidateLinScpRead(): Boolean {
        if (navigation.key != "linScpImport" || submitting) return false
        linScpImportCandidates = null
        draft = draft - "selectedIndices"
        submitError = ""
        return true
    }

    fun beginLinScpRead(hasFile: Boolean, keyByteCount: Long, sessionGeneration: Long,
                        authorized: Boolean): PortableLinScpReadRequest? {
        if (submitting) return null
        val password = draft["linScpPassword"].orEmpty()
        draft = draft - setOf("linScpPassword", "selectedIndices")
        linScpImportCandidates = null
        submitError = ""
        if (!acceptsLinScpSource(sessionGeneration, authorized) || !hasFile) {
            submitError = "The vault or file changed. Close and reopen the import."
            return null
        }
        if (keyByteCount !in 0..4096 || password.length > PortableInputBounds.MAX_TEXT_CHARS) {
            submitError = "The selected key or password is too large."
            return null
        }
        return PortableLinScpReadRequest(password, sessionGeneration).also { pending = it }
    }

    fun completeLinScpRead(request: PortableLinScpReadRequest, candidates: List<PortableInterchangeCandidate>,
                           decoded: Boolean, sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!decoded || candidates.isEmpty() || candidates.withIndex().any { (index, candidate) ->
                candidate.index != index || candidate.kind !in setOf("SSH_KEY", "PASSWORD") }) {
            linScpImportCandidates = null
            submitError = if (decoded && candidates.isEmpty()) "No keys or sessions were found in this LinSCP file."
                else "Could not read the file. Check the format and password."
            return PortableSubmitCompletion(true, false, submitError)
        }
        linScpImportCandidates = candidates.toList()
        return PortableSubmitCompletion(true, false, "")
    }

    fun beginLinScpImport(candidateCount: Long, sessionGeneration: Long, authorized: Boolean): PortableLinScpImportRequest? {
        if (submitting) return null
        submitError = ""
        val candidates = linScpImportCandidates
        val indices = draft["selectedIndices"].orEmpty().split(',').map { it.toIntOrNull() }
        if (!acceptsLinScpSource(sessionGeneration, authorized) || candidates == null || candidateCount != candidates.size.toLong() ||
            indices.any { it == null || it !in candidates.indices } || indices.distinct().size != indices.size) {
            submitError = "Read the file and select at least one valid key or session to import."
            return null
        }
        return PortableLinScpImportRequest(indices.map { it.toString() }, sessionGeneration).also { pending = it }
    }

    fun completeLinScpImport(request: PortableLinScpImportRequest, saved: Boolean, addedCount: Long, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!saved || addedCount < 0) {
            submitError = safeError?.takeIf { it.isNotBlank() } ?: "The LinSCP selection could not be imported."
            return PortableSubmitCompletion(true, false, submitError)
        }
        val summary = if (addedCount == 0L) "The backup had no entries the vault does not already hold."
            else "Merged $addedCount new ${if (addedCount == 1L) "entry" else "entries"} into the vault"
        close()
        return PortableSubmitCompletion(true, true, summary)
    }

    fun openLinScpExport(candidates: List<PortableInterchangeCandidate>, revision: Long, generation: Long) {
        require(candidates.all { it.index >= 0 } && candidates.map { it.index }.distinct().size == candidates.size)
        open("linScpExport", generation, false)
        linScpExport = PortableLinScpExportSnapshot(candidates.filter { it.kind == "SSH_KEY" || it.kind == "PASSWORD" }, revision)
    }

    fun linScpExportSurface(): PortableSurfaceState = withSubmissionState(VaultLinScpSurfaces().exportScreen(
        linScpExport?.candidates.orEmpty(), draft["selectedIndices"].orEmpty().split(','), draft))

    fun toggleLinScpExport(index: Long): Boolean {
        if (submitting || navigation.key != "linScpExport" || linScpExport?.candidates?.any { it.index.toLong() == index } != true) return false
        val selected = draft["selectedIndices"].orEmpty().split(',').filter { it.isNotEmpty() }.toMutableSet()
        if (!selected.remove(index.toString())) selected.add(index.toString())
        draft = draft + ("selectedIndices" to selected.joinToString(","))
        submitError = ""
        return true
    }

    fun beginLinScpExport(currentRevision: Long, eligibleIndices: List<String>, sessionGeneration: Long,
                          authorized: Boolean): PortableLinScpExportRequest? {
        if (submitting) return null
        submitError = ""
        val password = draft["linScpExportPassword"].orEmpty()
        val confirmation = draft["linScpExportConfirm"].orEmpty()
        draft = draft - setOf("linScpExportPassword", "linScpExportConfirm")
        val snapshot = linScpExport
        if (!authorized || snapshot == null || navigation.key != "linScpExport" || navigation.generation != sessionGeneration ||
            snapshot.revision != currentRevision) {
            submitError = "The selection changed. Close and reopen the export."
            return null
        }
        val indices = draft["selectedIndices"].orEmpty().split(',').map { it.toIntOrNull() }
        if (indices.any { it == null || snapshot.candidates.none { candidate -> candidate.index == it } || it.toString() !in eligibleIndices } ||
            indices.distinct().size != indices.size) {
            submitError = "Select at least one valid key or session to export."
            return null
        }
        val plain = draft["linScpPlain"] == "true"
        if (!plain && (password.isEmpty() || password.length > PortableInputBounds.MAX_TEXT_CHARS || password != confirmation)) {
            submitError = if (password != confirmation) "The export passwords do not match." else "Enter an export password within the supported length."
            return null
        }
        return PortableLinScpExportRequest(indices.map { it.toString() }, currentRevision, sessionGeneration, plain,
            if (plain) "" else password).also { pending = it }
    }

    fun completeLinScpExport(request: PortableLinScpExportRequest, generated: Boolean, safeError: String?, currentRevision: Long,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (currentRevision != request.revision || !generated) {
            submitError = if (currentRevision != request.revision) "The selection changed. Close and reopen the export."
                else safeError?.takeIf { it.isNotBlank() } ?: "The LinSCP vault could not be written."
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
        draft = mapOf("selectedIndices" to choices.joinToString(",") { it.entryIndex.toString() })
    }

    fun emailExportSurface(): PortableSurfaceState {
        val snapshot = emailExport
        val operation = snapshot?.operation ?: navigation.key
        return withSubmissionState(VaultOperationSurfaces().emailExport(operation, snapshot?.choices.orEmpty(), draft["selectedIndices"]))
    }

    fun beginEmailExport(currentRevision: Long, eligibleIndices: List<String>, sessionGeneration: Long,
                         authorized: Boolean): PortableEmailExportRequest? {
        if (submitting) return null
        submitError = ""
        val snapshot = emailExport
        if (!authorized || snapshot == null || navigation.key != snapshot.operation || navigation.generation != sessionGeneration ||
            currentRevision != snapshot.revision) {
            submitError = "The vault or selection changed. Close and reopen the export."
            return null
        }
        val raw = draft["selectedIndices"].orEmpty()
        val indices = if (raw.isBlank()) emptyList() else raw.split(',').map { it.trim().toLongOrNull() }
        val allowed = snapshot.choices.map { it.entryIndex }.toSet()
        val eligible = eligibleIndices.mapNotNull { it.toLongOrNull() }.toSet()
        if (indices.isEmpty() || indices.any { it == null || it !in allowed || it !in eligible } || indices.distinct().size != indices.size) {
            submitError = if (snapshot.operation == "fairEmailExportSelect") "Select at least one valid email account to export."
                else "Select at least one valid credential to export."
            return null
        }
        return PortableEmailExportRequest(snapshot.operation, indices.map { it.toString() }, currentRevision,
            sessionGeneration).also { pending = it }
    }

    fun completeEmailExport(request: PortableEmailExportRequest, generated: Boolean, safeError: String?, currentRevision: Long,
                            sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (currentRevision != request.revision) {
            submitError = "The vault or selection changed. Close and reopen the export."
            return PortableSubmitCompletion(true, false, submitError)
        }
        if (!generated) {
            submitError = safeError ?: if (request.operation == "fairEmailExportSelect") "The FairEmail backup could not be written."
                else "The Thunderbird CSV could not be written."
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "")
    }

    fun restoreSurface(): PortableSurfaceState = withSubmissionState(VaultOperationSurfaces().restore(draft))

    private fun restoreOptions(): Pair<String, String>? {
        val format = draft["restoreFormat"] ?: "vault-copy"
        val variant = draft["andOtpVariant"] ?: "encrypted"
        if (format !in setOf("vault-copy", "offlineotp", "andotp") || variant !in setOf("encrypted", "plain", "pre063") ||
            (format != "andotp" && variant != "encrypted")) {
            submitError = "Choose a supported backup format and encoding."
            return null
        }
        return format to variant
    }

    fun beginRestorePreview(hasFile: Boolean, sessionGeneration: Long, authorized: Boolean): PortableRestorePreviewRequest? {
        if (submitting) return null
        submitError = ""
        val password = draft["password"].orEmpty()
        draft = draft - setOf("password", "previewCount")
        if (!authorized || navigation.key != "restore" || navigation.generation != sessionGeneration || !hasFile) {
            submitError = "Select and open this backup again before restoring."
            return null
        }
        val (format, variant) = restoreOptions() ?: return null
        if (password.length > PortableInputBounds.MAX_TEXT_CHARS || (password.isEmpty() && !(format == "andotp" && variant == "plain"))) {
            submitError = "The backup password is empty or too long."
            return null
        }
        return PortableRestorePreviewRequest(format, variant, password, sessionGeneration).also { pending = it }
    }

    fun completeRestorePreview(request: PortableRestorePreviewRequest, count: Long, safeError: String?,
                               sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (count <= 0 || count > Int.MAX_VALUE) {
            draft = draft - "previewCount"
            submitError = safeError ?: "The backup could not be read."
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
            submitError = "Open and preview this backup again before restoring."
            return null
        }
        val (format, variant) = restoreOptions() ?: return null
        val replace = draft["replace"] ?: "false"
        if (replace !in setOf("true", "false")) { submitError = "Choose merge or replace before restoring."; return null }
        return PortableRestoreRequest(replace == "true", format, variant, sessionGeneration).also { pending = it }
    }

    fun completeRestore(request: PortableRestoreRequest, saved: Boolean, addedCount: Long, resultCount: Long,
                        safeError: String?, sessionGeneration: Long, authorized: Boolean): PortableRestoreCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableRestoreCompletion(false, false, "", false, false)
        // The decoded ticket was consumed even when installation failed. Retry must preview again.
        draft = draft - "previewCount"
        if (!saved || addedCount < 0 || resultCount < 0 || addedCount > resultCount) {
            submitError = safeError ?: "The backup could not be restored. Open and preview it again before retrying."
            return PortableRestoreCompletion(true, false, submitError, false, true)
        }
        val summary = if (request.replace) "Restored $resultCount ${if (resultCount == 1L) "entry" else "entries"}"
            else if (addedCount == 0L) "The backup had no entries the vault does not already hold."
            else "Merged $addedCount new ${if (addedCount == 1L) "entry" else "entries"} into the vault"
        close()
        return PortableRestoreCompletion(true, true, summary, true, true)
    }

    fun rekeySurface(): PortableSurfaceState = withSubmissionState(VaultOperationSurfaces().passwordChange(draft))

    fun beginRekey(sessionGeneration: Long, authorized: Boolean): PortableRekeyRequest? {
        if (submitting) return null
        submitError = ""
        val current = draft["current"].orEmpty()
        val next = draft["next"].orEmpty()
        val confirmation = draft["confirmation"].orEmpty()
        draft = draft - setOf("current", "next", "confirmation")
        if (!authorized || navigation.key != "passwordChange" || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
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
            val message = if (outcome == "uncertain") PortableRekeyInput.RECOVERY_MESSAGE else
                (safeError ?: "Vault password updated.") + " Reconfigure remembered backups and re-enroll hardware unlock if enabled."
            close()
            return PortableRekeyCompletion(true, true, message, outcome == "saved")
        }
        submitError = safeError ?: "The vault password could not be updated."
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
            submitError = "The entry or session changed. Close and reopen the editor."
            return null
        }
        val kind = values["type"] ?: defaultKind
        if (kind !in setOf("TOTP", "HOTP", "STEAM", "MOTP", "NOTE", "SSH_KEY")) {
            submitError = "Choose a supported entry type."
            return null
        }
        if (editing && existingKind != kind) {
            val otp = setOf("TOTP", "HOTP", "STEAM", "MOTP")
            if (existingKind !in otp || kind !in otp) { submitError = "Only OTP types can be changed."; return null }
            if (values["secret"].isNullOrBlank()) { submitError = "Re-enter the secret when changing OTP type."; return null }
        }
        val fields = values.filterKeys { it in ENTRY_FIELDS }
        val tags = values["tags"].orEmpty().split(',', '\n', '\r', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029')
        return PortableEntryRequest(!editing, entryIndex, kind, fields, tags, values["thumbnail"].orEmpty().trim(),
            sessionGeneration).also { pending = it }
    }

    fun completeEntry(request: PortableEntryRequest, saved: Boolean, safeError: String?, sessionGeneration: Long,
                      authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!saved) {
            submitError = safeError ?: "The entry could not be saved."
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "Entry saved.")
    }

    fun emailAccountSurface(editing: Boolean, catalog: List<String>): PortableSurfaceState =
        withSubmissionState(VaultOperationSurfaces().emailAccount(draft, editing, catalog))

    fun beginEmailAccount(editing: Boolean, entryIndex: Long, entryMatches: Boolean, revealed: Boolean,
                          sessionGeneration: Long, authorized: Boolean): PortableEmailAccountRequest? {
        if (submitting) return null
        submitError = ""
        val fields = draft.filterKeys { it in EMAIL_ACCOUNT_FIELDS }
        draft = draft - setOf("inPass", "outPass")
        if (!authorized || navigation.key != "emailEditor" || navigation.generation != sessionGeneration ||
            (editing && (entryIndex < 0 || !entryMatches || !revealed))) {
            submitError = "The email entry or session changed. Close and reopen the editor."
            return null
        }
        if (listOf("inPort", "outPort").any { fields[it]?.trim()?.toIntOrNull()?.let { port -> port in 1..65535 } != true }) {
            submitError = "Server ports must be between 1 and 65535."
            return null
        }
        if (listOf("inAuth", "outAuth").any { key ->
                val value = (fields[key] ?: "1").trim()
                value.length !in 1..10 || value.any { it !in '0'..'9' }
            }) {
            submitError = "Authentication types must be numeric FairEmail IDs."
            return null
        }
        val address = fields["address"].orEmpty().trim()
        if (fields.any { (key, value) -> value.length > if (key in setOf("inPass", "outPass", "inUser", "outUser"))
                PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS else PortableInputBounds.MAX_TEXT_CHARS } ||
            listOf("inHost", "outHost").any { fields[it].isNullOrBlank() } ||
            address.count { it == '@' } != 1 || address.startsWith('@') || address.endsWith('@') || address.any { it.isWhitespace() } ||
            (fields["inProto"] ?: "0").toIntOrNull() !in 0..1 ||
            listOf("inEnc", "outEnc").any { (fields[it] ?: "0").toIntOrNull() !in 0..2 }) {
            submitError = "Check the email address, host names, and credential fields."
            return null
        }
        val tags = draft["tags"].orEmpty().split(',', '\n', '\r', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029')
        return PortableEmailAccountRequest(!editing, entryIndex, fields, tags, draft["thumbnail"].orEmpty().trim(),
            sessionGeneration).also { pending = it }
    }

    fun completeEmailAccount(request: PortableEmailAccountRequest, outcome: String, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (outcome != "saved") {
            submitError = safeError ?: if (outcome == "invalid") "Check the email address, host names, and credential fields."
                else "The email account could not be saved."
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "Email account saved.")
    }

    fun emailSettingsSurface(): PortableSurfaceState = withSubmissionState(VaultOperationSurfaces().emailSettings(draft))

    fun beginEmailSettings(entryIndex: Long, entryMatches: Boolean, revealed: Boolean, initial: PortableEmailSettingsDraft?,
                          sessionGeneration: Long, authorized: Boolean): PortableEmailSettingsRequest? {
        if (submitting) return null
        submitError = ""
        val values = draft
        draft = draft.filterKeys { !it.startsWith("addPass:") }
        if (!authorized || navigation.key != "emailSettingsEdit" || navigation.generation != sessionGeneration ||
            entryIndex < 0 || !entryMatches || !revealed || initial == null) {
            submitError = "The email entry or session changed. Close and reopen the editor."
            return null
        }
        val input = try { PortableEmailSettingsInput.merge(initial, values) } catch (_: IllegalArgumentException) {
            submitError = "Could not save email settings. Check server, port and sender fields; original retained."
            return null
        }
        return PortableEmailSettingsRequest(entryIndex, input, sessionGeneration).also { pending = it }
    }

    fun completeEmailSettings(request: PortableEmailSettingsRequest, outcome: String, safeError: String?,
                             sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (outcome != "saved") {
            submitError = safeError ?: if (outcome == "invalid")
                "Could not save email settings. Check server, port and sender fields; original retained."
                else "Could not save email settings. Original retained."
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "Email settings updated.")
    }

    fun emailEditSurface(initial: PortableEmailEditDraft, catalog: List<String>): PortableSurfaceState =
        withSubmissionState(VaultOperationSurfaces().emailEdit(initial, draft, catalog))

    fun beginEmailEdit(entryIndex: Long, entryMatches: Boolean, revealed: Boolean, initial: PortableEmailEditDraft?,
                      sessionGeneration: Long, authorized: Boolean): PortableEmailEditRequest? {
        if (submitting) return null
        submitError = ""
        val values = draft
        // Every field may contain private imported extensions, not just a field named password.
        draft = draft.filterKeys { !it.startsWith("acctVal:") && !it.startsWith("idVal:") }
        if (!authorized || navigation.key != "emailEdit" || navigation.generation != sessionGeneration ||
            entryIndex < 0 || !entryMatches || !revealed || initial == null) {
            submitError = "The email entry or session changed. Close and reopen the editor."
            return null
        }
        if (initial.identities.size !in 1..PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES ||
            initial.account.size > 32768 || initial.identities.any { it.size > 32768 }) {
            submitError = "Invalid email entry. Check field values and JSON structure."
            return null
        }
        val allowed = initial.account.indices.map { "acctVal:$it" }.toSet() +
            initial.identities.flatMapIndexed { i, fields -> fields.indices.map { "idVal:$i:$it" } }
        if (values.keys.any { (it.startsWith("acctVal:") || it.startsWith("idVal:")) && it !in allowed } ||
            values.filterKeys { it in allowed }.values.any { it.length > PortableInputBounds.MAX_EMAIL_BYTES }) {
            submitError = "Invalid email entry. Check field values and JSON structure."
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
            tags = values["tags"] ?: initial.tags, thumbnail = values["thumbnail"] ?: initial.thumbnail,
            account = fields(initial.account, "acctVal:"),
            identities = initial.identities.mapIndexed { i, fields -> fields(fields, "idVal:$i:") })
        return PortableEmailEditRequest(entryIndex, input, sessionGeneration).also { pending = it }
    }

    fun completeEmailEdit(request: PortableEmailEditRequest, outcome: String, safeError: String?,
                         sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (outcome != "saved") {
            submitError = safeError ?: if (outcome == "invalid") "Invalid email entry. Check field values and JSON structure."
                else "Could not save email entry. Original retained."
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "Email entry updated.")
    }

    fun emailPasswordSurface(): PortableSurfaceState =
        withSubmissionState(VaultOperationSurfaces().emailPasswords(draft["identityCount"].orEmpty()))

    fun beginEmailPasswords(entryIndex: Long, entryMatches: Boolean, revealed: Boolean, identityCount: Int,
                            sessionGeneration: Long, authorized: Boolean): PortableEmailPasswordsRequest? {
        if (submitting) return null
        submitError = ""
        val incoming = draft["inPass"].orEmpty()
        val outgoingFields = draft.filterKeys { it.startsWith("outPass:") }
        draft = draft.filterKeys { it != "inPass" && !it.startsWith("outPass:") }
        if (!authorized || navigation.key != "emailPasswordEdit" || navigation.generation != sessionGeneration ||
            entryIndex < 0 || !entryMatches || !revealed || identityCount !in 1..PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES) {
            submitError = "The email entry or session changed. Close and reopen the editor."
            return null
        }
        val outgoing = List(identityCount) { outgoingFields["outPass:$it"].orEmpty() }
        if (incoming.length > PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS ||
            outgoing.any { it.length > PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS } ||
            outgoingFields.keys.any { key -> (0 until identityCount).none { key == "outPass:$it" } }) {
            submitError = "Invalid email credentials. Re-enter changes to retry."
            return null
        }
        return PortableEmailPasswordsRequest(entryIndex, incoming, outgoing, sessionGeneration).also { pending = it }
    }

    fun completeEmailPasswords(request: PortableEmailPasswordsRequest, outcome: String, safeError: String?,
                               sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (outcome != "saved") {
            submitError = safeError ?: if (outcome == "invalid")
                "Could not save email credentials. Original entry retained; re-enter changes to retry."
                else "Could not save email credentials. Original retained."
            return PortableSubmitCompletion(true, false, submitError)
        }
        close()
        return PortableSubmitCompletion(true, true, "Email credentials updated.")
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
            submitError = if (creating) "The vault locked. Close and try again."
                else "The entry or session changed. Close and reopen the editor."
            return null
        }
        if (!creating && (entryIndex < 0 || !entryMatches || !revealed)) {
            submitError = "The entry or session changed. Close and reopen the editor."
            return null
        }
        if (creating && fields["password"].isNullOrEmpty()) {
            submitError = "Enter a password to add."
            return null
        }
        if (creating && listOf("issuer", "url", "username").all { fields[it].isNullOrBlank() }) {
            submitError = "Enter a title, URL, or username."
            return null
        }
        val tags = draft["tags"].orEmpty().split(',', '\n', '\r', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029')
            .map { it.trim() }.filter { it.isNotEmpty() }
        return PortablePasswordEntryRequest(operation, creating, entryIndex, fields, tags,
            draft["thumbnail"].orEmpty().trim(), sessionGeneration).also { pending = it }
    }

    fun completePasswordEntry(request: PortablePasswordEntryRequest, outcome: String, safeError: String?,
                              sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (outcome != "saved") {
            submitError = safeError ?: if (request.creating) "The password entry could not be added."
                else if (outcome == "invalid") "The password entry could not be updated. A password cannot be empty."
                else "The password entry could not be saved to the vault."
            return PortableSubmitCompletion(true, false, submitError)
        }
        val message = if (request.creating) "Password added." else "Password entry updated."
        close()
        return PortableSubmitCompletion(true, true, message)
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

    /** Native cleanup effects must execute before publishing a transition. */
    fun open(key: String, generation: Long, keepDraft: Boolean) {
        resetSubmission()
        filePreviewPassword = null
        filePreviewReady = false
        fileSource = null
        emailExport = null
        linScpExport = null
        linScpImportCandidates = null
        if (!keepDraft) draft = emptyMap()
        navigation.open(key, generation)
    }

    fun close() {
        resetSubmission()
        filePreviewPassword = null
        filePreviewReady = false
        fileSource = null
        emailExport = null
        linScpExport = null
        linScpImportCandidates = null
        draft = emptyMap()
        navigation.close()
    }

    fun change(field: String, value: String, active: Boolean, hardwareBusy: Boolean): PortableFormChange {
        val surface = navigation.key
        if (!active || (pending?.surface == surface)) return PortableFormChange(false, false)
        if ((surface == "linScpExport" && field == "linScpSelectedIndices") ||
            (surface == "linScpImport" && field == "linScpImportSelected")) {
            draft = draft + ("selectedIndices" to value)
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
            if (surface == "linScpImport" && field == "linScpPassword") invalidateLinScpRead()
            if (surface == "restore" && field in setOf("restoreFormat", "andOtpVariant", "password")) draft = draft - "previewCount"
            if (surface == "linScpExport" && field == "linScpPlain") draft = draft - setOf("linScpExportPassword", "linScpExportConfirm")
            draft = draft + (field to value)
        }
        return PortableFormChange(accepted, invalidate,
            accepted && surface == "restore" && field in setOf("restoreFormat", "andOtpVariant", "password"))
    }

    private companion object {
        val ENTRY_FIELDS = setOf("issuer", "label", "hiddenLabel", "secret", "digits", "period", "counter", "algorithm", "pin",
            "publicKey", "privateKey", "sshHost", "sshPort", "sshUsername", "sshPassword", "clearHiddenLabel", "clearPin", "clearSshPassword")
        val EMAIL_ACCOUNT_FIELDS = setOf("name", "address", "inProto", "inHost", "inPort", "inEnc", "inAuth", "inUser", "inPass",
            "outHost", "outPort", "outEnc", "outAuth", "outUser", "outPass")
        val EMAIL_EXPORT_OPERATIONS = setOf("fairEmailExportSelect", "thunderbirdExportSelect")
        val FILE_IMPORT_OPERATIONS = setOf("fairEmailImport", "thunderbirdConfirm", "passwordImportChoice")
        val PREFERENCE_OPERATIONS = setOf("cardLayout", "searchIncludes", "prefsExportConfirm", "prefsConfirm", "usedTokensNotice")
        val EDITABLE = setOf(
            "editor", "emailEditor", "emailEdit", "passwordCreate", "emailPasswordEdit", "emailSettingsEdit",
            "backups", "backupExportDialog", "biometricEnable", "restore", "hardwareOath", "hardwareSeedCopy",
            "hardwareEnroll", "automaticBackup", "autoLock", "passwordChange", "tagEdit", "pinEdit", "counterEdit",
            "uriImport", "linScpImport", "linScpExport", "fairEmailImport", "fairEmailExportSelect",
            "thunderbirdExportSelect", "cardLayout", "searchIncludes", "passwordImportChoice", "thumbnailEdit", "usedTokensNotice"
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

/** Operation-scoped selection snapshot. The capability must verify entry identity before writing. */
class PortableTagsRequest internal constructor(val entryIndex: Long, val tags: List<String>,
                                              generation: Long) : PortableSubmitRequest("tagEdit", generation)

/** The synchronous capability checks identity before mutation; this request is not write authority. */
class PortableDeleteRequest internal constructor(val entryIndex: Long, generation: Long) : PortableSubmitRequest("delete", generation)
class PortableDeleteSubmission(val request: PortableDeleteRequest?, val message: String, val closeSurface: Boolean)

class PortableArtworkRequest internal constructor(val entryIndex: Long, val name: String,
                                                 generation: Long) : PortableSubmitRequest("thumbnailEdit", generation)
class PortableArtworkSubmission(val request: PortableArtworkRequest?, val message: String, val closeSurface: Boolean)

class PortableBackupExportRequest internal constructor(password: String, generation: Long) : PortableSubmitRequest("backupExportDialog", generation) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}

/** Only whitelisted settings and selection identifiers enter this request, not arbitrary drafts. */
class PortablePreferenceRequest internal constructor(val operation: String, val values: Map<String, String>,
    val selection: List<String>, val rememberNotice: Boolean, generation: Long) : PortableSubmitRequest(operation, generation) {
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
    fields: Map<String, String>, val tags: List<String>, val thumbnail: String, generation: Long) : PortableSubmitRequest(operation, generation) {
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
    fields: Map<String, String>, val tags: List<String>, val thumbnail: String,
    generation: Long) : PortableSubmitRequest("emailEditor", generation) {
    private var fields: Map<String, String>? = fields.toMap()
    fun takeFields(): Map<String, String>? = fields.also { fields = null }
    internal override fun discard() { fields = null }
}

class PortableEntryRequest internal constructor(val creating: Boolean, val entryIndex: Long, val kind: String,
    fields: Map<String, String>, val tags: List<String>, val thumbnail: String,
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

private class PortableLinScpExportSnapshot(val candidates: List<PortableInterchangeCandidate>, val revision: Long)
class PortableLinScpExportRequest internal constructor(val indices: List<String>, val revision: Long,
    val authority: Long, val plainText: Boolean, password: String) : PortableSubmitRequest("linScpExport", authority) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}

class PortableLinScpReadRequest internal constructor(password: String, val authority: Long) : PortableSubmitRequest("linScpImport", authority) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}
class PortableLinScpImportRequest internal constructor(val indices: List<String>, val authority: Long) : PortableSubmitRequest("linScpImport", authority)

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
