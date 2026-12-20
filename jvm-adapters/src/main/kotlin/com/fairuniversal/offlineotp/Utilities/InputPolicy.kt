package com.fairuniversal.offlineotp.Utilities

/** Shared limits for all entry/import paths, including legacy JSON. */
object InputPolicy {
    const val MAX_URI_CHARS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_URI_CHARS
    const val MAX_ENTRIES = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_ENTRIES
    const val MAX_JSON_DEPTH = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_JSON_DEPTH
    const val MAX_DOCUMENT_BYTES = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_DOCUMENT_BYTES
    const val MAX_TEXT_CHARS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_TEXT_CHARS
    const val MAX_PIN_CHARS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_PIN_CHARS
    const val MAX_SHORT_TEXT_CHARS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_SHORT_TEXT_CHARS
    const val MAX_SECRET_BYTES = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_SECRET_BYTES
    const val MAX_NOTE_CHARACTERS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_NOTE_CHARACTERS

    /** Notes are non-empty, valid Unicode, bounded in Unicode code points (not UTF-16 units). */
    @JvmStatic
    fun note(value: String) = com.fairuniversal.offlineotp.domain.NoteTextPolicy.validate(value)

    /** Reject malformed UTF-8 rather than silently changing an imported secret note. */
    @JvmStatic
    fun noteFromBytes(bytes: ByteArray): String = com.fairuniversal.offlineotp.domain.NoteTextPolicy.decode(bytes)
    const val MAX_PERIOD_SECONDS = com.fairuniversal.offlineotp.domain.PortableInputLimits.MAX_PERIOD_SECONDS
    // The rule is the shared one: the iPhone's reader is Kotlin in `:ui-foundation` and cannot see
    // `:jvm-adapters`, so a bound stated only here is a bound one build does not apply.
    const val MAX_IMAGE_DIMENSION = com.fairuniversal.offlineotp.domain.ImageLimits.MAX_DIMENSION
    const val MAX_IMAGE_PIXELS = com.fairuniversal.offlineotp.domain.ImageLimits.MAX_PIXELS


    @JvmStatic
    fun text(value: String?, limit: Int) {
        if (value != null && value.length > limit) {
            throw IllegalArgumentException("Entry text exceeds limit")
        }
    }

    /** Stop deeply nested untrusted JSON before the platform's recursive parser. */
    @JvmStatic
    fun jsonDepth(data: String) {
        var depth = 0
        var quoted = false
        var i = 0
        while (i < data.length) {
            val c = data[i]
            if (quoted && c == '\\') { i += 2; continue }
            if (c == '"') { quoted = !quoted; i++; continue }
            if (quoted) { i++; continue }
            // Android JSON also accepts single quotes/comments; disallow these extensions
            // so they cannot disagree with this scanner about string boundaries.
            if (c == '\'' || c == '/' || c == '#' || c == '\\') throw IllegalArgumentException("Invalid JSON syntax")
            if (c == '[' || c == '{') {
                if (++depth > MAX_JSON_DEPTH) throw IllegalArgumentException("JSON nesting exceeds limit")
            } else if (c == ']' || c == '}') {
                if (--depth < 0) throw IllegalArgumentException("Invalid JSON nesting")
            }
            i++
        }
        // Full JSON syntax/type validation is still performed by the platform parser.
        if (depth != 0 || quoted) throw IllegalArgumentException("Invalid JSON nesting")
    }

    @JvmStatic
    fun validImage(width: Int, height: Int): Boolean =
        com.fairuniversal.offlineotp.domain.ImageLimits.valid(width, height)

    @JvmStatic
    fun tokenParameters(period: Int, digits: Int, counter: Long) {
        // Keep legacy custom 1–9 digit OTPs, but never overflow the int modulus.
        com.fairuniversal.offlineotp.domain.EntryParameters.validate(period, digits, counter)
    }
}
