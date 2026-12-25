package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry

/**
 * The one rule for entries that enter the vault: they are shown, not concealed. It covers an entry the
 * user typed or scanned, an import and a restore, and the iPhone's `VaultStore.shown` states the same.
 *
 * A document without `details_visible` means *concealed*, and a concealed card offers nothing but
 * Reveal and its place in the list. A plain export, an andOTP or a FairEmail file never carries the
 * field, so without this rule an import would be a list of cards to press one by one, and a new entry
 * would hide the code the user is about to type into the site being enrolled.
 *
 * Callers pass the entries they are about to install, never the vault's own: a restore that merges
 * keeps the entries already there exactly as they are, hidden ones included. The reveal timeout, when
 * one is set, withdraws these like any other revealed card.
 */
object NewEntries {

    /** Marks [entries] revealed in place; the entries keep their identity, order and metadata. */
    @JvmStatic
    fun show(entries: Collection<Entry>) {
        for (entry in entries) entry.setDetailsVisible(true)
    }
}
