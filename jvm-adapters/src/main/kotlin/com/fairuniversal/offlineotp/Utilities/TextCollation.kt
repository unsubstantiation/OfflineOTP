package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryTextPolicy

/**
 * The JVM implementation of the shared text policy — one rule, case-blind substring matching.
 *
 * This object used to carry the vault's collator as well: alphabetical ordering with the device's
 * language deciding where a letter sorts. That ordering had exactly one reader, the sort menu's
 * "Issuer"/"Account" modes, and the menu is gone — the user orders the list by hand now — so the
 * collator, its [java.text.Collator] ceremony and the locale questions it raised went with it.
 * What is left is the search rule the shared policy calls.
 */
object TextCollation {

    /**
     * The JVM implementation of the shared text policy: locale-independent substring matching.
     * The list policy in `:shared-domain` performs every search decision through this.
     */
    fun entryTextPolicy(): EntryTextPolicy = object : EntryTextPolicy {
        override fun contains(haystack: String, needle: String): Boolean =
            haystack.contains(needle, ignoreCase = true)
    }
}
