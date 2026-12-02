package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultFilterCombination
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
        VaultFilter(combination = VaultFilterCombination.SEARCH_AND_TAGS)
    )

    val filter: VaultFilter get() = presenter.filter

    fun search(query: String, includes: List<Constants.SearchIncludes> = VaultFilter.DEFAULT_SEARCH_INCLUDES) =
        apply(filter.copy(query = query, searchIncludes = includes.toList()))

    fun tags(selected: List<String>, noTags: Boolean,
             functionality: Constants.TagFunctionality = Constants.TagFunctionality.OR) =
        apply(filter.copy(selectedTags = selected.toList(), untaggedSelected = noTags,
            tagFunctionality = functionality))

    fun category(category: EntryListPresentation.Category) = apply(filter.withCategory(category))

    fun sort(mode: Constants.SortMode) = apply(filter.withSortMode(mode))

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
    VaultFilter(combination = VaultFilterCombination.SEARCH_AND_TAGS)): VaultPresenter =
    VaultPresenter(projection, filter)

private val hosts = IdentityHashMap<DesktopVaultState, VaultUiTestSupport>()

/** The selection host for [this] vault, created once so a test sees one presenter. */
fun DesktopVaultState.ui(): VaultUiTestSupport =
    hosts[this] ?: VaultUiTestSupport(this).also { hosts[this] = it }
