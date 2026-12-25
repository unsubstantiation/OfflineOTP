package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.View.EntryListPresentation

/**
 * Authoritative JVM/Android state of an unlocked vault: the session key, the [EntryList] and its
 * [EntryListPresentation] (all sort/search/tag filtering stays in `:jvm-adapters`), the session generation,
 * the model revision and every persisting mutation.
 *
 * This is host-neutral engine state, not desktop-only state: it lives in the shared frame module so
 * the Compose desktop host and the Android host read one owner instead of each keeping its own list
 * and key lifetime. Hosts supply capabilities only — the persistence callback for their storage and
 * [wipeKey] for their key type; admission, adoption, key replacement, token refresh and when a key
 * must be wiped are decided here, so no host re-derives that workflow.
 *
 * The live list is private. Hosts read borrowed entries through [entries], [entryAt], [entryById]
 * and [containsEntry], and can never resize or reorder the vault: order and content change only
 * through a proposal this class persisted first. The selection — query, order, tab — belongs
 * to the shared presenter, which applies it to [projection] every frame, so there is exactly one
 * owner of what the list shows.
 */
open class VaultSessionState<K : Any>(
    key: K,
    private val wipeKey: (K) -> Unit,
    private val entries: EntryList = EntryList()
) {

    private var modelRevision = 0L
    private fun changed() { if (modelRevision < Long.MAX_VALUE) modelRevision++ }
    private val entryCommits = com.fairuniversal.offlineotp.domain.EntryCommitExecutor()

    private val session = com.fairuniversal.offlineotp.domain.SessionAuthority().apply { activate(0, true) }
    // Detached export workers read only this mirror of the shared authority's generation; the
    // authority itself stays the single lock/rekey truth on the UI thread.
    @Volatile private var publishedGeneration = session.generation
    val generation: Long get() = publishedGeneration
    val isLocked: Boolean get() = session.phase != com.fairuniversal.offlineotp.domain.SessionPhase.UNLOCKED

    var key: K = key
        private set

    val presentation: EntryListPresentation = EntryListPresentation(entries).apply {
        showReorderedEntries()
    }

    private val filteredProjection = VaultProjection(entries, presentation)

    /** The live projection both the desktop and Compose read; mutations re-apply through it. */
    val projection: VaultProjection get() = filteredProjection

    /** Zeroizes every in-memory entry and clears the projection when locking the vault. */
    fun lock() {
        if (isLocked) return
        session.lock(com.fairuniversal.offlineotp.domain.SessionLockReason.EXPLICIT)
        publishedGeneration = session.generation
        val current = ArrayList(entries.getEntries())
        while (entries.getEntries().isNotEmpty()) entries.removeEntry(entries.getEntries().size - 1)
        current.forEach { it.destroy() }
        refreshProjection()
        runCatching { wipeKey(key) }
    }

    /** Issuer lookup for duplicate policy; no caller receives the mutable live entry list. */
    fun hasIssuer(issuer: String): Boolean = entries.hasIssuer(issuer)

    /** Replaces the list contents after an unlock or restore and resets the projection. */
    fun load(loaded: ArrayList<Entry>) {
        // A restore discards every previously loaded entry; zeroize its owned seeds (Android
        // parity) before dropping the references.
        entries.getEntries().forEach { it.destroy() }
        entries.updateEntries(loaded, true)
        refreshProjection()
    }

    /** Persist a whole restored document through common validation and admission before the live
     * list is replaced. A rejected or stale commit leaves the current vault untouched. */
    fun commitRestored(restored: ArrayList<Entry>, destroyPrevious: Boolean,
        persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        if (restored.toHashSet().size != restored.size) return false
        if (restored.size > InputPolicy.MAX_ENTRIES) return false
        val restoredDocument = runCatching {
            com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(restored)
        }.getOrNull() ?: return false
        return commit(entries.getEntries(), persist, { _, port ->
            entryCommits.replaceAll(restoredDocument, port)
        }) {
            adoptRestored(restored, destroyPrevious)
        }
    }

    private fun adoptRestored(restored: ArrayList<Entry>, destroyPrevious: Boolean) {
        val previous = ArrayList(entries.getEntries())
        while (entries.getEntries().isNotEmpty()) entries.removeEntry(entries.getEntries().size - 1)
        if (destroyPrevious) previous.forEach { it.destroy() }
        check(entries.addDistinctEntries(restored)) { "Duplicate entries in a restore" }
    }

    /** Adds a new entry; returns false when an equal entry already exists. */
    fun add(entry: Entry): Boolean {
        val added = entries.addEntry(entry)
        if (added) refreshProjection()
        return added
    }

    /** Removes the entry at the source-list position and returns it for cleanup. */
    fun removeAt(position: Int): Entry? {
        if (position < 0 || position >= entries.getEntries().size) return null
        val removed = entries.getEntry(position)
        entries.removeEntry(position)
        removed.destroy()
        refreshProjection()
        return removed
    }

    /** Explicit edits stage common documents; callbacks persist detached entries, never live ones. */
    fun setCounter(id: Long, counter: Long, persist: (ArrayList<Entry>) -> Boolean): Boolean =
        if (!com.fairuniversal.offlineotp.domain.CounterAdvance.isValidValue(counter)) false else editEntry(id, persist, { document, index, port -> entryCommits.setCounter(document, index, counter, port) }) { live, proposed ->
            live.setCounter(proposed.getCounter()); live.updateOTP(true)
        }

    /** Persists the reveal state of these rows in one write before publishing it. A failed write
     * leaves them concealed in memory even if disk still says revealed: this path fails closed. */
    fun commitDetails(ids: Set<Long>, visible: Boolean, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val source = entries.getEntries()
        val targets = source.indices.filter { source[it].getListId() in ids }
        if (targets.isEmpty()) return false
        val rows = targets.map { source[it] }
        val accepted = commit(source, persist, { document, port ->
            entryCommits.setDetailsVisible(document, targets, visible, port)
        }) { rows.forEach { it.setDetailsVisible(visible) } }
        if (!accepted && !isLocked) rows.forEach { it.setDetailsVisible(false) }
        return accepted
    }

    /** Admission state for hosts that persist a prepared proposal on a worker thread. UI thread only. */
    fun commitState(): com.fairuniversal.offlineotp.domain.EntryCommitState =
        com.fairuniversal.offlineotp.domain.EntryCommitState(generation, modelRevision,
            !isLocked && modelRevision < Long.MAX_VALUE)

    /** Publishes an already-persisted counter into the live entry; no second write happens. */
    fun adoptCounter(id: Long, counter: Long): Boolean {
        if (isLocked) return false
        val entry = entries.getEntries().firstOrNull { it.getListId() == id } ?: return false
        entry.setCounter(counter); entry.updateOTP(true); changed()
        return true
    }

    /** Publishes an already-persisted mOTP PIN into the live entry; no second write happens. */
    fun adoptPin(id: Long, pin: String): Boolean {
        if (isLocked) return false
        val entry = entries.getEntries().firstOrNull { it.getListId() == id } ?: return false
        entry.setPin(pin); entry.updateOTP(true); changed()
        return true
    }

    /** Stamps usage metadata on adoption without changing manual order. */
    fun recordUse(id: Long, now: Long, persist: (ArrayList<Entry>) -> Boolean): Boolean =
        editEntry(id, persist, { document, index, port -> entryCommits.recordUse(document, index, now, port) }) { live, proposed ->
            live.setLastUsed(proposed.getLastUsed())
            live.setUsedFrequency(proposed.getUsedFrequency())
        }

    /** Stages a full-record replacement at the still-live target; adoption replaces after success. */
    fun commitReplace(existing: Entry, replacement: Entry, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val source = entries.getEntries()
        val index = source.indexOfFirst { it === existing }
        if (index < 0) return false
        val document = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }.getOrNull() ?: return false
        val replacementDocument = runCatching {
            com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(arrayListOf(replacement))
        }.getOrNull() ?: return false
        return commit(source, persist, { _, port -> entryCommits.replace(document, index, replacementDocument, port) }) {
            check(entries.replaceEntry(index, replacement))
            existing.destroy()
        }
    }

    /** Stages a manual-order swap by source indices; presentation order follows on adoption. */
    fun commitMove(from: Int, to: Int, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val source = entries.getEntries()
        if (from !in source.indices || to !in source.indices || from == to) return false
        val document = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }.getOrNull() ?: return false
        return commit(source, persist, { _, port -> entryCommits.swap(document, from, to, port) }) {
            entries.swapEntries(from, to)
            presentation.showReorderedEntries()
        }
    }

    /** One admission/persist/readback port shared by every desktop document mutation. */
    private fun documentPort(source: ArrayList<Entry>, sourceDocument: String,
        persist: (ArrayList<Entry>) -> Boolean,
        onProposal: (ArrayList<Entry>) -> Unit): com.fairuniversal.offlineotp.domain.EntryDocumentCommitPort {
        val expectedGeneration = generation
        return object : com.fairuniversal.offlineotp.domain.EntryDocumentCommitPort {
            override fun state(): com.fairuniversal.offlineotp.domain.EntryCommitState {
                val current = entries.getEntries()
                val unchanged = current.size == source.size && current.indices.all { current[it] === source[it] } &&
                    runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(current) == sourceDocument }.getOrDefault(false)
                return com.fairuniversal.offlineotp.domain.EntryCommitState(generation, modelRevision,
                    modelRevision < Long.MAX_VALUE && !isLocked && generation == expectedGeneration && unchanged)
            }
            override fun persist(document: String): com.fairuniversal.offlineotp.domain.EntryPersistenceDecision {
                val detached = com.fairuniversal.offlineotp.Database.VaultJson.stringToEntries(document)
                onProposal(detached)
                val proposedRecords = com.fairuniversal.offlineotp.domain.EntryModelCodec().decode(document).models?.map { it.recordJson }
                val saved = persist(detached)
                val persistedRecords = com.fairuniversal.offlineotp.domain.EntryModelCodec().decode(
                    com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(detached)).models?.map { it.recordJson }
                return if (saved && proposedRecords != null && proposedRecords == persistedRecords)
                    com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.SAVED
                else com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.FAILED
            }
        }
    }

    private fun editEntry(id: Long, persist: (ArrayList<Entry>) -> Boolean,
        stage: (String, Int, com.fairuniversal.offlineotp.domain.EntryDocumentCommitPort) -> com.fairuniversal.offlineotp.domain.EntryPersistenceDecision,
        adopt: (Entry, Entry) -> Unit): Boolean {
        if (isLocked) return false
        val source = entries.getEntries()
        val index = source.indexOfFirst { it.getListId() == id }
        if (index < 0) return false
        val document = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }.getOrNull() ?: return false
        var proposal: ArrayList<Entry>? = null
        return try {
            val result = stage(document, index, documentPort(source, document, persist) { proposal = it })
            if (result != com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.SAVED) false
            else {
                adopt(source[index], checkNotNull(proposal)[index])
                refreshProjection()
                true
            }
        } finally { proposal?.forEach { it.destroy() } }
    }

    /** Stages one admission/persist/readback/adopt sequence over the current source list. */
    private fun commit(source: ArrayList<Entry>, persist: (ArrayList<Entry>) -> Boolean,
        stage: (String, com.fairuniversal.offlineotp.domain.EntryDocumentCommitPort) -> com.fairuniversal.offlineotp.domain.EntryPersistenceDecision,
        adopt: (ArrayList<Entry>) -> Unit): Boolean {
        if (isLocked) return false
        val document = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }.getOrNull() ?: return false
        var proposal: ArrayList<Entry>? = null
        return try {
            val result = stage(document, documentPort(source, document, persist) { proposal = it })
            if (result != com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.SAVED) false
            else {
                adopt(checkNotNull(proposal))
                refreshProjection()
                true
            }
        } finally { proposal?.forEach { it.destroy() } }
    }

    /** Validates, deduplicates, ceilings and stamps the whole batch in common before one write.
     * Returns the accepted count, or null when nothing was written. Adopted entries keep their
     * native identity so the caller can transfer ownership instead of copying. */
    fun importEntries(incoming: ArrayList<Entry>, now: Long,
        persist: (ArrayList<Entry>) -> Boolean): Int? {
        if (isLocked) return null
        // An import is shown, not concealed, so the document written below carries it; the vault's
        // own entries are untouched. See [com.fairuniversal.offlineotp.Utilities.NewEntries].
        com.fairuniversal.offlineotp.Utilities.NewEntries.show(incoming)
        val source = entries.getEntries()
        val document = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }.getOrNull() ?: return null
        val incomingDocument = runCatching {
            com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(incoming)
        }.getOrNull() ?: return null
        var proposal: ArrayList<Entry>? = null
        return try {
            val outcome = entryCommits.importEntries(document, incomingDocument, now,
                documentPort(source, document, persist) { proposal = it })
            if (outcome.decision != com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.SAVED) null
            else if (outcome.accepted.isEmpty()) 0
            else {
                val committed = checkNotNull(proposal)
                for ((position, index) in outcome.accepted.withIndex()) {
                    val entry = incoming[index]
                    entry.setLastUsed(committed[source.size + position].getLastUsed())
                    entry.updateOTP(false)
                    check(entries.addEntry(entry))
                }
                refreshProjection()
                outcome.count
            }
        } finally { proposal?.forEach { it.destroy() } }
    }

    /** Borrowed read view for rendering and export capabilities. The list is unmodifiable, so a
     * host cannot reorder or resize the vault through it; the entries it holds are the live
     * instances the projections read. Persistence callbacks receive their own detached entries. */
    fun entries(): List<Entry> = java.util.Collections.unmodifiableList(entries.getEntries())

    /** Number of live entries, for hosts that only need a count. */
    fun size(): Int = entries.getEntries().size

    /** Borrowed read of one source-list position, or null when that row no longer exists. */
    fun entryAt(position: Int): Entry? = entries.getEntries().getOrNull(position)

    /** Borrowed read by stable list id; null once that entry is gone. */
    fun entryById(id: Long): Entry? = entries.getEntries().firstOrNull { it.getListId() == id }

    /** Identity containment for delayed confirmations: a reused row or list id is not the entry. */
    fun containsEntry(entry: Entry): Boolean = entries.getEntries().any { it === entry }

    /**
     * Invalidates the shared presentation after a mutation, without destroying entries. The
     * presenter owns the selection; the projection re-applies the last selection the presenter
     * applied when the next frame is built, so this vault keeps no filter of its own and no frame
     * re-filters unless something changed.
     */
    fun refreshProjection() {
        changed()
        filteredProjection.invalidate()
    }

}
