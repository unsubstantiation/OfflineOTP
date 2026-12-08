package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableVaultWording

/**
 * Wording for the portable unlocked vault screen — the Kotlin/Native host's main screen.
 *
 * Android and the desktop draw their own vault screens; this one is only opened by
 * `PortableVaultViewController`, so there is no `Android*Strings` face. Everything else visible on the
 * screen already comes from `PortableVaultState` (tab labels, counts, card text, tool groups); what was
 * hard-coded here is the chrome around it plus the **accessibility descriptions**, which are user-facing
 * text for anyone using a screen reader and were English for the same reason the labels were.
 *
 * [appName] is a brand and is expected to stay untranslated; it is a field rather than a literal so a host
 * could rebrand without touching the screen, and the guard asserts the English default is unchanged rather
 * than asserting the literal is gone.
 */
data class PortableVaultScreenStrings(
    val appName: String = "OfflineOTP",

    val add: String = "Add",
    val sort: String = "Sort",
    val importAction: String = "Import",
    val settings: String = "Settings",
    val lock: String = "Lock",
    val clear: String = "Clear",
    val searchHint: String = "Search",

    // The three sentences the tag-rule button cycles through, and the chip for untagged rows: the
    // same defaults the phone and the desktop show, from `PortableVaultWording`.
    val tagRuleAny: String = PortableVaultWording.TAG_RULE_ANY,
    val tagRuleAll: String = PortableVaultWording.TAG_RULE_ALL,
    val tagRuleSingle: String = PortableVaultWording.TAG_RULE_SINGLE,
    val untagged: String = PortableVaultWording.UNTAGGED,
    /** `Name (3)` beside a tab or chip; a zero count is not shown. */
    val countText: (String, Int) -> String = { name, count -> PortableVaultWording.counted(name, count) },

    val addEntryLabel: String = "+ Add",
    val tools: String = "Tools",
    val close: String = "Close",

    val addEntryDescription: String = "Add an entry",
    val sortDescription: String = "Sort entries",
    val backupsDescription: String = "Backups and links",
    val lockDescription: String = "Lock the vault",
    val toolsDescription: String = "Tools and settings",
    val tagRuleDescription: String = "How selected tags combine",
    val clearDescription: String = "Clear the search and tag filters"
) {
    /** The tag-rule button's sentence for the stored spelling the state carries. */
    fun tagRuleTitle(functionality: String): String = when (functionality) {
        "AND" -> tagRuleAll
        "SINGLE" -> tagRuleSingle
        else -> tagRuleAny
    }
}
