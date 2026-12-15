package com.fairuniversal.offlineotp.domain

/** Unicode and size rules for a note's UTF-8 plaintext, shared by every document reader/writer. */
object NoteTextPolicy {
    const val MAX_CHARACTERS = PortableInputLimits.MAX_NOTE_CHARACTERS

    /** A note is non-empty, well-formed Unicode and bounded by scalar values, not UTF-16 units. */
    fun validate(text: String) {
        val count = codePointCount(text)
        require(text.isNotEmpty() && count <= MAX_CHARACTERS) {
            "Note must contain 1 to $MAX_CHARACTERS characters"
        }
        require(!UnicodeSurrogates.hasUnpairedSurrogates(text)) { "Invalid note text" }
    }

    /** Strict UTF-8 decoding prevents malformed bytes from being silently replaced with U+FFFD. */
    fun decode(bytes: ByteArray): String {
        val text = try {
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: Exception) {
            throw IllegalArgumentException("Invalid note text")
        }
        validate(text)
        return text
    }

    private fun codePointCount(text: String): Int {
        var count = 0
        var index = 0
        while (index < text.length) {
            if (text[index] in '\uD800'..'\uDBFF' && index + 1 < text.length &&
                text[index + 1] in '\uDC00'..'\uDFFF') {
                index += 2
            } else {
                index++
            }
            count++
        }
        return count
    }
}
