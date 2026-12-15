package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryTextPolicy
import java.text.Collator

/**
 * How this build orders names, stated once, in the one place a host has to implement it.
 *
 * The vault sorts by issuer and by label. Two comparators in [com.fairuniversal.offlineotp.Database.EntryList]
 * had their own identical `Collator.getInstance()` setup, and the iPhone's
 * `SharedEntryListAdapter.swift` had a third answer: it folded case, accents and width away with
 * `locale: nil` and then compared the bytes, so `Åsa` sorted **before** `Zebra` on the iPhone and
 * **after** it on the phone and the desktop for anyone whose device language is Swedish.
 *
 * The intent is the phone's and the desktop's, and it is two rules:
 *
 * * **case, accents and width do not reorder anything** — `apple`, `Apple` and `Ápple` compare equal,
 *   and a stable sort keeps them in the order the vault holds them;
 * * **the device's language decides where a letter sorts** — `Collator.getInstance()` with no locale
 *   is the device's, so Swedish puts `å`, `ä` and `ö` after `z`, German sorts `ä` with `a`, and a
 *   Turkish device keeps `ı` and `i` apart. That is a user's expectation of an alphabetical list, not
 *   an accident: it is the one rule a build cannot state for the others.
 *
 * A host that does not run this JVM reads the same intent from [com.fairuniversal.offlineotp.domain.EntryTextPolicy];
 * `scripts/tests/test_entry_collation.py` holds the two to it.
 */
object TextCollation {

    /**
     * The collator the vault sorts with: the device's, at [Collator.PRIMARY] strength so that only
     * the letters themselves decide the order.
     */
    fun primary(): Collator = Collator.getInstance().apply { strength = Collator.PRIMARY }

    /**
     * The JVM implementation of the shared text policy: locale-independent substring matching and
     * the shipping collator, synchronized because [Collator] instances are stateful. The list
     * policy in `:shared-domain` performs every search and ordering decision through this.
     */
    fun entryTextPolicy(): EntryTextPolicy = object : EntryTextPolicy {
        private val collator = primary()
        override fun contains(haystack: String, needle: String): Boolean =
            haystack.contains(needle, ignoreCase = true)
        override fun comparePrimary(first: String, second: String): Int =
            synchronized(collator) { collator.compare(first, second) }
    }
}
