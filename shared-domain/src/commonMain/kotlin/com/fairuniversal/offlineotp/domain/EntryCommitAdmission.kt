package com.fairuniversal.offlineotp.domain

/** One serialized persistence operation's publication authority. No keys, entries or callbacks
 * retained. The host must serialize begin/write/complete with session mutation; checks cannot
 * undo IO already performed. A stale successful write must never publish into another session.
 */
class EntryCommitAdmission private constructor(private val generation: Long, private val revision: Long) {
    private var pending = true
    fun current(currentGeneration: Long, currentRevision: Long, permitted: Boolean): Boolean =
        pending && permitted && currentGeneration == generation && currentRevision == revision
    fun complete(currentGeneration: Long, currentRevision: Long, permitted: Boolean): Boolean {
        if (!pending) return false
        pending = false
        return permitted && currentGeneration == generation && currentRevision == revision
    }
    fun cancel() { pending = false }
    override fun toString() = "EntryCommitAdmission(redacted)"
    companion object {
        fun begin(generation: Long, revision: Long, permitted: Boolean): EntryCommitAdmission? =
            if (!permitted || generation < 0 || revision !in 0 until Long.MAX_VALUE) null
            else EntryCommitAdmission(generation, revision)
    }
}

enum class EntryPersistenceDecision { SAVED, FAILED, RECOVERY_REQUIRED, STALE }
class EntryCommitState(val generation: Long, val revision: Long, val permitted: Boolean)
interface EntryCommitPort {
    @Throws(Exception::class) fun state(): EntryCommitState
    @Throws(Exception::class) fun persist(): EntryPersistenceDecision
}

/** Synchronous commit orchestration. Host serializes capability calls and publication; state
 * callbacks do not provide a lock. A stale post-write result is rejected, never rolled back.
 * Native failure classification is explicit; no exception can authorize live publication.
 * Proposal builders are shared with hosts that must persist on a worker: those hosts prepare a
 * proposal here, persist its exact document, then complete the same admission before adopting.
 */
class EntryCommitExecutor {
    private var active = false
    private val codec = EntryModelCodec()

    private sealed class Built {
        class Ready(val document: String) : Built()
        object Invalid : Built()
        object Stale : Built()
    }

    fun execute(admission: EntryCommitAdmission, port: EntryCommitPort): EntryPersistenceDecision {
        if (active) { admission.cancel(); return EntryPersistenceDecision.STALE }
        active = true
        try {
            val before = port.state()
            if (!admission.current(before.generation, before.revision, before.permitted))
                return EntryPersistenceDecision.STALE
            val result = port.persist()
            if (result != EntryPersistenceDecision.SAVED) return result
            val after = port.state()
            return if (admission.complete(after.generation, after.revision, after.permitted))
                EntryPersistenceDecision.SAVED else EntryPersistenceDecision.STALE
        } catch (_: Exception) { return EntryPersistenceDecision.FAILED }
        finally { admission.cancel(); active = false }
    }

    /** Prepare a deletion; the host persists [EntryProposal.document] and completes the proposal. */
    fun prepareDelete(document: String, index: Int, state: EntryCommitState): EntryProposal? =
        proposalFor({ deleteBuilt(document, index) }, state)
    fun prepareAdd(document: String, entryDocument: String, state: EntryCommitState): EntryProposal? =
        proposalFor({ addBuilt(document, entryDocument) }, state)
    fun prepareReplace(document: String, index: Int, entryDocument: String, state: EntryCommitState): EntryProposal? =
        proposalFor({ replaceBuilt(document, index, entryDocument) }, state)
    fun prepareReplaceAll(document: String, state: EntryCommitState): EntryProposal? =
        proposalFor({ replaceAllBuilt(document) }, state)
    fun prepareAdvanceCounter(document: String, index: Int, state: EntryCommitState): EntryProposal? =
        proposalFor({ advanceBuilt(document, index) }, state)
    fun prepareSetPin(document: String, index: Int, pin: String, state: EntryCommitState): EntryProposal? =
        proposalFor({ pinBuilt(document, index, pin) }, state)

