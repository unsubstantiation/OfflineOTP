package com.fairuniversal.offlineotp.Utilities

import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Stateless text and JSON helpers shared by the SSHBoss credential shards. */
internal object SshBossText {

    fun isAsciiWhitespace(b: Byte): Boolean =
        b == ' '.code.toByte() || b == '\n'.code.toByte() ||
                b == '\r'.code.toByte() || b == '\t'.code.toByte()

    fun decodeUtf8Strict(bytes: ByteArray, errorMessage: String): String = try {
        StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (error: CharacterCodingException) {
        throw IllegalArgumentException(errorMessage, error)
    }

    fun decodeUtf8OrNull(bytes: ByteArray): String? = try {
        decodeUtf8Strict(bytes, "")
    } catch (_: IllegalArgumentException) {
        null
    }

    fun nonNullString(obj: JSONObject, key: String): String {
        val raw = obj.opt(key)
        return if (raw == null || raw === JSONObject.NULL) "" else (raw as? String).orEmpty()
    }

    /** Best-effort host extraction from a URL, for display fallbacks; not a parser and never a trust decision. */
    fun hostFromUrl(url: String): String {
        val schemeIdx = url.indexOf("://")
        if (schemeIdx < 0) return ""
        val authority = url.substring(schemeIdx + 3).substringBefore('/')
            .substringAfterLast('@')
        if (authority.startsWith("[")) {
            val close = authority.indexOf(']')
            return if (close > 1) authority.substring(1, close) else ""
        }
        return authority.substringBefore(':')
    }
}
