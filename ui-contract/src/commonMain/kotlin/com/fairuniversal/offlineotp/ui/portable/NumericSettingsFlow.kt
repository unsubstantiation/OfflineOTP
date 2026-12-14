package com.fairuniversal.offlineotp.ui.portable

/** Common editor policy. The standalone reveal editor preserves its existing 5–60 second range. */
class NumericSettingsSchema(val minimum: Int, val maximum: Int) {
    init { require(minimum <= maximum) }
    fun accepts(value: Int): Boolean = value in minimum..maximum
    companion object { val REVEAL_TIMEOUT = NumericSettingsSchema(5, 60) }
}

interface NumericSettingsPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun read(): Int
    fun save(value: Int): Boolean
}

class NumericSettingsStrings(
    val title: String,
    val inputLabel: String,
    val save: String = "OK",
    val cancel: String = "Cancel",
    val saveFailed: String = "Could not save settings. Please try again."
)

/** Common numeric draft, strict parsing, session admission, save failure/retry and completion. */
class NumericSettingsFlow(
    val schema: NumericSettingsSchema,
    private val port: NumericSettingsPort,
    val strings: NumericSettingsStrings
) {
    private val generation = port.generation()
    var draft: String = port.read().toString()
        private set
    var error: String = ""
        private set
    var submitting: Boolean = false
        private set
    private var closed = false
    fun valid(text: String): Boolean = text.length <= 20 && text.toIntOrNull()?.let { schema.accepts(it) } == true
    private fun live() = port.authorized() && !closed && generation == port.generation()

    fun submit(text: String): Boolean {
        if (closed || submitting || !valid(text) || !live()) return false
        draft = text
        error = ""
        submitting = true
        val saved = try { port.save(text.toInt()) } catch (_: Exception) { false }
        val accepted = live()
        submitting = false
        if (!accepted) return false
        if (!saved) { error = strings.saveFailed; return false }
        closed = true
        return true
    }

    fun close() { closed = true }
}
