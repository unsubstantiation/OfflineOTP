package com.fairuniversal.offlineotp

import android.content.Context
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.AndroidVaultController
import com.fairuniversal.offlineotp.View.EntryEditorHost
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.View.TagsAdapter
import javax.crypto.SecretKey

/**
 * The sandbox's handle on the real `AndroidVaultController`, and nothing else.
 *
 * The retired view renderer used to serve this purpose: `EntriesCardAdapter` lived in `androidTest`,
 * extended `RecyclerView.Adapter`, and forwarded every call to the production controller with a no-op
 * `Changes` callback. Most of the checks in this sandbox drive session, save, reorder, archive and export
 * behaviour through that forwarding, not through views — so when the renderer and its three
 * `component_card_*` layouts were retired, the forwarding had to move here rather than disappear with it.
 *
 * This class deliberately has no view, no layout and no adapter: the controller is the subject, the
 * callback below is inert because no view is listening, and every member is `open` so a check can wrap a
 * call the way a host's subclass would.
 */
open class SandboxHarness(context: Context, tags: TagsAdapter) : EntryEditorHost {
    val controller = AndroidVaultController(context, tags, object : AndroidVaultController.Changes {
        override fun changed() = Unit
        override fun itemChanged(position: Int) = Unit
        override fun itemMoved(from: Int, to: Int) = Unit
        override fun itemRemoved(position: Int) = Unit
    })

    var encryptionKey: SecretKey?
        get() = controller.encryptionKey
        set(value) { controller.encryptionKey = value }

    override fun addEntry(e: Entry) = controller.addEntry(e)
    override fun replaceEntry(existing: Entry, replacement: Entry): Boolean =
        controller.replaceEntry(existing, replacement)
    override fun getTags() = controller.getTags()
    override fun getTagCounts() = controller.getTagCounts()
    fun getItemCount() = controller.getItemCount()
    fun getItemId(position: Int) = controller.getItemId(position)
    fun getFilter() = controller.getFilter()
    fun onItemMove(fromPosition: Int, toPosition: Int) = controller.onItemMove(fromPosition, toPosition)
    open fun getEntries() = controller.getEntries()
    fun hasIssuer(issuer: String?) = controller.hasIssuer(issuer)
    open fun saveAndRefresh(auto_backup: Boolean) = controller.saveAndRefresh(auto_backup)
    open fun saveAndRefresh(auto_backup: Boolean, itemPos: Int) = controller.saveAndRefresh(auto_backup, itemPos)
    open fun updateTagsFilter() = controller.updateTagsFilter()
    open fun saveEntries(auto_backup: Boolean) = controller.saveEntries(auto_backup)
    fun retryPendingAutomaticBackup() = controller.retryPendingAutomaticBackup()
    open fun lockEntries() = controller.lockEntries()
    open fun loadEntries() = controller.loadEntries()
    open fun filterByTags(tags: List<String>) = controller.filterByTags(tags)
    fun setCategory(category: EntryListPresentation.Category) = controller.setCategory(category)
    fun canExportPasswordArchive(entry: Entry, generation: Long) = controller.canExportPasswordArchive(entry, generation)
    fun passwordArchiveDigest(entry: Entry, generation: Long) = controller.passwordArchiveDigest(entry, generation)
    fun findPasswordArchive(name: String, digest: String) = controller.findPasswordArchive(name, digest)
    fun passwordArchiveForExport(entry: Entry, generation: Long) = controller.passwordArchiveForExport(entry, generation)
    open fun setSearchQuery(query: String) = controller.setSearchQuery(query)
    fun updateTimeBasedTokens() = controller.updateTimeBasedTokens()
    fun changeThumbnail(position: Int) = controller.changeThumbnail(position)
    fun establishPIN(position: Int) = controller.establishPIN(position)
    fun removeItem(position: Int) = controller.removeItem(position)
    fun setSortMode(mode: Constants.SortMode) = controller.setSortMode(mode)
    fun getSortMode() = controller.getSortMode()
    fun clearFilter() = controller.clearFilter()
    internal fun importEntries(incoming: ArrayList<Entry>) = controller.importEntries(incoming)
}
