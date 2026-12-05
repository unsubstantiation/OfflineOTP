package com.fairuniversal.offlineotp.ui.portable

/** Fresh capability state, never a cached display snapshot. No file data or credentials. */
class PortableNewVaultRestoreContext(val generation: Long, val hasVault: Boolean, val unlocked: Boolean,
    val hasFile: Boolean, val permitted: Boolean)

interface PortableNewVaultRestorePort {
    fun context(): PortableNewVaultRestoreContext
    /** Synchronous, with generation/file/location admission checked again immediately before mutation. */
    fun execute(request: PortableNewVaultRestoreRequest): PortableNewVaultRestoreResult
}
class PortableNewVaultRestoreResult(val saved: Boolean, val recoveryRequired: Boolean, val safeError: String?)

object PortableNewVaultRestoreInput {
    /** English defaults, for a caller that has no host value to hand in (the Swift bridge among them). */
    fun validationError(backupPassword: String, newPassword: String, confirmation: String, format: String,
                        variant: String): String? =
        validationError(backupPassword, newPassword, confirmation, format, variant, VaultControllerStrings())

    fun validationError(backupPassword: String, newPassword: String, confirmation: String, format: String,
                        variant: String, strings: VaultControllerStrings): String? = when {
        format !in setOf("vault-copy", "offlineotp", "andotp") || variant !in setOf("encrypted", "plain", "pre063") ||
            (format != "andotp" && variant != "encrypted") -> strings.backupFormatUnsupported
        backupPassword.length > PortableInputBounds.MAX_TEXT_CHARS ||
            (backupPassword.isEmpty() && !(format == "andotp" && variant == "plain")) -> strings.backupPasswordInvalid
        newPassword.length !in PortableRekeyInput.MIN_PASSWORD_CHARS..PortableRekeyInput.MAX_PASSWORD_CHARS ->
            strings.newVaultPasswordRange(PortableRekeyInput.MIN_PASSWORD_CHARS.toLong(),
                PortableRekeyInput.MAX_PASSWORD_CHARS.toLong())
        newPassword != confirmation -> strings.newVaultPasswordsDiffer
        else -> null
    }

    fun recoveryMessage(): String = recoveryMessage(VaultControllerStrings())

    fun recoveryMessage(strings: VaultControllerStrings): String = strings.newVaultRecovery
}
class PortableNewVaultRestoreCredentials internal constructor(val backupPassword: String, val vaultPassword: String) {
    override fun toString() = "PortableNewVaultRestoreCredentials(redacted)"
}
class PortableNewVaultRestoreRequest internal constructor(val generation: Long, val format: String, val variant: String,
    backupPassword: String, newPassword: String) {
    private var credentials: PortableNewVaultRestoreCredentials? = PortableNewVaultRestoreCredentials(backupPassword, newPassword)
    internal var consumed = false
        private set
    fun takeCredentials(): PortableNewVaultRestoreCredentials? = credentials.also {
        credentials = null
        if (it != null) consumed = true
    }
    internal fun discard() { credentials = null }
    override fun toString() = "PortableNewVaultRestoreRequest(redacted)"
}

/** Presentation-thread confined. String cleanup releases references, not immutable string contents.
 * This is a synchronous handoff, not revocable authority for an asynchronous write.
 */
class PortableNewVaultRestoreController {
    /** Every message this controller shows. A host assigns its own value to translate them. */
    var strings: VaultControllerStrings = VaultControllerStrings()

    private var pending: PortableNewVaultRestoreRequest? = null
    var active = true
        private set
    val busy: Boolean get() = pending != null
    var error: String? = null
        private set

    fun begin(context: PortableNewVaultRestoreContext, backupPassword: String, newPassword: String, confirmation: String,
              format: String, variant: String): PortableNewVaultRestoreRequest? {
        if (!active || busy) return null
        error = null
        if (!context.permitted || context.hasVault || context.unlocked || !context.hasFile || context.generation > Long.MAX_VALUE - 2) {
            error = if (context.hasVault || context.unlocked) strings.vaultAlreadyExists else strings.newVaultReselect
            return null
        }
        PortableNewVaultRestoreInput.validationError(backupPassword, newPassword, confirmation, format, variant, strings)?.let {
            error = it; return null
        }
        return PortableNewVaultRestoreRequest(context.generation, format, variant, backupPassword, newPassword).also { pending = it }
    }

    fun complete(request: PortableNewVaultRestoreRequest, result: PortableNewVaultRestoreResult,
                 context: PortableNewVaultRestoreContext): PortableSubmitCompletion {
        if (!active || pending !== request) { request.discard(); return PortableSubmitCompletion(false, false, "") }
        request.discard(); pending = null
        // Native first-run execution begins unlock (+1), then adopts the new key (+1).
        val saved = request.consumed && result.saved && context.permitted && context.hasVault && context.unlocked &&
            context.generation == request.generation + 2
        if (saved) { close(); return PortableSubmitCompletion(true, true, strings.vaultRestored) }
        if (request.consumed && (result.recoveryRequired || context.hasVault)) {
            val message = strings.newVaultRecovery
            close()
            return PortableSubmitCompletion(true, true, message)
        }
        if (!context.permitted || context.unlocked || context.generation !in request.generation..request.generation + 1) {
            close(); return PortableSubmitCompletion(false, false, "")
        }
        error = result.safeError ?: strings.newVaultRestoreFailed
        return PortableSubmitCompletion(true, false, error.orEmpty())
    }

    fun submit(port: PortableNewVaultRestorePort, backupPassword: String, newPassword: String, confirmation: String,
               format: String, variant: String): PortableSubmitCompletion {
        if (!active || busy) return PortableSubmitCompletion(false, false, error.orEmpty())
        val context = try { port.context() } catch (_: Exception) {
            error = strings.newVaultReselect
            return PortableSubmitCompletion(false, false, error.orEmpty())
        }
        val request = begin(context, backupPassword, newPassword, confirmation, format, variant)
            ?: return PortableSubmitCompletion(false, false, error.orEmpty())
        val result = try { port.execute(request) } catch (_: Exception) {
            PortableNewVaultRestoreResult(false, false, null)
        }
        if (!active || pending !== request) { request.discard(); return PortableSubmitCompletion(false, false, "") }
        return try {
            val after = try { port.context() } catch (_: Exception) {
                val consumed = request.consumed
                close()
                return PortableSubmitCompletion(true, true, if (consumed) strings.newVaultRecovery
                    else strings.newVaultReopen)
            }
            complete(request, result, after)
        } finally { request.discard() }
    }

    fun close() { pending?.discard(); pending = null; active = false; error = null }
}
