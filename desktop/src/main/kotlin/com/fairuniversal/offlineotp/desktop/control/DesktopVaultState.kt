package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultFilterCombination
import com.fairuniversal.offlineotp.ui.vault.VaultProjection

import javax.crypto.SecretKey

/**
 * Headless, Swing-free state of an unlocked desktop vault. It owns the [SecretKey] needed for
 * saves, the shared [EntryList] and its [EntryListPresentation] (all sort/search/tag filtering
 * stays in `:core`), and exposes exactly the mutations the dialogs and menus trigger. The frame
 * only observes [presentation] through its table model, so every branch here is unit-testable
 * without a display.
 *
 * The selection — query, tags, order, tab — is one [VaultFilter] applied through
 * [VaultProjection], the same value the Compose screen holds. This class used to keep four separate
 * fields and re-run the search/tag composition itself, which was the desktop's second copy of a rule
 * that already differed from Android's (here a search and a tag selection both narrow the list, so
 * the combination is [VaultFilterCombination.SEARCH_AND_TAGS]).
 */
class DesktopVaultState(key: SecretKey, private val entries: EntryList = EntryList()) {

    private var modelRevision = 0L
    private fun changed() { if (modelRevision < Long.MAX_VALUE) modelRevision++ }
    private val entryCommits = com.fairuniversal.offlineotp.domain.EntryCommitExecutor()

    private val session = com.fairuniversal.offlineotp.domain.SessionAuthority().apply { activate(0, true) }
    // Detached export workers read only this mirror of the shared authority's generation; the
    // authority itself stays the single lock/rekey truth on the UI thread.
    @Volatile private var publishedGeneration = session.generation
    val generation: Long get() = publishedGeneration
    val isLocked: Boolean get() = session.phase != com.fairuniversal.offlineotp.domain.SessionPhase.UNLOCKED

    var key: SecretKey = key
        private set

    val presentation: EntryListPresentation = EntryListPresentation(entries).apply {
        showReorderedEntries()
    }

    /** The desktop's selection: a search and a tag choice narrow together. */
    private var filter = VaultFilter(combination = VaultFilterCombination.SEARCH_AND_TAGS)

    private val filteredProjection = VaultProjection(entries, presentation)

    /** The live projection both the desktop and Compose read; mutations re-apply through it. */
    val projection: VaultProjection get() = filteredProjection

    /** Replaces the session key after a password change without losing open UI state. */
    fun updateKey(newKey: SecretKey) {
        check(!isLocked && session.activate(session.generation, key !== newKey) == null) { "Session revoked" }
        publishedGeneration = session.generation
        check(!isLocked) { "Session revoked" }
        val oldKey = this.key
        this.key = newKey
        if (oldKey !== newKey) runCatching { oldKey.destroy() }
    }

    /** Zeroizes every in-memory entry and clears the projection when locking the vault. */
    fun lock() {
        if (isLocked) return
        session.lock(com.fairuniversal.offlineotp.domain.SessionLockReason.EXPLICIT)
        publishedGeneration = session.generation
        val current = ArrayList(entries.getEntries())
        while (entries.getEntries().isNotEmpty()) entries.removeEntry(entries.getEntries().size - 1)
        current.forEach { it.destroy() }
        filter = VaultFilter(combination = VaultFilterCombination.SEARCH_AND_TAGS)
        refreshProjection()
        runCatching { key.destroy() }
    }

    /** Issuer lookup for duplicate policy; no caller receives the mutable live entry list. */
    fun hasIssuer(issuer: String): Boolean = entries.hasIssuer(issuer)

    /** Returns the active tag filter tuple (`selectedTags`, `includeUntagged`, `functionality`). */
    fun activeTagFilter(): Triple<List<String>, Boolean, Constants.TagFunctionality> =
        Triple(filter.selectedTags, filter.untaggedSelected, filter.tagFunctionality)

    /**
     * The selection this vault is showing. Read-only: the frame widget keeps its own copy while the
     * user types, and hands changes back through the `apply*` methods below.
     */
    fun currentFilter(): VaultFilter = filter

    /** Replaces the list contents after an unlock or restore and resets the projection. */
    fun load(loaded: ArrayList<Entry>) {
        // A restore discards every previously loaded entry; zeroize its owned seeds (Android
        // parity) before dropping the references.
        entries.getEntries().forEach { it.destroy() }
        entries.updateEntries(loaded, true)
        refreshProjection()
    }

