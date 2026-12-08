package com.fairuniversal.offlineotp.ui.portable

/**
 * The words the vault page puts around the rows, stated once for every build.
 *
 * Three of them had drifted apart because each deliverable worded the control itself:
 *
 * * the tag-rule button read **"Rule: Any tag"** on the phone and the desktop (`VaultStrings`
 *   `compose_tag_rule_any`) and **"Any tag"** on the iPhone, which built the sentence from its own
 *   three-word switch;
 * * the chip for rows with no tags read `compose_tag_chip_untagged` — "Untagged" — on the phone and
 *   the desktop and a Swift literal on the iPhone, which also **routed the tap by comparing that
 *   word** (`if tag == "Untagged"`), so translating the label would have broken the filter;
 * * the count beside a tab or chip was `"$name ($count)"` with the count hidden at zero on the phone
 *   and the desktop, and always shown — including `(0)` and the `-1` the iPhone passed for "no
 *   count" — by the portable page;
 * * and an entry with neither issuer nor label was **"Untitled entry"** on the iPhone and an empty
 *   title on the other two, while a hidden issuer was **"Concealed"** there and blank elsewhere.
 *
 * The first three are page words: the state says *which* rule is in force ([PortableVaultState.tagFunctionality])
 * and *how many* rows carry no tag ([PortableVaultState.untaggedCount]), and the page words them. The
 * last two are card words, used by [PortableVaultWording.cardTitle] on the desktop and the phone and by
 * the same function on the iPhone.
 *
 * [counted] keeps the phone's and the desktop's rule — a zero count is not a count — because that is
 * the answer two builds already gave, and a chip bar reading `Untagged (0)` next to `work (4)` is
 * noise. What is not here: the tag *names*, which are the user's data, and the sort and tab titles,
 * which `VaultStrings`, `EntryListPresentation` and `EntryCategory` already own.
 */
object PortableVaultWording {

    /** The chip for rows that carry no tags. */
    const val UNTAGGED: String = "Untagged"

    /**
     * The key a host receives back when the untagged chip is tapped. It is deliberately not
     * [UNTAGGED]: a display word must never be the thing an action is matched on.
     */
    const val UNTAGGED_KEY: String = ""

    /** The tag-rule button's three sentences. */
    const val TAG_RULE_ANY: String = "Rule: Any tag"
    const val TAG_RULE_ALL: String = "Rule: All tags"
    const val TAG_RULE_SINGLE: String = "Rule: One tag"

    /** A card for an entry the user never named. */
    const val UNTITLED_ENTRY: String = "Untitled entry"

    /** A row whose issuer is hidden and whose label is absent, so there is nothing to show. */
    const val CONCEALED: String = "Concealed"

    /**
     * The tag-rule button for [functionality] — the stored spelling (`"OR"`, `"AND"`, `"SINGLE"`),
     * which is what `PortableVaultState.tagFunctionality` carries.
     */
    fun tagRule(functionality: String): String = when (functionality) {
        "AND" -> TAG_RULE_ALL
        "SINGLE" -> TAG_RULE_SINGLE
        else -> TAG_RULE_ANY
    }

    /** `Name (3)`, or the bare name when there is nothing to count. */
    fun counted(name: String, count: Int): String = if (count <= 0) name else "$name ($count)"

    /** What a card's title line reads: the issuer, else the label, else that the entry has no name. */
    fun cardTitle(issuer: String, label: String): String =
        issuer.ifBlank { label.ifBlank { UNTITLED_ENTRY } }

    /** What a concealed card's title reads: the label it hides, or [CONCEALED] when there is none. */
    fun concealedTitle(label: String): String = label.ifBlank { CONCEALED }
}
