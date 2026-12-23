package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The language the shared screens speak, published once by the host beside its appearance.
 *
 * A shared dialog's wording defaults to this rather than to English, so a host that forgets to pass
 * a `strings` argument still shows the user's language. Each host used to have to pass it at every
 * call site, and the ones that did not were English on that build only.
 */
object SharedWordingLocale {
    /** A BCP-47 tag, or null for the English defaults (previews and tests). */
    var tag: String? by mutableStateOf<String?>(null)
        private set

    fun publish(tag: String?) {
        this.tag = tag
    }
}