    /**
     * Installs the list a restore produced. Android's restore screen offers a **Replace existing
     * entries** switch (off by default, i.e. merge), so [destroyPrevious] is only true for a
     * replace: in merge mode the entries already in the vault are part of [restored] and must keep
     * their secrets, while a replace zeroizes the entries the backup dropped.
     */
    fun installRestored(restored: ArrayList<Entry>, destroyPrevious: Boolean) {
        require(restored.toHashSet().size == restored.size) { "Duplicate entries in a restore" }
        adoptRestored(restored, destroyPrevious)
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

    /** Replaces [existing] with [replacement], preserving the manual order position and list id. */
    fun replace(existing: Entry, replacement: Entry): Boolean {
        val index = entries.indexOf(existing)
        if (index < 0) return false
        val replaced = entries.replaceEntry(index, replacement)
        if (replaced) {
            // The old instance leaves the list for good; wipe the seed it still owns.
            existing.destroy()
            refreshProjection()
        }
        return replaced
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

    /** Advances an HOTP counter by persisting the shared rule's proposed counter, never a live mutation. */
    fun advanceCounter(id: Long, persist: (ArrayList<Entry>) -> Boolean): Boolean =
        editEntry(id, persist, { document, index, port ->
            entryCommits.advanceCounter(document, index, port)
        }) { live, proposed ->
            live.setCounter(proposed.getCounter()); live.updateOTP(true)
        }

    /** Submits an mOTP PIN through the same detached proposal path; live state changes on adoption only. */
    fun submitPin(id: Long, pin: String, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val entry = entries.getEntries().firstOrNull { it.getListId() == id } ?: return false
        if (entry.getType() != Entry.OTPType.MOTP || pin.isEmpty()) return false
        if (runCatching { InputPolicy.text(pin, InputPolicy.MAX_TAG_CHARS) }.isFailure) return false
        return editEntry(id, persist, { document, index, port ->
            entryCommits.setPin(document, index, pin, port)
        }) { live, proposed ->
            live.setPin(proposed.getPin()); live.updateOTP(true)
        }
    }

    /** Explicit edits stage common documents; callbacks persist detached entries, never live ones. */
    fun setCounter(id: Long, counter: Long, persist: (ArrayList<Entry>) -> Boolean): Boolean =
        if (counter >= EntryUsage.MAX_COUNTER) false else editEntry(id, persist, { document, index, port -> entryCommits.setCounter(document, index, counter, port) }) { live, proposed ->
            live.setCounter(proposed.getCounter()); live.updateOTP(true)
        }

    fun setTags(id: Long, tags: List<String>, persist: (ArrayList<Entry>) -> Boolean): Boolean =
        editEntry(id, persist, { document, index, port -> entryCommits.setTags(document, index, tags, port) }) { live, proposed ->
            live.setTags(ArrayList(proposed.getTags()))
        }

    fun setThumbnail(id: Long, name: String, persist: (ArrayList<Entry>) -> Boolean): Boolean =
        editEntry(id, persist, { document, index, port -> entryCommits.setThumbnail(document, index, com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog.normalizeName(name), port) }) { live, proposed ->
            live.setThumbnailName(proposed.getThumbnailName())
        }

    /** Persist the reveal before publishing it. A failed write leaves the row concealed in memory
     * even if disk still says revealed, which is the deliberate fail-closed rule this path had. */
    fun commitDetails(id: Long, visible: Boolean, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val live = entries.getEntries().firstOrNull { it.getListId() == id } ?: return false
        val accepted = editEntry(id, persist, { document, index, port ->
            entryCommits.setDetailsVisible(document, index, visible, port)
        }) { entry, _ -> entry.setDetailsVisible(visible) }
        if (!accepted && !isLocked) live.setDetailsVisible(false)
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

    /** Stamps a use through the common proposal path; the usage order changes only on adoption. */
    fun recordUse(id: Long, now: Long = System.currentTimeMillis(), persist: (ArrayList<Entry>) -> Boolean): Boolean =
        editEntry(id, persist, { document, index, port -> entryCommits.recordUse(document, index, now, port) }) { live, proposed ->
            live.setLastUsed(proposed.getLastUsed())
            live.setUsedFrequency(proposed.getUsedFrequency())
            presentation.resortAfterUsage()
        }

    /** Stages one validated record append; the live list changes only after accepted persistence. */
    fun commitAdd(entry: Entry, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val source = entries.getEntries()
        if (source.size >= InputPolicy.MAX_ENTRIES) return false
        val document = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }.getOrNull() ?: return false
        val addition = runCatching { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(arrayListOf(entry)) }.getOrNull() ?: return false
        return commit(source, persist, { _, port -> entryCommits.add(document, addition, port) }) {
            check(entries.addEntry(entry))
        }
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
    fun importEntries(incoming: ArrayList<Entry>, now: Long = System.currentTimeMillis(),
        persist: (ArrayList<Entry>) -> Boolean): Int? {
        if (isLocked) return null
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

    /**
     * Persist a deletion before discarding the live entry. The callback must only save the supplied
     * detached list, not mutate this session; callers serialize this operation on the UI thread.
     * Common stages the complete proposal and rejects reentrant/stale publication. A failed
     * write leaves the list, selection and entry secrets untouched, so retry is safe.
     */
    fun deleteEntry(id: Long, persist: (ArrayList<Entry>) -> Boolean): Boolean {
        if (isLocked) return false
        val source = entries.getEntries()
        val index = source.indexOfFirst { it.getListId() == id }
        if (index < 0) return false
        val document = try { com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(source) }
            catch (_: Exception) { return false }
        val expectedGeneration = generation
        val result = entryCommits.delete(document, index,
            object : com.fairuniversal.offlineotp.domain.EntryDocumentCommitPort {
                override fun state(): com.fairuniversal.offlineotp.domain.EntryCommitState {
                    val current = entries.getEntries()
                    val same = current.size == source.size && current.indices.all { current[it] === source[it] }
                    val unchanged = same && runCatching {
                        com.fairuniversal.offlineotp.Database.VaultJson.entriesToString(current) == document
                    }.getOrDefault(false)
                    return com.fairuniversal.offlineotp.domain.EntryCommitState(generation, modelRevision,
                        modelRevision < Long.MAX_VALUE && !isLocked && generation == expectedGeneration && unchanged)
                }
                override fun persist(document: String): com.fairuniversal.offlineotp.domain.EntryPersistenceDecision {
                    val detached = com.fairuniversal.offlineotp.Database.VaultJson.stringToEntries(document)
                    return try {
                        if (persist(detached)) com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.SAVED
                        else com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.FAILED
                    } finally { detached.forEach { it.destroy() } }
                }
            })
        if (result != com.fairuniversal.offlineotp.domain.EntryPersistenceDecision.SAVED) return false
        // No callback or suspension between the common post-write authority check and adoption.
        return removeAt(index) != null
    }

    /** A defensive copy of the live order. The entries are shared native instances, but mutating
     * this list cannot reorder or resize the vault: order/content changes go through the state
     * APIs, which persist a proposal before publishing. Persistence callbacks receive their own
     * detached entries instead of this list. */
    fun snapshot(): ArrayList<Entry> = ArrayList(entries.getEntries())

    /**
     * Swaps two *displayed* rows in the manual order. Android allows this only through drag & drop
     * in the unsorted, unfiltered view; [EntryListPresentation.canDrag] is the shared rule, so both
     * clients reorder under exactly the same conditions.
     */
    fun move(fromDisplayed: Int, toDisplayed: Int): Boolean {
        if (!presentation.canDrag()) return false
        if (fromDisplayed !in 0 until presentation.size() || toDisplayed !in 0 until presentation.size())
            return false
        entries.swapEntries(presentation.sourceIndex(fromDisplayed), presentation.sourceIndex(toDisplayed))
        presentation.showReorderedEntries()
        return true
    }

    /** Search and tag filters compose within the selected category. */
    fun applySearch(query: String, includes: List<Constants.SearchIncludes> = DEFAULT_INCLUDES) {
        filter = filter.copy(query = query, searchIncludes = includes.toList())
        refreshProjection()
    }

    /**
     * Selects a tab and rebuilds the projection for it. An active search and tag filter keep
     * applying, exactly like Android's `setCategory()`, whose `refreshTags()` re-runs the stored
     * query against the new category (pinned by the sandbox check "the adapter keeps a live search
     * across tag and sort refreshes").
     */
    fun applyCategory(category: EntryListPresentation.Category) {
        filter = filter.withCategory(category)
        refreshProjection()
    }

    /** Empty selection without untagged means all entries; otherwise select tags and/or tagless. */
    fun applyTagFilter(selected: List<String>, noTags: Boolean,
                       functionality: Constants.TagFunctionality = Constants.TagFunctionality.OR) {
        filter = filter.copy(
            selectedTags = selected.toList(), untaggedSelected = noTags, tagFunctionality = functionality
        )
        refreshProjection()
    }

    /**
     * Orders the visible projection like Android's sort menu. The vault's own order is untouched,
     * so choosing the unsorted mode again restores it; the active search and tag filter survive.
     */
    fun applySortMode(mode: Constants.SortMode) {
        filter = filter.withSortMode(mode)
        refreshProjection()
    }

    /** Reapply the selection after a mutation or tab change, without destroying entries. The
     * presenter re-applies its own selection when it builds a frame, so the rendered list never
     * stays on this legacy filter after a mutation. */
    fun refreshProjection() {
        changed()
        filteredProjection.applyFilter(filter)
    }

    /**
     * Recomputes cached OTP values for time-based entries. Returns how many entries now hold a
     * token; the Swing layer calls [EntryTableModel.refresh] afterwards on the dispatch thread.
     */
    fun tickTokens(): Int {
        var updated = 0
        for (entry in entries.getEntries()) {
            if (entry.updateOTP(false) && entry.getCurrentOTP() != null) updated++
        }
        return updated
    }

    companion object {
        /** Both clients search label, issuer and tags unless the user narrows it. */
        val DEFAULT_INCLUDES: List<Constants.SearchIncludes> = VaultFilter.DEFAULT_SEARCH_INCLUDES
    }
}
