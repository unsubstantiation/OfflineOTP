package com.fairuniversal.offlineotp.ui

import android.content.Context

/**
 * The effective BCP-47 tag for a host context, for building shared-Compose wording.
 *
 * The activities this reads are built on pref_lang-wrapped contexts (`LocaleContextHelper`), so the
 * tag reflects the per-app override the user chose, not only the system language. An unexpected
 * configuration falls back to `null`, which resolves the English defaults.
 */
object AndroidLocale {
    fun of(context: Context): String? = try {
        context.resources.configuration.locales?.get(0)?.toLanguageTag()
    } catch (_: RuntimeException) {
        null
    }
}
