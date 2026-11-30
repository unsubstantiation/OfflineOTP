package com.fairuniversal.offlineotp.ui.portable

/** Portable presentation decisions. Hosts execute effects; this does not authorize vault mutations.
 * Drafts may contain credentials: snapshots must not be logged or retained by renderers.
 * Clearing releases references, not physically wipes immutable strings. Confined to the presentation thread.
 */
class PortableVaultController {
    val navigation = PortableSurfaceNavigation()
    private var draft: Map<String, String> = emptyMap()
    private var pending: PortableSubmitRequest? = null
    var submitError: String = ""
        private set
    val submitting: Boolean get() = pending != null

    private fun resetSubmission() {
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
        if (state.key !in PREFERENCE_OPERATIONS && state.key !in FILE_IMPORT_OPERATIONS &&
            state.key != "emailPasswordEdit" && state.key != "passwordCreate" && !state.key.startsWith("passwordEdit:")) return state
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

    fun beginFileImport(sessionGeneration: Long, authorized: Boolean, hasData: Boolean): PortableFileImportRequest? {
        if (submitting) return null
        submitError = ""
        val operation = navigation.key
        if (!authorized || operation !in FILE_IMPORT_OPERATIONS || navigation.generation != sessionGeneration) {
            submitError = "The vault is locked or backgrounded. Close and try again."
            return null
        }
        if (!hasData) {
            submitError = fileImportError(operation)
            return null
        }
        val password = if (operation == "fairEmailImport") draft["password"]?.takeIf { it.isNotEmpty() } else null
        if (operation == "fairEmailImport") draft = draft - "password"
        return PortableFileImportRequest(operation, draft["passwordImportMode"] == "archive", password,
            sessionGeneration).also { pending = it }
    }

    fun completeFileImport(request: PortableFileImportRequest, saved: Boolean, addedCount: Long, safeError: String?,
                           sessionGeneration: Long, authorized: Boolean): PortableSubmitCompletion {
        if (!acceptCompletion(request, sessionGeneration, authorized)) return PortableSubmitCompletion(false, false, "")
        if (!saved || addedCount < 0) {
            if (request.operation == "fairEmailImport") draft = draft - "previewCount"
            submitError = safeError ?: fileImportError(request.operation)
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
        draft = values.toMap()
    }

    fun clearBackupCredentials() {
        draft = draft - setOf("automaticPassword", "automaticConfirmation")
    }

    /** Native cleanup effects must execute before publishing a transition. */
    fun open(key: String, generation: Long, keepDraft: Boolean) {
        resetSubmission()
        if (!keepDraft) draft = emptyMap()
        navigation.open(key, generation)
    }

    fun close() {
        resetSubmission()
        draft = emptyMap()
        navigation.close()
    }

    fun change(field: String, value: String, active: Boolean, hardwareBusy: Boolean): PortableFormChange {
        val surface = navigation.key
        if (!active || (pending?.surface == surface)) return PortableFormChange(false, false, false, emptyList())
        // Changing backup mode cancels credential work even when no new value is published.
        val invalidate = surface == "automaticBackup" && field == "automaticVaultCopy"
        if (invalidate) clearBackupCredentials()
        if (surface == "hardwareSeedCopy" && hardwareBusy) {
            return PortableFormChange(false, invalidate, false, emptyList())
        }
        val accepted = surface in EDITABLE || surface.startsWith("passwordEdit:")
        val selection = accepted && field in SELECTION_FIELDS
        val indices = if (selection) value.split(',').mapNotNull { it.toLongOrNull() }.distinct() else emptyList()
        if (accepted && !selection) {
            submitError = ""
            draft = draft + (field to value)
        }
        return PortableFormChange(accepted, invalidate, selection, indices.map { it.toString() })
    }

    private companion object {
        val FILE_IMPORT_OPERATIONS = setOf("fairEmailImport", "thunderbirdConfirm", "passwordImportChoice")
        val PREFERENCE_OPERATIONS = setOf("cardLayout", "searchIncludes", "prefsExportConfirm", "prefsConfirm", "usedTokensNotice")
        val SELECTION_FIELDS = setOf("linScpSelectedIndices", "linScpImportSelected")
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
    val replacesSelection: Boolean,
    val selectedIndices: List<String>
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
    password: String?, generation: Long) : PortableSubmitRequest(operation, generation) {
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
