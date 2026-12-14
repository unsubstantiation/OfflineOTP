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
class PortablePayloadImportReply(val status: String, val safeMessage: String?) {
    var count: Int = -1
    var received: Int = -1
    var expected: Int = -1
    var collecting: Boolean = false
}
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
    /** Every message this controller shows. A host assigns its own value to translate them. */
    var strings: VaultControllerStrings = VaultControllerStrings()

    private var pending: PortablePayloadImportRequest? = null
    private var imagePayload: String? = null
    private var batchDuplicatePolicy: Boolean? = null
    val collecting: Boolean get() = batchDuplicatePolicy != null
    val busy: Boolean get() = pending != null
    val imageReady: Boolean get() = imagePayload != null
    var imageFailed: Boolean = false
        private set
    var message: String = ""
        private set

    fun surface(link: String, collecting: Boolean, cameraSupported: Boolean, migrationNotice: String?,
                allowAdditional: Boolean = false): PortableSurfaceState =
        VaultOperationSurfaces().linkImport(link, collecting, imageReady, imageFailed, cameraSupported, migrationNotice,
            batchDuplicatePolicy ?: allowAdditional).copy(
            busy = busy, message = message.ifEmpty { migrationNotice.orEmpty() })

    fun imageDecoded(payload: String?) {
        if (busy) return
        imagePayload = payload?.takeIf { it.isNotEmpty() }
        imageFailed = imagePayload == null
    }
    fun discardImage() { if (!busy) { imagePayload = null; imageFailed = false } }
    fun cancel() {
        pending?.discard(); pending = null
        imagePayload = null; imageFailed = false; message = ""; batchDuplicatePolicy = null
    }
    fun submitImage(port: PortablePayloadImportPort, allowAdditional: Boolean): PortablePayloadImportCompletion {
        val payload = imagePayload ?: return PortablePayloadImportCompletion(false, false, strings.qrImageMissing)
        return submit(port, payload, allowAdditional)
    }
    fun submit(port: PortablePayloadImportPort, text: String, allowAdditional: Boolean): PortablePayloadImportCompletion {
        if (busy) return PortablePayloadImportCompletion(false, false, "")
        val context = try { port.payloadContext() } catch (_: Exception) { null }
        if (context == null || !context.permitted) return PortablePayloadImportCompletion(false, false, strings.vaultContextLost)
        val payload = text.trim()
        if (payload.isEmpty() || payload.length > PortableInputBounds.MAX_URI_CHARS)
            return PortablePayloadImportCompletion(false, false, strings.linkMissing)
        val policy = batchDuplicatePolicy ?: allowAdditional
        val request = PortablePayloadImportRequest(context.generation, policy, payload)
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
            if (reply.status != "migration-imported" && reply.status != "migration-confirmation") {
                reply = PortablePayloadImportReply("failed", reply.safeMessage)
                try { port.cancelPayloadMigration() } catch (_: Exception) { /* No retained confirmation on retry. */ }
            }
        }
        request.discard(); pending = null
        val success = reply.status == "added" || reply.status == "migration-imported"
        batchDuplicatePolicy = if (reply.collecting || reply.status in setOf("migration-progress", "duplicate-part", "different-export", "expected-migration")) policy else null
        imagePayload = if (reply.status == "duplicate-issuer") payload else null
        imageFailed = false
        message = PayloadImportPresentation.message(reply, strings)
        return PortablePayloadImportCompletion(true, success || reply.status == "migration-confirmation", message)
    }
}

/** Semantic outcomes and recovery wording, shared by URI, camera/image and migration adapters. */
object PayloadImportPresentation {
    fun message(reply: PortablePayloadImportReply, strings: VaultControllerStrings): String = when (reply.status) {
        "added" -> if (reply.count >= 0) strings.payloadImportedFormat.replace("{count}", reply.count.toString()) else strings.linkImportAdded
        "migration-imported" -> reply.safeMessage?.takeIf { it.isNotBlank() } ?: strings.migrationImported
        "migration-confirmation" -> ""
        "duplicate-issuer" -> strings.migrationDuplicateIssuer
        "duplicate-entry" -> strings.payloadDuplicateEntry
        "duplicate-part" -> strings.payloadDuplicatePart
        "different-export" -> strings.payloadDifferentExport
        "expected-migration" -> strings.payloadExpectedMigration
        "migration-progress" -> reply.safeMessage?.takeIf { it.isNotBlank() } ?: if (reply.received >= 0 && reply.expected >= reply.received)
            strings.payloadProgressFormat.replace("{received}", reply.received.toString()).replace("{expected}", reply.expected.toString())
            else strings.migrationProgress
        "save-failed" -> strings.payloadSaveFailed
        else -> reply.safeMessage?.takeIf { it.isNotBlank() } ?: strings.linkImportFailed
    }
    /** Leaving an import form for a source picker preserves a pending batch, not a dismiss event. */
    fun retainBatchForSource(collecting: Boolean): Boolean = collecting
}
