package com.fairuniversal.offlineotp.ui.portable

class PortableFileArrivalContext(val generation: Long, val source: String, val permitted: Boolean, val hasFile: Boolean)
class PortableFileInspection(val requiresPassword: Boolean, val previewCount: Long, val safeError: String?)
class PortableFileAutoImport(val saved: Boolean, val addedCount: Long)
interface PortableFileArrivalPort {
    fun fileArrivalContext(): PortableFileArrivalContext
    fun inspectArrivingFile(request: PortableFileArrivalRequest): PortableFileInspection
    fun importArrivingPlainEmail(request: PortableFileArrivalRequest): PortableFileAutoImport
}
class PortableFileArrivalRequest internal constructor(val kind: String, val generation: Long, val source: String) {
    override fun toString() = "PortableFileArrivalRequest(redacted)"
}
class PortableFileArrivalCompletion(val accepted: Boolean, val destination: String, val draft: Map<String, String>,
    val clearSource: Boolean, val message: String) {
    val previewCount: Long get() = draft["previewCount"]?.toLongOrNull() ?: -1
}

/** Synchronous file admission and preview/routing policy. Hosts own bounded file buffers and OS IO.
 * Source tokens identify the exact file selection, not its filename or bytes. Never persist them.
 */
class PortableFileArrivalController {
    /** Every message this controller shows. A host assigns its own value to translate them. */
    var strings: VaultControllerStrings = VaultControllerStrings()

    private var pending: PortableFileArrivalRequest? = null
    val busy: Boolean get() = pending != null
    fun cancel() { pending = null }
    fun submit(port: PortableFileArrivalPort, kind: String): PortableFileArrivalCompletion {
        if (busy) return rejected()
        if (kind !in setOf("backup", "preferences", "fairEmail", "passwordsCsv", "thunderbird", "sshBoss"))
            return PortableFileArrivalCompletion(true, "", emptyMap(), true, strings.importFormatUnsupported)
        val context = try { port.fileArrivalContext() } catch (_: Exception) { null }
        if (context == null || !context.permitted || !context.hasFile || context.source.isEmpty()) return rejected()
        val request = PortableFileArrivalRequest(kind, context.generation, context.source)
        pending = request
        fun current(): Boolean {
            if (pending !== request) return false
            val fresh = try { port.fileArrivalContext() } catch (_: Exception) { null }
            return fresh != null && fresh.permitted && fresh.hasFile && fresh.generation == request.generation && fresh.source == request.source
        }
        try {
            val inspection = try { port.inspectArrivingFile(request) } catch (_: Exception) {
                PortableFileInspection(true, -1, null)
            }
            if (!current()) return rejected()
            if (kind == "fairEmail" && !inspection.requiresPassword) {
                val imported = try { port.importArrivingPlainEmail(request) } catch (_: Exception) { PortableFileAutoImport(false, -1) }
                if (!current()) return rejected()
                if (imported.saved && imported.addedCount >= 0) {
                    val count = imported.addedCount
                    val summary = if (count == 0L) strings.importNoNewEntries
                        else strings.mergedEntries(count)
                    return PortableFileArrivalCompletion(true, "", emptyMap(), true, summary)
                }
            }
            if (kind == "thunderbird" && inspection.previewCount !in 1..Int.MAX_VALUE.toLong())
                return PortableFileArrivalCompletion(true, "", emptyMap(), true,
                    inspection.safeError?.takeIf { it.isNotBlank() } ?: strings.thunderbirdInvalid)
            val destination = when (kind) {
                "fairEmail" -> "fairEmailImport"
                "passwordsCsv" -> "passwordImportChoice"
                "thunderbird" -> "thunderbirdConfirm"
                "sshBoss" -> "sshBossImport"
                "preferences" -> "prefsConfirm"
                else -> "restore"
            }
            val draft = when (kind) {
                "thunderbird" -> mapOf("previewCount" to inspection.previewCount.toString())
                "backup", "preferences" -> mapOf("password" to "")
                else -> emptyMap()
            }
            return PortableFileArrivalCompletion(true, destination, draft, false, "")
        } finally { if (pending === request) pending = null }
    }
    private fun rejected() = PortableFileArrivalCompletion(false, "", emptyMap(), false, "")
}
