package com.fairuniversal.offlineotp.ui.portable

/**
 * The question a removal asks, and the only place the words are written down.
 *
 * The phone asks it from `Entry.privacyTitle()`, which names an entry by its label or, when that is
 * blank, by its issuer. That is the name to pass here. Hosts that render the shared surface get the
 * sentence from `VaultOperationSurfaces.deleteEntry`; the desktop's own dialog composes this question
 * with what confirming costs there, instead of asking about "this account" and leaving the user to
 * work out which entry a request that stayed open refers to.
 *
 * Kept free of entries and of any other module: `:ui-contract` declares no dependencies.
 */
object VaultDeletePrompt {
    fun question(name: String): String =
        "Are you sure you want to remove the account \"$name\"? This cannot be undone."
}
