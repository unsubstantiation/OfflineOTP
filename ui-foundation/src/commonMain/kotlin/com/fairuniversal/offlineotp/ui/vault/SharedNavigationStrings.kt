package com.fairuniversal.offlineotp.ui.vault

/**
 * The one word the shared secondary-page frame adds: the back action.
 *
 * [SharedPageNavigation] hosts Settings, Tools and every other page that returns to the vault, and until now it
 * wrote `ForestTextAction(text = "Back", …)` itself while the page content inside it was translated — so a
 * localized device showed a translated page under an English back button.
 *
 * A page that needs a different word ("Done", "Close") passes its own; the shared default is the common case.
 */
data class SharedNavigationStrings(
    val back: String = "Back"
)
