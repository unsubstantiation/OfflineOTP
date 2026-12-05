package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared copy chooser.
 *
 * Both members are **overrides**: every host that resolves its own row titles also passes its own dialog title and
 * dismiss verb, because they come from the same payload the rows do. This value is what a host without that payload
 * gets — the desktop window, previews, tests — and it used to be English baked into the composable's signature,
 * which is the one shape the prose census cannot count and the one shape a translator cannot reach.
 */
data class EntryCopyStrings(
    val title: String = "Choose what to copy",
    val cancel: String = "Cancel"
)
