package com.fairuniversal.offlineotp.ui.portable

class PreferencesImportSummary(val applied: Int, val skipped: Int, val includesSecrets: Boolean)
enum class PreferencesImportFailure { INVALID, WRONG_PLATFORM }
class PreferencesImportRejected(val reason: PreferencesImportFailure) : IllegalArgumentException()
interface PreferencesImportPort : PreferencesImportAuthority {
    fun preview(bytes: ByteArray): PreferencesImportSummary
    fun apply(bytes: ByteArray): PreferencesImportSummary
}

/** Owns native-picked bytes; shared admission also serves detached native plan readers. */
class PreferencesImportFlow(private val port: PreferencesImportPort, private val bytes: ByteArray) {
    private val admission = PreferencesImportAdmission(try { port.generation() } catch (_: Exception) { -1L })
    val busy: Boolean get() = admission.busy
    val preview: PreferencesImportSummary? get() = admission.preview
    val failure: PreferencesImportFailure? get() = admission.failure
    fun readPreview(): Boolean {
        val ticket = admission.beginRead(port)
        if (ticket == 0L) { if (admission.revoked) bytes.fill(0); return false }
        val result = try { port.preview(bytes) } catch (error: Exception) {
            admission.decoded(ticket, port, null, (error as? PreferencesImportRejected)?.reason ?: PreferencesImportFailure.INVALID)
            bytes.fill(0)
            return false
        }
        val accepted = admission.decoded(ticket, port, result, PreferencesImportFailure.INVALID)
        if (!accepted) bytes.fill(0)
        return accepted
    }
    fun confirm(): PreferencesImportSummary? {
        if (!admission.beginApply(port)) { if (admission.revoked) bytes.fill(0); return null }
        val applying = bytes.copyOf()
        val result = try { port.apply(applying) } catch (error: Exception) {
            admission.complete(port, false, (error as? PreferencesImportRejected)?.reason ?: PreferencesImportFailure.INVALID)
            if (admission.revoked) bytes.fill(0)
            return null
        } finally { applying.fill(0) }
        val accepted = admission.complete(port, true, PreferencesImportFailure.INVALID)
        close()
        return if (accepted) result else null
    }
    fun close() { admission.close(); bytes.fill(0) }
}
