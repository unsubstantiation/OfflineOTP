package com.fairuniversal.offlineotp.Utilities

/** Shared limits for all entry/import paths, including legacy JSON. */
object InputPolicy {
    const val MAX_URI_CHARS = 16384
    const val MAX_ENTRIES = 2000
    const val MAX_JSON_DEPTH = 32
    const val MAX_TEXT_CHARS = com.fairuniversal.offlineotp.domain.EntryMetadata.MAX_TEXT_CHARS
    const val MAX_TAGS = com.fairuniversal.offlineotp.domain.EntryMetadata.MAX_TAGS
    const val MAX_TAG_CHARS = com.fairuniversal.offlineotp.domain.EntryMetadata.MAX_TAG_CHARS
    const val MAX_SECRET_BYTES = 2048
    const val MAX_NOTE_CHARACTERS = 200

    /** Notes are non-empty, valid Unicode, bounded in Unicode code points (not UTF-16 units). */
    @JvmStatic
    fun note(value: String) {
        require(value.isNotEmpty() && value.codePointCount(0, value.length) <= MAX_NOTE_CHARACTERS) {
            "Note must contain 1 to 200 characters"
        }
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (Character.isHighSurrogate(c)) {
                require(i + 1 < value.length && Character.isLowSurrogate(value[i + 1])) { "Invalid note text" }
                i += 2
            } else {
                require(!Character.isLowSurrogate(c)) { "Invalid note text" }
                i++
            }
        }
    }

    /** Reject malformed UTF-8 rather than silently changing an imported secret note. */
    @JvmStatic
    fun noteFromBytes(bytes: ByteArray): String {
        val value = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        } catch (error: java.nio.charset.CharacterCodingException) {
            throw IllegalArgumentException("Invalid note text", error)
        }
        note(value)
        return value
    }
    const val MAX_PERIOD_SECONDS = 86400
    // The rule is the shared one: the iPhone's reader is Kotlin in `:ui-foundation` and cannot see
    // `:core`, so a bound stated only here is a bound one build does not apply.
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
