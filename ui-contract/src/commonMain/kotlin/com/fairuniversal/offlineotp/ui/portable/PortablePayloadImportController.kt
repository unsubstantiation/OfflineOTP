package com.fairuniversal.offlineotp.ui.portable

class PortablePayloadImportContext(val generation: Long, val permitted: Boolean)
interface PortablePayloadImportPort {
    fun payloadContext(): PortablePayloadImportContext
    /** Synchronous capability; recheck authority immediately before mutation. */
    fun executePayload(request: PortablePayloadImportRequest): PortablePayloadImportReply
    fun confirmPayloadMigration(generation: Long): PortablePayloadImportReply
    fun cancelPayloadMigration()
}
/** Capability statuses, not display strings. Unknown statuses fail closed. */
class PortablePayloadImportReply(val status: String, val safeMessage: String?)
class PortablePayloadImportRequest internal constructor(val generation: Long, val allowAdditional: Boolean, payload: String) {
    private var payload: String? = payload
    internal var consumed = false
        private set
    fun takePayload(): String? = payload.also { payload = null; if (it != null) consumed = true }
    internal fun discard() { payload = null }
    override fun toString() = "PortablePayloadImportRequest(redacted)"
}
class PortablePayloadImportCompletion(val accepted: Boolean, val closeSurface: Boolean, val message: String)

/** Main presentation thread only. No asynchronous mutation authority. String cleanup releases references. */
class PortablePayloadImportController {
    private var pending: PortablePayloadImportRequest? = null
    private var imagePayload: String? = null
    val busy: Boolean get() = pending != null
    val imageReady: Boolean get() = imagePayload != null
    var imageFailed: Boolean = false
        private set
    var message: String = ""
        private set

    fun surface(link: String, collecting: Boolean, cameraSupported: Boolean, migrationNotice: String?): PortableSurfaceState =
        VaultOperationSurfaces().linkImport(link, collecting, imageReady, imageFailed, cameraSupported, migrationNotice).copy(
            busy = busy, message = message.ifEmpty { migrationNotice.orEmpty() })

    fun imageDecoded(payload: String?) {
        if (busy) return
        imagePayload = payload?.takeIf { it.isNotEmpty() }
        imageFailed = imagePayload == null
    }
    fun discardImage() { if (!busy) { imagePayload = null; imageFailed = false } }
    fun cancel() {
        pending?.discard(); pending = null
        imagePayload = null; imageFailed = false; message = ""
    }
    fun submitImage(port: PortablePayloadImportPort, allowAdditional: Boolean): PortablePayloadImportCompletion {
        val payload = imagePayload ?: return PortablePayloadImportCompletion(false, false, "Choose a QR image first.")
        return submit(port, payload, allowAdditional)
    }
    fun submit(port: PortablePayloadImportPort, text: String, allowAdditional: Boolean): PortablePayloadImportCompletion {
        if (busy) return PortablePayloadImportCompletion(false, false, "")
        val context = try { port.payloadContext() } catch (_: Exception) { null }
        if (context == null || !context.permitted) return PortablePayloadImportCompletion(false, false, "The vault is locked or backgrounded.")
        val payload = text.trim()
        if (payload.isEmpty()) return PortablePayloadImportCompletion(false, false, "Enter a supported link first.")
        val request = PortablePayloadImportRequest(context.generation, allowAdditional, payload)
        pending = request
        message = ""
        var reply = try { port.executePayload(request) } catch (_: Exception) { PortablePayloadImportReply("failed", null) }
        fun current(): Boolean {
            if (pending !== request) return false
            val fresh = try { port.payloadContext() } catch (_: Exception) { null }
            return fresh != null && fresh.permitted && fresh.generation == request.generation
        }
        fun abandon(): PortablePayloadImportCompletion {
            request.discard()
            if (pending === request) {
                cancel()
                try { port.cancelPayloadMigration() } catch (_: Exception) { /* Best-effort capability cleanup. */ }
            }
            return PortablePayloadImportCompletion(false, false, "")
        }
        if (!current() || !request.consumed) return abandon()
        if (reply.status == "migration-ready") {
            reply = try { port.confirmPayloadMigration(request.generation) } catch (_: Exception) { PortablePayloadImportReply("failed", null) }
            if (!current()) return abandon()
            if (reply.status != "migration-imported") {
                reply = PortablePayloadImportReply("failed", reply.safeMessage)
                try { port.cancelPayloadMigration() } catch (_: Exception) { /* No retained confirmation on retry. */ }
            }
        }
        request.discard(); pending = null
        val success = reply.status == "added" || reply.status == "migration-imported"
        imagePayload = if (reply.status == "duplicate-issuer") payload else null
        imageFailed = false
        message = when (reply.status) {
            "added" -> "Scanned code imported. Review the new entry before copying a code."
            "migration-imported" -> reply.safeMessage?.takeIf { it.isNotBlank() } ?: "Migration accounts imported."
            "duplicate-issuer" -> "An account for this issuer already exists. Enable the checkbox to add another."
            "migration-progress" -> reply.safeMessage?.takeIf { it.isNotBlank() } ?: "Migration code scanned. Scan the remaining codes."
            else -> reply.safeMessage?.takeIf { it.isNotBlank() } ?: "That code could not be imported."
        }
        return PortablePayloadImportCompletion(true, success, message)
    }
}
