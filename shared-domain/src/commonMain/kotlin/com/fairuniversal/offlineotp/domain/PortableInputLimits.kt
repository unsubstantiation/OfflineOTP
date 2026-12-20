package com.fairuniversal.offlineotp.domain

/** Canonical bounds for portable vault data and the platform adapters that consume it. */
object PortableInputLimits {
    const val MAX_URI_CHARS = 16_384
    const val MAX_ENTRIES = 2_000
    const val MAX_JSON_DEPTH = 32
    const val MAX_DOCUMENT_BYTES = 16 * 1024 * 1024
    const val MAX_TEXT_CHARS = 1_024
    const val MAX_SHORT_TEXT_CHARS = 128
    const val MIN_VAULT_PASSWORD_CHARS = 8
    const val MAX_NOTE_CHARACTERS = 200
    const val MAX_PIN_CHARS = 128
    const val MAX_SECRET_BYTES = 2_048
    const val MAX_PERIOD_SECONDS = 86_400

    // Read-only instance properties for native hosts, backed by the same compile-time bounds.
    val maxEntries: Int get() = MAX_ENTRIES
    val maxDocumentBytes: Int get() = MAX_DOCUMENT_BYTES
    val maxTextChars: Int get() = MAX_TEXT_CHARS
    val maxSecretBytes: Int get() = MAX_SECRET_BYTES
}
