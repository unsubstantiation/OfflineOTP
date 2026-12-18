package com.fairuniversal.offlineotp.ui.portable

enum class EntryModalEffect { PIN, COUNTER, THUMBNAIL, DETAILS, QR, EDIT, DELETE, EDITOR_CHILD }
class EntryModalPlan internal constructor(val effect: EntryModalEffect, val surface: String = "",
                                         val childAction: EntryEditorAction? = null) {
    /** The effect as a stable word, for the host whose Swift cannot name the exported entries.
     *
     * `EntryModalEffect.DELETE` exports as `delete`, which is a C++ keyword, so the Objective-C++
     * framework header cannot offer it under that name; the iOS host's `case .delete` was rejected
     * with *"reference to member 'delete' cannot be resolved without a contextual type"* and failed
     * the whole lane. The host switches on this word instead, which keeps the entry names a Kotlin
     * detail rather than part of the Swift contract.
     */
    val effectWord: String get() = effect.name
}

/** Shared entry-modal routing. Hosts supply live metadata and retain entry identity/secret-value
 * extraction; a rendered row is not permission to open an editor for a different or concealed entry.
 */
object EntryModalPresentation {
    fun namedTitle(title: String, name: String, words: VaultOperationStrings): String =
        if (name.isBlank()) title else words.namedModalTitle(title, name)
    fun title(surface: PortableEntryActionKind, name: String, words: VaultOperationStrings): String = when (surface) {
        PortableEntryActionKind.QR -> namedTitle(words.qrCode, name, words)
        PortableEntryActionKind.PASSWORD_DETAILS -> namedTitle(words.passwordDetailsTitle, name, words)
        PortableEntryActionKind.ENTRY_DETAILS -> namedTitle(words.details, name, words)
        PortableEntryActionKind.COUNTER -> words.setHotpCounter
        PortableEntryActionKind.THUMBNAIL -> words.chooseArtwork
    }
    fun handles(action: String): Boolean = action in setOf("pin", "counter", "thumbnail", "details",
        "emailDetails", "qr", "qrFromEdit", "edit", "delete")

    fun plan(action: String, index: Long, kind: String, revealed: Boolean, hasQr: Boolean,
             inEditor: Boolean, authorized: Boolean, submitting: Boolean): EntryModalPlan? {
        if (!authorized || submitting || index < 0 || index > Int.MAX_VALUE || kind.isEmpty()) return null
        return when (action) {
            "pin" -> if (kind == "MOTP") EntryModalPlan(EntryModalEffect.PIN, VaultSurfaceKeys.PIN_EDIT) else null
            "counter" -> if (kind == "HOTP" && revealed) EntryModalPlan(EntryModalEffect.COUNTER, VaultSurfaceKeys.COUNTER_EDIT) else null
            "thumbnail" -> EntryModalPlan(EntryModalEffect.THUMBNAIL, VaultSurfaceKeys.THUMBNAIL_EDIT)
            "details", "emailDetails" -> when {
                !revealed || (action == "emailDetails" && kind != "EMAIL") -> null
                inEditor -> EntryModalPlan(EntryModalEffect.EDITOR_CHILD, childAction = EntryEditorAction.DETAILS)
                else -> EntryModalPlan(EntryModalEffect.DETAILS, "details:$index")
            }
            "qr", "qrFromEdit" -> when {
                !hasQr || !revealed -> null
                action == "qrFromEdit" && !inEditor -> null
                inEditor -> EntryModalPlan(EntryModalEffect.EDITOR_CHILD, childAction = EntryEditorAction.QR)
                else -> EntryModalPlan(EntryModalEffect.QR, VaultSurfaceKeys.QR)
            }
            "edit" -> if (revealed) EntryModalPlan(EntryModalEffect.EDIT) else null
            "delete" -> if (inEditor) EntryModalPlan(EntryModalEffect.EDITOR_CHILD, childAction = EntryEditorAction.DELETE)
                else EntryModalPlan(EntryModalEffect.DELETE, VaultSurfaceKeys.DELETE)
            else -> null
        }
    }
}
