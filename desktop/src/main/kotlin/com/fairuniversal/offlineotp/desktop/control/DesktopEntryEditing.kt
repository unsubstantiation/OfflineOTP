package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryDraft
import com.fairuniversal.offlineotp.desktop.qr.QrCodeImage
import com.fairuniversal.offlineotp.Utilities.EmailSettingsInput
import com.fairuniversal.offlineotp.ui.vault.EmailPasswordInput
import com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput

/** UI-thread edit authority: exact dialog and entry identity, not a reusable id or list position. */
class DesktopEntryEditing(private val state: DesktopVaultState, private val replace: (Entry, Entry) -> Boolean) {
    enum class Failure { INVALID_INPUT, SAVE_FAILED }
    enum class EmailMode { FULL, SETTINGS, PASSWORDS }
    class Request internal constructor(
        internal val target: Entry,
        val emailMode: EmailMode = EmailMode.FULL
    ) {
        internal val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        val emailSettings: Boolean get() = emailMode == EmailMode.SETTINGS
        val emailPasswords: Boolean get() = emailMode == EmailMode.PASSWORDS
        val isEmail: Boolean get() = target.isEmail()
        val isPassword: Boolean get() = PasswordEntryInput.supportsAny(target)
        val entryId: Long get() = target.getListId()
        var failure: Failure? = null
            internal set
    }
    var pending: Request? = null
        private set
    private var closed = false

    fun open(id: Long, emailSettings: Boolean = false) {
        openInternal(id, if (emailSettings) EmailMode.SETTINGS else EmailMode.FULL)
    }
    fun openEmailPasswords(id: Long) {
        openInternal(id, EmailMode.PASSWORDS)
    }
    private fun openInternal(id: Long, emailMode: EmailMode) {
        if (closed || state.isLocked) return
        val target = state.entries().firstOrNull { it.getListId() == id } ?: return
        if (!target.isEmail() && !PasswordEntryInput.supportsAny(target) && target.getType() !in EntryDraft.offerableTypes()) return
        if (emailMode != EmailMode.FULL && !target.isEmail()) return
        pending = Request(target, emailMode)
    }
    private fun current(request: Request): Boolean = !closed && !state.isLocked && pending === request &&
        state.entries().any { it === request.target }
    fun canShowQr(request: Request): Boolean =
        current(request) && QrCodeImage.payloadFor(request.target) != null
    fun initialInput(request: Request): ManualEntryInput? =
        if (current(request) && !request.isPassword && !request.isEmail) ManualEntryInput.forEntryEdit(request.target) else null
    fun initialPasswordInput(request: Request): PasswordEntryInput? =
        if (current(request) && request.isPassword) PasswordEntryInput.fromAnyEntry(request.target) else null

    fun initialEmailEdit(request: Request): com.fairuniversal.offlineotp.Utilities.EmailEditInput? =
        if (current(request) && request.isEmail) com.fairuniversal.offlineotp.Utilities.EmailEditInput.fromEntry(request.target) else null

    fun submitEmailEdit(request: Request, input: com.fairuniversal.offlineotp.Utilities.EmailEditInput,
                        revealed: Boolean, active: () -> Boolean): Boolean {
        if (!request.isEmail) return false
        return execute(request, revealed, active) { input.build(request.target) }
    }

    fun initialEmailSettings(request: Request): EmailSettingsInput? =
        if (current(request) && request.isEmail && request.emailSettings) EmailSettingsInput.fromEntry(request.target) else null

    fun submitEmailSettings(request: Request, input: EmailSettingsInput, revealed: Boolean, active: () -> Boolean = { true }): Boolean {
        if (!request.isEmail || !request.emailSettings) return false
        return execute(request, revealed, active) { input.build(request.target) }
    }

    fun initialEmailPasswords(request: Request): EmailPasswordInput? =
        if (current(request) && request.isEmail && !request.emailSettings) EmailPasswordInput.fromEntry(request.target) else null

    fun submitEmailPasswords(request: Request, input: EmailPasswordInput, revealed: Boolean, active: () -> Boolean = { true }): Boolean {
        if (!request.isEmail || request.emailSettings) return false
        return execute(request, revealed, active) { input.build(request.target) }
    }

    fun submitPassword(request: Request, input: PasswordEntryInput, revealed: Boolean, active: () -> Boolean = { true }): Boolean {
        if (!request.isPassword) return false
        return execute(request, revealed, active) { input.build(request.target) }
    }
    fun dismiss(request: Request) { if (pending === request) { request.submission.close(); pending = null } }
    fun close() { pending?.submission?.close(); closed = true; pending = null }

    /** [revealed] is checked against the presenter's live reveal set, never the opening frame. */
    fun submit(request: Request, input: ManualEntryInput, revealed: Boolean, active: () -> Boolean = { true }): Boolean {
        if (request.isPassword || request.isEmail) return false
        return execute(request, revealed, active) { input.build(request.target) }
    }

    private fun requestActive(request: Request) = !closed && !state.isLocked && pending === request

    private fun execute(request: Request, revealed: Boolean, active: () -> Boolean, build: () -> Entry): Boolean {
        val outcome = request.submission.execute(
            before = { revealed && current(request) && active() && current(request) },
            after = { active() && requestActive(request) },
            build = build, persist = { replace(request.target, it) },
            release = { if (!state.containsEntry(it)) it.destroy() })
        return when (outcome) {
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.SAVED -> { pending = null; true }
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.INVALID -> { request.failure = Failure.INVALID_INPUT; false }
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.FAILED -> { request.failure = Failure.SAVE_FAILED; false }
            else -> false
        }
    }
}
