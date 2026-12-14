package com.fairuniversal.offlineotp.ui.portable

/** Shared tab-count and card-title wording for every vault host. */
object PortableVaultWording {

    /** A card for an entry the user never named. */
    const val UNTITLED_ENTRY: String = "Untitled entry"

    /** A row whose issuer is hidden and whose label is absent, so there is nothing to show. */
    const val CONCEALED: String = "Concealed"

    /** `Name (3)`, or the bare name when there is nothing to count. */
    fun counted(name: String, count: Int): String = if (count <= 0) name else "$name ($count)"

    /** What a card's title line reads: the issuer, else the label, else that the entry has no name. */
    fun cardTitle(issuer: String, label: String): String =
        issuer.ifBlank { label.ifBlank { UNTITLED_ENTRY } }

    /** What a concealed card's title reads: the label it hides, or [CONCEALED] when there is none. */
    fun concealedTitle(label: String): String = label.ifBlank { CONCEALED }
}