    fun delete(document: String, index: Int, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ deleteBuilt(document, index) }, port)

    fun setTags(document: String, index: Int, tags: List<String>, port: EntryDocumentCommitPort): EntryPersistenceDecision {
        val cleaned = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.size > EntryMetadata.MAX_TAGS || cleaned.any { it.length > EntryMetadata.MAX_TAG_CHARS })
            return EntryPersistenceDecision.FAILED
        return attempt({ patchBuilt(document, index, "tags", EntryArray(cleaned.map { EntryText(it) }).json()) }, port)
    }

    fun setThumbnail(document: String, index: Int, name: String, port: EntryDocumentCommitPort): EntryPersistenceDecision {
        if (name.length > EntryMetadata.MAX_TEXT_CHARS) return EntryPersistenceDecision.FAILED
        return attempt({ patchBuilt(document, index, "thumbnail", EntryText(name).json()) }, port)
    }

    fun setCounter(document: String, index: Int, counter: Long, port: EntryDocumentCommitPort): EntryPersistenceDecision {
        if (counter < 0L || counter >= Long.MAX_VALUE) return EntryPersistenceDecision.FAILED
        return attempt({ counterBuilt(document, index, counter) }, port)
    }

    /** Advance an HOTP counter by the shared [CounterAdvance] rule; no caller derives its own next value. */
    fun advanceCounter(document: String, index: Int, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ advanceBuilt(document, index) }, port)

    fun setPin(document: String, index: Int, pin: String, port: EntryDocumentCommitPort): EntryPersistenceDecision {
        if (pin.isEmpty() || pin.length > EntryMetadata.MAX_TAG_CHARS) return EntryPersistenceDecision.FAILED
        return attempt({ pinBuilt(document, index, pin) }, port)
    }

    /** Stamp one use: last-used and the incremented frequency are validated together before write. */
    fun recordUse(document: String, index: Int, now: Long, port: EntryDocumentCommitPort): EntryPersistenceDecision {
        if (now < 0L) return EntryPersistenceDecision.FAILED
        return attempt({ useBuilt(document, index, now) }, port)
    }

    /** Reveal/conceal is a validated field patch; no live entry changes before persistence. */
    fun setDetailsVisible(document: String, index: Int, visible: Boolean, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ patchBuilt(document, index, "details_visible", EntryBoolean(visible).json()) }, port)

    /** Append one validated record. Duplicate accounts and the shared entry ceiling are refused. */
    fun add(document: String, entryDocument: String, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ addBuilt(document, entryDocument) }, port)

    /** Replace one validated record, refusing a duplicate account elsewhere in the document. */
    fun replace(document: String, index: Int, entryDocument: String, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ replaceBuilt(document, index, entryDocument) }, port)

    /** Replace the whole document (restore/install): every record is validated before one write. */
    fun replaceAll(document: String, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ replaceAllBuilt(document) }, port)

    /** Swap two records in the manual order; the document order is the order both clients persist. */
    fun swap(document: String, from: Int, to: Int, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        attempt({ swapBuilt(document, from, to) }, port)

    /** Validate, deduplicate and stamp a batch before one write. Accepted indices are reported so
     * the caller adopts exactly the records common published, in document order. */
    fun importEntries(document: String, incomingDocument: String, now: Long,
        port: EntryDocumentCommitPort): EntryImportOutcome {
        if (now < 0L) return EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED)
        if (active) return EntryImportOutcome(emptyList(), EntryPersistenceDecision.STALE)
        return try {
            val models = codec.decode(document).models
                ?: return EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED)
            val incoming = codec.decode(incomingDocument).models
                ?: return EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED)
            val seen = models.toMutableList()
            val accepted = ArrayList<Int>()
            val stamped = ArrayList<String>()
            for ((index, model) in incoming.withIndex()) {
                if (seen.any { it == model }) continue
                if (seen.size >= EntryDocumentCodec.MAX_ENTRIES)
                    return EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED)
                seen.add(model); accepted.add(index)
                stamped.add(codec.replacingField(model.recordJson, "last_used", now.toString())?.recordJson
                    ?: return EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED))
            }
            if (accepted.isEmpty()) return EntryImportOutcome(emptyList(), EntryPersistenceDecision.SAVED)
            val proposal = codec.encodeRecords(models.map { it.recordJson } + stamped)
                ?: return EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED)
            EntryImportOutcome(accepted, commitDocument(proposal, port))
        } catch (_: Exception) { EntryImportOutcome(emptyList(), EntryPersistenceDecision.FAILED) }
    }

    private fun deleteBuilt(document: String, index: Int): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        if (index !in models.indices) return Built.Stale
        return Built.Ready(models.filterIndexed { position, _ -> position != index }
            .joinToString(",", "[", "]") { it.recordJson })
    }

    private fun patchBuilt(document: String, index: Int, name: String, value: String, kind: String? = null): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        val target = models.getOrNull(index) ?: return Built.Stale
        if (kind != null && target.kind != kind) return Built.Invalid
        val replacement = codec.replacingField(target.recordJson, name, value) ?: return Built.Invalid
        return Built.Ready(codec.encodeRecords(models.mapIndexed { position, model ->
            if (position == index) replacement.recordJson else model.recordJson
        }) ?: return Built.Invalid)
    }

    private fun counterBuilt(document: String, index: Int, counter: Long): Built =
        patchBuilt(document, index, "counter", counter.toString(), kind = "HOTP")

    private fun pinBuilt(document: String, index: Int, pin: String): Built =
        patchBuilt(document, index, "pin", EntryText(pin).json(), kind = "MOTP")

    private fun advanceBuilt(document: String, index: Int): Built {
        val target = codec.decode(document).models?.getOrNull(index) ?: return Built.Invalid
        if (target.kind != "HOTP") return Built.Invalid
        val next = CounterAdvance.next(target.counter) ?: return Built.Invalid
        return counterBuilt(document, index, next)
    }

    private fun useBuilt(document: String, index: Int, now: Long): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        val target = models.getOrNull(index) ?: return Built.Stale
        if (target.usedFrequency < 0L || target.usedFrequency >= Long.MAX_VALUE) return Built.Invalid
        val used = codec.replacingField(target.recordJson, "last_used", now.toString()) ?: return Built.Invalid
        val stamped = codec.replacingField(used.recordJson, "used_frequency", (target.usedFrequency + 1).toString())
            ?.recordJson ?: return Built.Invalid
        return Built.Ready(codec.encodeRecords(models.mapIndexed { position, model ->
            if (position == index) stamped else model.recordJson
        }) ?: return Built.Invalid)
    }

    private fun addBuilt(document: String, entryDocument: String): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        if (models.size >= EntryDocumentCodec.MAX_ENTRIES) return Built.Invalid
        val addition = codec.decode(entryDocument).models?.singleOrNull() ?: return Built.Invalid
        if (models.any { it == addition }) return Built.Invalid
        return Built.Ready(codec.encodeRecords(models.map { it.recordJson } + addition.recordJson) ?: return Built.Invalid)
    }

    private fun replaceBuilt(document: String, index: Int, entryDocument: String): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        if (index !in models.indices) return Built.Stale
        val replacement = codec.decode(entryDocument).models?.singleOrNull() ?: return Built.Invalid
        if (models.indices.any { it != index && models[it] == replacement }) return Built.Invalid
        return Built.Ready(codec.encodeRecords(models.mapIndexed { position, model ->
            if (position == index) replacement.recordJson else model.recordJson
        }) ?: return Built.Invalid)
    }

    private fun replaceAllBuilt(document: String): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        if (models.size > EntryDocumentCodec.MAX_ENTRIES) return Built.Invalid
        return Built.Ready(codec.encodeRecords(models.map { it.recordJson }) ?: return Built.Invalid)
    }

    private fun swapBuilt(document: String, from: Int, to: Int): Built {
        val models = codec.decode(document).models ?: return Built.Invalid
        if (from !in models.indices || to !in models.indices || from == to) return Built.Stale
        val records = models.map { it.recordJson }.toMutableList()
        val held = records[from]; records[from] = records[to]; records[to] = held
        return Built.Ready(codec.encodeRecords(records) ?: return Built.Invalid)
    }

    private fun attempt(build: () -> Built, port: EntryDocumentCommitPort): EntryPersistenceDecision =
        try { commitBuilt(build(), port) } catch (_: Exception) { EntryPersistenceDecision.FAILED }

    private fun proposalFor(build: () -> Built, state: EntryCommitState): EntryProposal? = try {
        val ready = build() as? Built.Ready
        if (ready == null) null
        else EntryCommitAdmission.begin(state.generation, state.revision, state.permitted)
            ?.let { EntryProposal(ready.document, it) }
    } catch (_: Exception) { null }

    private fun commitBuilt(built: Built, port: EntryDocumentCommitPort): EntryPersistenceDecision = when (built) {
        Built.Invalid -> EntryPersistenceDecision.FAILED
        Built.Stale -> EntryPersistenceDecision.STALE
        is Built.Ready -> commitDocument(built.document, port)
    }

    private fun commitDocument(document: String, port: EntryDocumentCommitPort): EntryPersistenceDecision {
        val before = port.state()
        val admission = EntryCommitAdmission.begin(before.generation, before.revision, before.permitted)
            ?: return EntryPersistenceDecision.STALE
        return execute(admission, object : EntryCommitPort {
            override fun state() = port.state()
            override fun persist() = port.persist(document)
        })
    }

    override fun toString() = "EntryCommitExecutor(redacted)"
}

/** A validated complete proposal plus its one-shot publication admission. Holding one grants no
 * lock: the host must still serialize persistence and session/list mutation around it. A native
 * scheduler may carry this across threads, but current/complete/cancel stay single-use.
 */
class EntryProposal internal constructor(val document: String, private val admission: EntryCommitAdmission) {
    fun current(generation: Long, revision: Long, permitted: Boolean): Boolean =
        admission.current(generation, revision, permitted)
    fun complete(generation: Long, revision: Long, permitted: Boolean): Boolean =
        admission.complete(generation, revision, permitted)
    fun cancel() = admission.cancel()
    override fun toString() = "EntryProposal(redacted)"
}

/** Outcome of a batch import: the accepted incoming indices, in order, and the commit decision. */
class EntryImportOutcome internal constructor(val accepted: List<Int>,
    val decision: EntryPersistenceDecision) {
    val count: Int get() = accepted.size
    override fun toString() = "EntryImportOutcome(count=$count, decision=$decision)"
}

interface EntryDocumentCommitPort {
    @Throws(Exception::class) fun state(): EntryCommitState
    /** Persist exactly this complete proposal; never mutate the authoritative live models. */
    @Throws(Exception::class) fun persist(document: String): EntryPersistenceDecision
}
