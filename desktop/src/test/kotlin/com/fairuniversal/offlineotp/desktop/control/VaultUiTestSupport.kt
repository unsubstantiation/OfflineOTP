package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultPresenter
import java.util.IdentityHashMap

/**
 * Test-only host selection. The vault no longer keeps a filter, so tests drive the shared presenter
 * exactly as the Compose host does: they change its [VaultFilter], which applies to the vault's
 * projection, and [reapply] stands in for the next frame after a mutation.
 */
class VaultUiTestSupport(private val state: DesktopVaultState) {

    val presenter = VaultPresenter(
        state.projection,
        VaultFilter()
    )

    val filter: VaultFilter get() = presenter.filter

    fun search(query: String, includes: List<Constants.SearchIncludes> = VaultFilter.DEFAULT_SEARCH_INCLUDES) =
        apply(filter.copy(query = query, searchIncludes = includes.toList()))

    fun category(category: EntryListPresentation.Category) = apply(filter.withCategory(category))

    fun apply(next: VaultFilter) {
        presenter.applyFilter(next)
    }

    /** The next frame after a mutation: the presenter re-applies its own selection. */
    fun reapply() {
        presenter.frame(0L)
    }

    /** The rows as the next frame shows them; the vault itself no longer keeps a filter. */
    fun rows(): EntryListPresentation {
        reapply()
        return state.presentation
    }
}

/** A fresh presenter for [this] vault, as a host creates one with its initial selection. */
fun DesktopVaultState.host(filter: VaultFilter =
    VaultFilter()): VaultPresenter =
    VaultPresenter(projection, filter)

private val hosts = IdentityHashMap<DesktopVaultState, VaultUiTestSupport>()

/** The selection host for [this] vault, created once so a test sees one presenter. */
fun DesktopVaultState.ui(): VaultUiTestSupport =
    hosts[this] ?: VaultUiTestSupport(this).also { hosts[this] = it }

/** Fixture: writes the vault with [entry] in it, then publishes it, keeping the caller's instance live. */
fun DesktopVaultState.addSaved(controller: VaultController, entry: Entry): Boolean =
    !isLocked && !entries().contains(entry) && controller.save(key, ArrayList(entries() + entry)) && add(entry)

/** Fixture: another edit replaced [existing] while the operation under test was still open. */
fun DesktopVaultState.replace(existing: Entry, replacement: Entry): Boolean =
    commitReplace(existing, replacement) { true }

/** Fixture: one manually entered email account. */
fun sampleEmail(): Entry = com.fairuniversal.offlineotp.ui.vault.EmailEntryInput(
    name = "Work", address = "person@example.org", incomingHost = "imap.example.org",
    incomingUser = "person@example.org", incomingPassword = "incoming secret",
    outgoingHost = "smtp.example.org", outgoingUser = "person@example.org",
    outgoingPassword = "outgoing secret").build()
