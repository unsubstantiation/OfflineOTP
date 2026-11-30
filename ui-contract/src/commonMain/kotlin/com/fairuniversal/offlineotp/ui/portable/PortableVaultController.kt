package com.fairuniversal.offlineotp.ui.portable

/** Portable presentation decisions. Hosts execute effects; this does not authorize vault mutations.
 * Drafts may contain credentials: snapshots must not be logged or retained by renderers.
 * Clearing releases references, not physically wipes immutable strings. Confined to the presentation thread.
 */
class PortableVaultController {
    val navigation = PortableSurfaceNavigation()
    private var draft: Map<String, String> = emptyMap()

    fun draftSnapshot(): Map<String, String> = draft.toMap()

    fun replaceDraft(values: Map<String, String>) {
        draft = values.toMap()
    }

    fun clearBackupCredentials() {
        draft = draft - setOf("automaticPassword", "automaticConfirmation")
    }

    /** Native cleanup effects must execute before publishing a transition. */
    fun open(key: String, generation: Long, keepDraft: Boolean) {
        if (!keepDraft) draft = emptyMap()
        navigation.open(key, generation)
    }

    fun close() {
        draft = emptyMap()
        navigation.close()
    }

    fun change(field: String, value: String, active: Boolean, hardwareBusy: Boolean): PortableFormChange {
        val surface = navigation.key
        if (!active) return PortableFormChange(false, false, false, emptyList())
        // Changing backup mode cancels credential work even when no new value is published.
        val invalidate = surface == "automaticBackup" && field == "automaticVaultCopy"
        if (invalidate) clearBackupCredentials()
        if (surface == "hardwareSeedCopy" && hardwareBusy) {
            return PortableFormChange(false, invalidate, false, emptyList())
        }
        val accepted = surface in EDITABLE || surface.startsWith("passwordEdit:")
        val selection = accepted && field in SELECTION_FIELDS
        val indices = if (selection) value.split(',').mapNotNull { it.toLongOrNull() }.distinct() else emptyList()
        if (accepted && !selection) draft = draft + (field to value)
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
