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
        val SELECTION_FIELDS = setOf("linScpSelectedIndices", "linScpImportSelected")
        val EDITABLE = setOf(
            "editor", "emailEditor", "emailEdit", "passwordCreate", "emailPasswordEdit", "emailSettingsEdit",
            "backups", "backupExportDialog", "biometricEnable", "restore", "hardwareOath", "hardwareSeedCopy",
            "hardwareEnroll", "automaticBackup", "autoLock", "passwordChange", "tagEdit", "pinEdit", "counterEdit",
            "uriImport", "linScpImport", "linScpExport", "fairEmailImport", "fairEmailExportSelect",
            "thunderbirdExportSelect", "cardLayout", "searchIncludes", "passwordImportChoice", "thumbnailEdit"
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
