package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.vault.EmailEntryInput
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput

/** Identity-bound add dialog. Owns requests, never form secrets; called only on the UI thread. */
class DesktopEntryCreation(private val state: DesktopVaultState, private val save: (Entry) -> Boolean = { false }) {
    enum class Failure { INVALID_INPUT, SAVE_FAILED }
    class Request internal constructor(val initialCategory: EntryListPresentation.Category? = null) {
        internal val submission = com.fairuniversal.offlineotp.ui.portable.EditorSubmissionFlow()
        var failure: Failure? = null
            internal set
    }
    var pending: Request? = null
        private set
    private var closed = false

    fun open(category: EntryListPresentation.Category? = null) {
        if (!closed && !state.isLocked) pending = Request(category)
    }
    fun clearFailure(request: Request) {
        if (pending === request) request.failure = null
    }
    fun dismiss(request: Request) { if (pending === request) { request.submission.close(); pending = null } }
    fun close() { pending?.submission?.close(); closed = true; pending = null }

    fun submit(request: Request, input: ManualEntryInput, active: () -> Boolean = { true }): Boolean =
        submitDraft(request, active) { input.build() }
    fun submitPassword(request: Request, input: PasswordEntryInput, active: () -> Boolean = { true }): Boolean =
        submitDraft(request, active) { input.buildNew() }
    fun submitEmail(request: Request, input: EmailEntryInput, active: () -> Boolean = { true }): Boolean =
        submitDraft(request, active) { input.build() }

    /** Validate a form and lend its draft to a synchronous handoff that MUST copy it.
     * Returns true for a completed handoff, not for a persisted write. */
    fun prepare(request: Request, input: ManualEntryInput, active: () -> Boolean, handoff: (Entry) -> Unit): Boolean =
        prepareDraft(request, active, { input.build() }, handoff)
    fun preparePassword(request: Request, input: PasswordEntryInput, active: () -> Boolean, handoff: (Entry) -> Unit): Boolean =
        prepareDraft(request, active, { input.buildNew() }, handoff)
    fun prepareEmail(request: Request, input: EmailEntryInput, active: () -> Boolean, handoff: (Entry) -> Unit): Boolean =
        prepareDraft(request, active, { input.build() }, handoff)

    private fun prepareDraft(request: Request, active: () -> Boolean, build: () -> Entry, handoff: (Entry) -> Unit): Boolean {
        var callbackError: Exception? = null
        val outcome = request.submission.execute(
            before = { current(request) && active() && current(request) },
            after = { !closed && !state.isLocked && active() && pending == null },
            build = build,
            persist = { draft ->
                if (state.entries().contains(draft)) false else {
                    // Consume this request before lending its draft; the handoff must copy it.
                    pending = null
                    try { handoff(draft); true } catch (error: Exception) { callbackError = error; false }
                }
            }, release = { it.destroy() })
        callbackError?.let { throw it }
        return when (outcome) {
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.SAVED -> true // handoff only, not disk success
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.INVALID -> { request.failure = Failure.INVALID_INPUT; false }
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.FAILED -> { request.failure = Failure.SAVE_FAILED; false }
            else -> false
        }
    }

    private fun current(request: Request) = !closed && !state.isLocked && pending === request

    private fun submitDraft(request: Request, active: () -> Boolean, build: () -> Entry): Boolean {
        val outcome = request.submission.execute(
            before = { current(request) && active() && current(request) },
            after = { active() && current(request) }, build = build, persist = save,
            release = { if (!state.containsEntry(it)) it.destroy() })
        return when (outcome) {
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.SAVED -> { pending = null; true }
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.INVALID -> { request.failure = Failure.INVALID_INPUT; false }
            com.fairuniversal.offlineotp.ui.portable.EditorSubmissionOutcome.FAILED -> { request.failure = Failure.SAVE_FAILED; false }
            else -> false
        }
    }
}
