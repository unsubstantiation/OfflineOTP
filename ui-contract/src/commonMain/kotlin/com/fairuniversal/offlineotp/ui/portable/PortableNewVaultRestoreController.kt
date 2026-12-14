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
    /** Shared admission for synchronous and asynchronous native restore executors. */
    fun admissionError(context: PortableNewVaultRestoreContext, backupPassword: String,
                       newPassword: String, confirmation: String, format: String,
                       strings: VaultControllerStrings = VaultControllerStrings()): String? {
        if (!context.permitted || context.hasVault || context.unlocked || !context.hasFile ||
            context.generation > Long.MAX_VALUE - 2) {
            return if (context.hasVault || context.unlocked) strings.vaultAlreadyExists else strings.newVaultReselect
        }
        return validationError(backupPassword, newPassword, confirmation, format, strings)
    }

    /** English defaults, for a caller that has no host value to hand in (the Swift bridge among them). */
    fun validationError(backupPassword: String, newPassword: String, confirmation: String, format: String): String? =
        validationError(backupPassword, newPassword, confirmation, format, VaultControllerStrings())

    fun validationError(backupPassword: String, newPassword: String, confirmation: String, format: String,
                        strings: VaultControllerStrings): String? = when {
        format !in setOf("auto", "vault-copy", "andotp") -> strings.backupFormatUnsupported
        backupPassword.length > PortableInputBounds.MAX_TEXT_CHARS || backupPassword.isEmpty() ->
            strings.backupPasswordInvalid
        else -> SetupCredentialPolicy.validationError(newPassword, confirmation, strings)
    }

    fun recoveryMessage(): String = recoveryMessage(VaultControllerStrings())

    fun recoveryMessage(strings: VaultControllerStrings): String = strings.newVaultRecovery
}
class PortableNewVaultRestoreCredentials internal constructor(val backupPassword: String, val vaultPassword: String) {
    override fun toString() = "PortableNewVaultRestoreCredentials(redacted)"
}
class PortableNewVaultRestoreRequest internal constructor(val generation: Long, val format: String,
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
    private var executing = false
    var active = true
        private set
    val busy: Boolean get() = pending != null
    var error: String? = null
        private set

    fun begin(context: PortableNewVaultRestoreContext, backupPassword: String, newPassword: String, confirmation: String,
              format: String): PortableNewVaultRestoreRequest? {
        if (!active || busy) return null
        error = null
        PortableNewVaultRestoreInput.admissionError(context, backupPassword, newPassword, confirmation, format, strings)?.let {
            error = it; return null
        }
        return PortableNewVaultRestoreRequest(context.generation, format, backupPassword, newPassword).also { pending = it }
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
               format: String): PortableSubmitCompletion {
        if (!active || busy || executing) return PortableSubmitCompletion(false, false, error.orEmpty())
        executing = true
        try {
            val context = try { port.context() } catch (_: Exception) {
                error = strings.newVaultReselect
                return PortableSubmitCompletion(false, false, error.orEmpty())
            }
            val request = begin(context, backupPassword, newPassword, confirmation, format)
                ?: return PortableSubmitCompletion(false, false, error.orEmpty())
            val admitted = try {
                val fresh = port.context()
                active && pending === request && fresh.generation == request.generation && fresh.permitted &&
                    !fresh.hasVault && !fresh.unlocked && fresh.hasFile
            } catch (_: Exception) { false }
            if (!admitted) {
                request.discard()
                if (pending === request) pending = null
                if (active) error = strings.newVaultReselect
                return PortableSubmitCompletion(false, false, error.orEmpty())
            }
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
        } finally { executing = false }
    }

    fun close() { pending?.discard(); pending = null; active = false; error = null }
}
