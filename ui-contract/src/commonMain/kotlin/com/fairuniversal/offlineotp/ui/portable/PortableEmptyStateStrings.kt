package com.fairuniversal.offlineotp.ui.portable

/**
 * The words an empty vault tab shows: its title, its explanation and the button that offers a way out.
 *
 * They lived as literals inside [PortableVaultState]'s three computed properties, which is the one place
 * in the contract where a host renders a sentence it cannot replace — every host draws this state, and
 * none of them could say "Nothing here yet" in its own language. The defaults are the English those
 * properties already returned.
 *
 * A host assigns [PortableVaultState.strings]. The tab names in [PortableVaultState.emptyActionLabel]
 * (`"Emails"`, `"Passwords"`) stay keys, not words: they select behaviour and arrive from the chip list.
 */
data class PortableEmptyStateStrings(
    /** Title when a search or tag filter hides everything. */
    val noMatches: String = "No matches",
    /** Title when the selected tab is empty but other tabs hold entries. */
    val emptyTab: String = "Nothing in this tab",
    /** Title when the vault holds nothing at all. */
    val noEntries: String = "No entries yet",
    val noMatchesMessage: String = "No entry matches the current search and tag filter.",
    val emptyTabMessage: String = "Entries of this kind appear here.",
    val noEntriesMessage: String = "Add an entry and it will appear in this tab.",
    val addEmailAccount: String = "Add email account",
    val addPassword: String = "Add password",
    val addEntry: String = "Add an entry",
)
