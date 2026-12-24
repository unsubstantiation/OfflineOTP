package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.View.EntryListPresentation


/**
 * Applies entry mutations to the unlocked [DesktopVaultState] and persists each successful one
 * through the [VaultController]. All methods fail closed: a rejected mutation never triggers a
 * vault write, and a failed persistence is reported rather than silently dropped.
 */
class EntryEditor(
    private val controller: VaultController,
    private val state: DesktopVaultState
) {
    /** Outcome of a clipboard copy request; [DesktopEntryCopy] only touches the clipboard on [Copied]. */
    sealed class TokenCopyResult {
        data class Copied(val token: String) : TokenCopyResult() {
            override fun toString(): String = "TokenCopyResult.Copied(redacted)"
        }
        /** No real token is cached yet, or the entry shows the mOTP no-PIN placeholder. */
        object Unavailable : TokenCopyResult()
        /** The copy was withheld because the usage stamp could not be committed. */
        object PersistenceFailed : TokenCopyResult()
    }

    /** Reveals or conceals these rows in one write. It is not a content change, so no backup follows. */
    fun setDetailsVisible(ids: Set<Long>, visible: Boolean): Boolean =
        state.commitDetails(ids, visible) { proposed -> controller.save(state.key, proposed, contentChanged = false) }

    /** Saves a deduplicated batch once before publishing it to the UI. Consumes incoming entries. */
    fun importEntries(incoming: List<Entry>): Int? = try {
        state.importEntries(ArrayList(incoming), System.currentTimeMillis()) { proposed -> controller.save(state.key, proposed) }
    } finally {
        // Only entries the owner adopted are retained; every other instance is wiped here.
        incoming.forEach { entry -> if (!state.containsEntry(entry)) entry.destroy() }
    }

    fun replace(existing: Entry, replacement: Entry): Boolean {
        if (!state.containsEntry(existing)) return false
        replacement.preserveExtensionFieldsFrom(existing)
        return state.commitReplace(existing, replacement) { proposed ->
            controller.save(state.key, proposed)
        }
    }

    /**
     * Moves the row at [fromDisplayed] past its neighbour [toDisplayed], the desktop counterpart of
     * Android's drag handle. The manual order lives in the vault, so the swap is persisted; the
     * move is refused (and nothing is written) whenever [EntryListPresentation.canDrag] is false,
     * exactly as Android ignores a drag in a sorted or filtered view.
     */
    fun move(fromDisplayed: Int, toDisplayed: Int): Boolean {
        if (!state.presentation.canDrag()) return false
        val from = state.presentation.sourceIndex(fromDisplayed)
        val to = state.presentation.sourceIndex(toDisplayed)
        return state.commitMove(from, to) { proposed -> controller.save(state.key, proposed) }
    }

    enum class CopyField {
        TOKEN_OR_NOTE,
        ACCOUNT,
        ENTRY_PASSWORD,
        PASSWORD,
        PASSWORD_USERNAME,
        SSH_PUBLIC_KEY,
        SSH_PRIVATE_KEY,
        SSH_PASSWORD,
        EMAIL_INCOMING_PASSWORD,
        EMAIL_OUTGOING_PASSWORD
    }

    /** A concealed entry's values cannot be copied, whatever an older frame offered. */
    internal fun mayCopy(entry: Entry): Boolean =
        !state.isLocked && state.containsEntry(entry) && entry.areDetailsVisible()

    fun copy(entry: Entry, field: CopyField): TokenCopyResult {
        if (!mayCopy(entry)) return TokenCopyResult.Unavailable
        val text = when (field) {
            CopyField.TOKEN_OR_NOTE -> when {
                entry.isNote() -> entry.getNote()
                entry.hasCopyableToken() -> entry.getCurrentOTP().orEmpty()
                else -> ""
            }
            CopyField.ACCOUNT -> entry.accountToCopy()
            CopyField.ENTRY_PASSWORD -> entry.passwordChoicesToCopy().firstOrNull()?.second.orEmpty()
            CopyField.PASSWORD -> if (entry.isPassword()) entry.getPasswordFields().value("password") else ""
            CopyField.PASSWORD_USERNAME -> if (entry.isPassword()) entry.getPasswordFields().value("username") else ""
            CopyField.SSH_PUBLIC_KEY, CopyField.SSH_PRIVATE_KEY, CopyField.SSH_PASSWORD ->
                if (entry.isSshKey()) com.fairuniversal.offlineotp.domain.SshCopyPolicy.value(
                    when (field) {
                        CopyField.SSH_PUBLIC_KEY -> com.fairuniversal.offlineotp.domain.SshCopyField.PUBLIC_KEY
                        CopyField.SSH_PRIVATE_KEY -> com.fairuniversal.offlineotp.domain.SshCopyField.PRIVATE_KEY
                        else -> com.fairuniversal.offlineotp.domain.SshCopyField.PASSWORD
                    }, entry.getSshKeys().publicKey, entry.getSshKeys().privateKey,
                    entry.getSshConnection()?.password.orEmpty()) else ""
            CopyField.EMAIL_INCOMING_PASSWORD -> if (entry.isEmail()) entry.getEmailAccount().account.optString("password").orEmpty() else ""
            CopyField.EMAIL_OUTGOING_PASSWORD -> if (entry.isEmail()) entry.getEmailAccount().identity.optString("password").orEmpty() else ""
        }
        return if (text.isEmpty()) TokenCopyResult.Unavailable else recordCopy(entry, text)
    }

    /** Copies the [index]-th password candidate from [Entry.passwordChoicesToCopy] (e.g. multi-identity email). */
    fun copyPasswordChoice(entry: Entry, index: Int): TokenCopyResult {
        if (!mayCopy(entry)) return TokenCopyResult.Unavailable
        val text = entry.passwordChoicesToCopy().getOrNull(index)?.second.orEmpty()
        return if (text.isEmpty()) TokenCopyResult.Unavailable else recordCopy(entry, text)
    }

    private fun recordCopy(entry: Entry, token: String): TokenCopyResult {
        // A use stamp is not a content change, so no backup follows a copy.
        val saved = state.recordUse(entry.getListId(), System.currentTimeMillis()) { proposed ->
            controller.save(state.key, proposed, contentChanged = false)
        }
        return if (saved) TokenCopyResult.Copied(token) else TokenCopyResult.PersistenceFailed
    }

}
