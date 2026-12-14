package com.fairuniversal.offlineotp.ui.portable

interface FilePickerAuthority {
    fun generation(): Long
    fun authorized(): Boolean
}

/** UI-executor-confined ownership around a possibly nested native picker event loop. The picker
 * returns an opaque native handle; this owner neither stores it nor performs IO. Effect-time
 * authorization and handle cleanup remain the native consumer's responsibility.
 */
class FilePickerFlow(private val port: FilePickerAuthority) {
    private var closed = false
    private var selecting = false
    private fun current(epoch: Long): Boolean = try {
        !closed && port.authorized() && port.generation() == epoch && !closed
    } catch (_: Exception) { false }

    fun <T : Any> select(purpose: FilePickerPurpose, choose: () -> T?, selected: (T) -> Unit,
                         failed: (String) -> Unit, words: FilePickerFailureStrings = FilePickerFailureStrings(),
                         discard: (T) -> Unit = {}, eligible: () -> Boolean = { true }): Boolean {
        if (closed || selecting) return false
        selecting = true
        try {
            val epoch = try { port.generation() } catch (_: Exception) { return false }
            fun live(): Boolean = try { current(epoch) && eligible() && current(epoch) } catch (_: Exception) { false }
            if (!live()) return false
            // Distinguish picker failures from consumer failures; neither retries the operation.
            val value = try { choose() } catch (_: Exception) {
                if (live()) failed(FilePickerPresentation.failure(purpose, words))
                return false
            }
            if (value == null) return false
            if (!live()) { discard(value); return false }
            // Ownership transfers on invocation, including when the consumer throws. A native
            // consumer must clean its own partially adopted resource/operation in its finally path.
            try { selected(value) } catch (_: Exception) {
                if (live()) failed(words.selectionFailed)
                return false
            }
            return true
        } finally { selecting = false }
    }
    fun close() { closed = true }
}

class FilePickerFailureStrings(
    val selectionFailed: String = "The selected file could not be used. No operation was retried.",
    val backupDestination: String = "The backup destination could not be selected.",
    val backupSource: String = "The backup source could not be selected.",
    val passwordsSource: String = "The password file could not be selected.",
    val emailSource: String = "The FairEmail backup could not be selected.",
    val thunderbirdSource: String = "The Thunderbird CSV file could not be selected.",
    val sshBossSource: String = "The SSHBoss file could not be selected.",
    val sshBossKey: String = "The session key file could not be selected.",
    val preferencesSource: String = "The preferences file could not be selected.",
    val qrImage: String = "The QR image could not be selected.",
    val passwordsDestination: String = "The password export destination could not be selected.",
    val emailDestination: String = "The email export destination could not be selected.",
    val thunderbirdDestination: String = "The Thunderbird export destination could not be selected.",
    val preferencesDestination: String = "The preferences destination could not be selected."
)
