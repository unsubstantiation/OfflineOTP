package com.fairuniversal.offlineotp.ui.portable

class PortableAutomaticBackupResumeContext(val generation: Long, val permitted: Boolean, val enabled: Boolean,
    val failed: Boolean, val remembered: Boolean, val settingsBusy: Boolean)

/** Opaque, one-use decrypted configuration capability. Never projects passwords or bookmarks.
 * resume must consume before execution and recheck native session authority at mutation time.
 */
interface PortableAutomaticBackupResumeConfiguration {
    fun resume(generation: Long): Boolean
    fun discard()
}
class PortableAutomaticBackupResumeLoad(val configuration: PortableAutomaticBackupResumeConfiguration?, val failed: Boolean)
interface PortableAutomaticBackupResumePort {
    fun backupResumeContext(): PortableAutomaticBackupResumeContext
    fun loadBackupResumeConfiguration(generation: Long): PortableAutomaticBackupResumeLoad
    fun reportBackupResumeFailure()
}

/** Synchronous presentation-executor orchestration. Cancellation revokes sequencing/publication,
 * not a write already executing in a capability; native worker cancellation remains mandatory.
 */
class PortableAutomaticBackupResumeController {
    private var pending: Any? = null
    val busy: Boolean get() = pending != null
    fun cancel() { pending = null }

    fun restore(port: PortableAutomaticBackupResumePort): Boolean {
        if (busy) return false
        val before = context(port) ?: return false
        if (!admitted(before) || !before.remembered) return false
        val request = Any()
        pending = request
        var configuration: PortableAutomaticBackupResumeConfiguration? = null
        fun current(): Boolean {
            if (pending !== request) return false
            val fresh = context(port) ?: return false
            return fresh.generation == before.generation && admitted(fresh)
        }
        fun fail(): Boolean {
            if (current()) try { port.reportBackupResumeFailure() } catch (_: Exception) { /* Sanitized by the capability. */ }
            return false
        }
        try {
            val loaded = try { port.loadBackupResumeConfiguration(before.generation) } catch (_: Exception) { return fail() }
            configuration = loaded.configuration
            if (!current()) return false
            if (loaded.failed) return fail()
            val selected = configuration ?: return false // A missing record is not a corrupt record.
            val resumed = try { selected.resume(before.generation) } catch (_: Exception) { return fail() }
            // Enabling changes service state, so post-execution admission differs from pre-load admission.
            if (pending !== request) return false
            val after = context(port) ?: return false
            if (!after.permitted || after.generation != before.generation || after.settingsBusy) return false
            if (!resumed) return fail()
            return after.enabled && !after.failed
        } finally {
            try { configuration?.discard() } catch (_: Exception) { /* Do not log decrypted configuration. */ }
            if (pending === request) pending = null
        }
    }
    private fun admitted(context: PortableAutomaticBackupResumeContext) = context.permitted && !context.enabled &&
        !context.failed && !context.settingsBusy
    private fun context(port: PortableAutomaticBackupResumePort): PortableAutomaticBackupResumeContext? =
        try { port.backupResumeContext() } catch (_: Exception) { null }
    override fun toString() = "PortableAutomaticBackupResumeController(redacted)"
}
