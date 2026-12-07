package com.fairuniversal.offlineotp.ui.portable

/**
 * The vault's count sentence, in the contract so every build asks one place for it.
 *
 * Three states, and the empty one is decided first because an empty vault has no count to show:
 *
 * * nothing — `""` when the vault is empty;
 * * `12 entries` — when every entry is shown;
 * * `3 of 12` — when a filter hides some, which is the only case where the total is a second number
 *   the user needs.
 *
 * The noun is the host's word, never a literal here: Android and the desktop pass
 * `VaultStrings.entriesSuffix`, and the iPhone passes its own. That is the whole point of the type —
 * `VaultScreen` built this sentence from that value while `ComposeVaultHost.swift` built its own copy
 * with the English word hardcoded, so a translated Android and a translated iPhone read differently
 * in the one label above the cards. Both call this now, and a guard compares the Swift call site to
 * it rather than to a second implementation.
 */
object VaultCountLabel {

    /** The sentence for [shown] cards out of [total] entries, with the host's [entries] noun. */
    fun of(shown: Int, total: Int, entries: String): String = when {
        total <= 0 -> ""
        shown == total -> "$shown $entries"
        else -> "$shown / $total $entries"
    }
}
