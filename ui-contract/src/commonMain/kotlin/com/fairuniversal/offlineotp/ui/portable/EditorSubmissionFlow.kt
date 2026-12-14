package com.fairuniversal.offlineotp.ui.portable

enum class EditorSubmissionOutcome { SAVED, INVALID, FAILED, STALE, BUSY }

/** UI-thread operation owner; retains no model, draft, secret or native capability.
 * An accepted save is terminal. Failed validation/storage permits explicit retry. Native writes
 * cannot be rolled back by revocation; stale completions must not publish success.
 */
class EditorSubmissionFlow {
    private var running = false
    private var retired = false
    fun close() { retired = true }
    fun <T : Any> execute(before: () -> Boolean, after: () -> Boolean, build: () -> T,
                         persist: (T) -> Boolean, release: (T) -> Unit): EditorSubmissionOutcome {
        if (running) return EditorSubmissionOutcome.BUSY
        if (retired) return EditorSubmissionOutcome.STALE
        running = true
        var value: T? = null
        fun permitted(check: () -> Boolean): Boolean = !retired && try { check() && !retired } catch (_: Exception) { false }
        return try {
            if (!permitted(before)) EditorSubmissionOutcome.STALE
            else {
                value = try { build() } catch (_: Exception) { null }
                val built = value
                if (!permitted(before)) EditorSubmissionOutcome.STALE
                else if (built == null) EditorSubmissionOutcome.INVALID
                else {
                    val saved = try { persist(built) } catch (_: Exception) { false }
                    if (!permitted(after)) { retired = true; EditorSubmissionOutcome.STALE }
                    else if (saved) { retired = true; EditorSubmissionOutcome.SAVED }
                    else EditorSubmissionOutcome.FAILED
                }
            }
        } finally {
            try { value?.let(release) } finally { running = false }
        }
    }
}

/** One outcome vocabulary for native editor adapters and portable controller completions. */
object EditorSubmissionPresentation {
    fun message(outcome: EditorSubmissionOutcome, words: VaultControllerStrings): String? = when (outcome) {
        EditorSubmissionOutcome.SAVED -> null
        EditorSubmissionOutcome.INVALID -> words.entryFieldsInvalid
        EditorSubmissionOutcome.FAILED -> words.entrySaveFailed
        EditorSubmissionOutcome.STALE -> words.entryEditorStale
        EditorSubmissionOutcome.BUSY -> words.progressSaving
    }
    fun completion(outcome: EditorSubmissionOutcome, invalid: String, failed: String,
                   success: String, safeError: String?): PortableSubmitCompletion =
        PortableSubmitCompletion(true, outcome == EditorSubmissionOutcome.SAVED, when (outcome) {
            EditorSubmissionOutcome.SAVED -> success
            EditorSubmissionOutcome.INVALID -> safeError ?: invalid
            else -> safeError ?: failed
        })
    fun outcome(saved: Boolean, invalid: Boolean = false): EditorSubmissionOutcome = when {
        saved -> EditorSubmissionOutcome.SAVED
        invalid -> EditorSubmissionOutcome.INVALID
        else -> EditorSubmissionOutcome.FAILED
    }
}
