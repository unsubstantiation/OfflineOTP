package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.domain.CounterAdvance
import com.fairuniversal.offlineotp.domain.EntryCommitExecutor
import com.fairuniversal.offlineotp.domain.EntryProposal

/**
 * UI-thread scheduler for a save-before-adopt entry transaction used by Compose. Proposal
 * validation, document construction and publication admission belong to the common
 * [EntryCommitExecutor]; this class only owns native scheduling: leased worker persistence,
 * result delivery on the UI thread, and locking when the session can no longer be trusted.
 * The host must prevent other mutations while busy and close this owner on lock/disposal.
 */
class DesktopEntryTransaction(private val state: DesktopVaultState, private val save: DesktopDetachedSave,
    private val lockSession: () -> Unit) : AutoCloseable {
    enum class Kind { DELETE, ADVANCE_COUNTER, SET_PIN, ADD, REPLACE }
    enum class Result { DELETED, COUNTER_ADVANCED, PIN_SAVED, ADDED, REPLACED, SAVE_FAILED }
    private val commits = EntryCommitExecutor()
    private var proposal: EntryProposal? = null
    private var ownedPin: CharArray? = null
    private var ownedDraft: Entry? = null
    private var closed = false
    private var pending = false
    val busy get() = pending

    /** Copies the caller's draft; caller retains ownership on every outcome. */
    fun submitNew(draft: Entry, active: () -> Boolean, completed: (Result) -> Unit): Boolean {
        if (closed || pending || state.isLocked) return false
        val owned = try { draft.detachedCopy() } catch (_: Exception) { return false }
        try { owned.validate() } catch (_: Exception) { owned.destroy(); return false }
        ownedDraft = owned
        val accepted = submit(owned, Kind.ADD, active, completed)
        if (!accepted) { ownedDraft?.destroy(); ownedDraft = null }
        return accepted
    }

    /** Copies the edited entry; target must still be the exact live instance. */
    fun submitReplacement(target: Entry, replacement: Entry, active: () -> Boolean, completed: (Result) -> Unit): Boolean {
        if (closed || pending || state.isLocked) return false
        val owned = try { replacement.detachedCopy() } catch (_: Exception) { return false }
        owned.preserveExtensionFieldsFrom(target)
        try { owned.validate() } catch (_: Exception) { owned.destroy(); return false }
        ownedDraft = owned
        val accepted = submit(target, Kind.REPLACE, active, completed)
        if (!accepted) { ownedDraft?.destroy(); ownedDraft = null }
        return accepted
    }

    /** Consumes pin on every outcome; immutable Entry/JSON PIN strings cannot be zeroized. */
    fun submitPin(target: Entry, pin: CharArray, active: () -> Boolean, completed: (Result) -> Unit): Boolean {
        if (closed || pending || state.isLocked || target.getType() != Entry.OTPType.MOTP || pin.isEmpty() ||
            pin.size > InputPolicy.MAX_TAG_CHARS || runCatching { InputPolicy.text(String(pin), InputPolicy.MAX_TAG_CHARS) }.isFailure) {
            pin.fill('\u0000'); return false
        }
        ownedPin = pin
        val accepted = submit(target, Kind.SET_PIN, active, completed)
        if (!accepted) { pin.fill('\u0000'); ownedPin = null }
        return accepted
    }

    fun submit(target: Entry, active: () -> Boolean, completed: (Result) -> Unit): Boolean =
        submit(target, Kind.DELETE, active, completed)

    fun submit(target: Entry, kind: Kind, active: () -> Boolean, completed: (Result) -> Unit): Boolean {
        if (closed || pending || state.isLocked) return false
        if (kind == Kind.ADD && (ownedDraft !== target || state.snapshot().contains(target))) return false
        if (kind == Kind.REPLACE && (ownedDraft == null || state.snapshot().any { it !== target && it == ownedDraft })) return false
        if (kind == Kind.SET_PIN && (ownedPin == null || target.getType() != Entry.OTPType.MOTP)) return false
        if (kind == Kind.ADVANCE_COUNTER && (!target.isCounterBased() || target.getCounter() < 0 ||
                target.getCounter() >= EntryUsage.MAX_COUNTER)) return false
        val source = state.snapshot()
        val index = if (kind == Kind.ADD) -1 else source.indexOfFirst { it === target }
        if (kind != Kind.ADD && index < 0) return false
        val sourceDocument = try { VaultJson.entriesToString(source) } catch (_: Exception) { return false }
        val proposedDocument = if (kind == Kind.ADD || kind == Kind.REPLACE) try {
            VaultJson.entriesToString(arrayListOf(if (kind == Kind.ADD) target else checkNotNull(ownedDraft)))
        } catch (_: Exception) { return false } else null
        val admission = state.commitState()
        val nextCounter = if (kind == Kind.ADVANCE_COUNTER) CounterAdvance.next(target.getCounter()) ?: return false else 0L
        val prepared = try {
            when (kind) {
                Kind.ADD -> commits.prepareAdd(sourceDocument, checkNotNull(proposedDocument), admission)
                Kind.REPLACE -> commits.prepareReplace(sourceDocument, index, checkNotNull(proposedDocument), admission)
                Kind.DELETE -> commits.prepareDelete(sourceDocument, index, admission)
                Kind.ADVANCE_COUNTER -> commits.prepareAdvanceCounter(sourceDocument, index, admission)
                Kind.SET_PIN -> commits.prepareSetPin(sourceDocument, index, String(checkNotNull(ownedPin)), admission)
            }
        } catch (_: Exception) { null } ?: return false

        fun unchanged(): Boolean = try {
            VaultJson.entriesToString(state.snapshot()) == sourceDocument
        } catch (_: Exception) { false }

        fun authorized(): Boolean {
            val live = try { active() } catch (_: Exception) { false }
            if (!live || state.isLocked || closed || !unchanged()) {
                // Never leave a potentially stale live session available for a later save.
                try { if (pending && !state.isLocked) lockSession() } finally { pending = false; abandon() }
                return false
            }
            return true
        }

        fun finish(saved: Boolean) {
            if (closed || !pending) return
            if (!saved) {
                pending = false; abandon()
                completed(Result.SAVE_FAILED)
                return
            }
            val now = state.commitState()
            if (!unchanged() || state.isLocked || !checkNotNull(proposal).complete(now.generation, now.revision, now.permitted)) {
                pending = false
                try { if (!state.isLocked) lockSession() } finally { abandon() }
                return
            }
            val result = when (kind) {
                Kind.ADD -> {
                    check(state.add(target)) { "Candidate adoption failed" }
                    ownedDraft = null // Live state now owns the entry.
                    Result.ADDED
                }
                Kind.REPLACE -> {
                    check(state.replace(target, checkNotNull(ownedDraft))) { "Replacement adoption failed" }
                    ownedDraft = null
                    Result.REPLACED
                }
                Kind.DELETE -> { state.removeAt(index); Result.DELETED }
                Kind.ADVANCE_COUNTER -> {
                    check(state.adoptCounter(target.getListId(), nextCounter)) { "Counter adoption failed" }
                    Result.COUNTER_ADVANCED
                }
                Kind.SET_PIN -> {
                    check(state.adoptPin(target.getListId(), String(checkNotNull(ownedPin)))) { "PIN adoption failed" }
                    Result.PIN_SAVED
                }
            }
            pending = false
            abandon()
            completed(result)
        }

        proposal = prepared
        pending = true
        val accepted = try {
            save.submitDocument(state, prepared.document, ::authorized) { saved -> finish(saved) }
        } catch (_: Exception) { false }
        if (!accepted) { pending = false; abandon() }
        return accepted
    }

    private fun abandon() {
        proposal?.cancel(); proposal = null
        ownedPin?.fill('\u0000'); ownedPin = null
        // An adopted draft is nulled before this runs, so only unpublished drafts are destroyed.
        ownedDraft?.destroy(); ownedDraft = null
    }

    override fun close() {
        if (closed) return
        closed = true
        save.close()
        if (pending && !state.isLocked) lockSession()
        pending = false
        abandon()
    }
}
