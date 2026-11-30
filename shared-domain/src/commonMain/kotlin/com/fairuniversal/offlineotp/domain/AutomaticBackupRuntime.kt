package com.fairuniversal.offlineotp.domain

enum class AutomaticBackupEffectKind { NONE, SCHEDULE, START, STOP }
class AutomaticBackupRuntimeEffect(val kind: AutomaticBackupEffectKind, val delayMillis: Long = -1, val ticket: Long = 0)

/** Presentation-executor confined runtime policy. Hosts execute effects and revoke detached work on
 * STOP before any later write. Tickets do not replace mutation-time provider/session admission.
 */
class AutomaticBackupRuntime {
    private val schedule = AutomaticBackupSchedule()
    private var minutes = 15
    private var generation = 0L
    private var activeTicket = 0L
    val enabled: Boolean get() = schedule.enabled
    val busy: Boolean get() = schedule.busy
    var failed = false
        private set
    var message = "Disabled. Enable for this unlocked session."
        private set

    fun enable(generation: Long, minutes: Int): Boolean {
        if (busy || !schedule.enable(generation, minutes)) return false
        this.minutes = minutes
        this.generation = generation
        activeTicket = 0
        failed = false
        message = "Automatic backups enabled."
        return true
    }
    fun changed(generation: Long, ready: Boolean): AutomaticBackupRuntimeEffect {
        if (!enabled) return none()
        val delay = schedule.changed(generation, ready)
        if (!enabled) return stopped()
        if (delay < 0) return none()
        message = "Vault saved. Automatic backup scheduled shortly."
        return AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.SCHEDULE, delay)
    }
    fun begin(generation: Long, ready: Boolean): AutomaticBackupRuntimeEffect {
        if (!enabled || busy) return none()
        val ticket = schedule.begin(generation, ready)
        if (!enabled) return stopped()
        if (ticket == 0L) return none()
        activeTicket = ticket
        message = "Writing automatic backup…"
        return AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.START, ticket = ticket)
    }
    /** Recheck after synchronous snapshot callbacks, which can reenter lock/rekey/configuration. */
    fun acceptsSnapshot(ticket: Long, generation: Long, ready: Boolean): Boolean =
        enabled && busy && ticket == activeTicket && ready && generation == this.generation
    fun complete(ticket: Long, generation: Long, ready: Boolean, success: Boolean): AutomaticBackupRuntimeEffect {
        if (!enabled || !busy || ticket != activeTicket) return none()
        if (!ready || generation != this.generation) return stopped()
        activeTicket = 0
        val delay = schedule.complete(ticket, generation, ready, success)
        // A foreign ticket must not change active work, messages, or failure state.
        if (schedule.busy) return none()
        if (!enabled) return if (!ready) stopped() else if (!success) fail() else stopped()
        message = if (schedule.pendingChange) "Automatic backup saved. New changes pending; another backup is scheduled shortly."
            else "Automatic backup saved. Next periodic backup in $minutes minutes."
        return AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.SCHEDULE, delay)
    }
    fun disable(): AutomaticBackupRuntimeEffect = stopped()
    fun fail(): AutomaticBackupRuntimeEffect {
        schedule.disable(); activeTicket = 0; failed = true
        message = "Automatic backup failed and was disabled. Existing backups were kept; check the destination before re-enabling."
        return AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.STOP)
    }
    fun restoreFailed(): AutomaticBackupRuntimeEffect {
        schedule.disable(); activeTicket = 0; failed = true
        message = "Saved automatic-backup configuration could not be opened or resumed. After a vault key/password change, re-enter its password and destination, or forget the saved configuration."
        return AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.STOP)
    }
    fun configurationRejected(vaultCopy: Boolean) {
        message = if (vaultCopy) "Cannot enable full vault copies. Migrate the legacy vault in Backups first and choose a writable private folder."
            else "Cannot configure automatic backups. Choose an existing writable private folder."
    }
    fun dismissNotice() { failed = false }
    private fun stopped(): AutomaticBackupRuntimeEffect {
        schedule.disable(); activeTicket = 0; failed = false
        message = "Disabled. Existing backups were kept."
        return AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.STOP)
    }
    private fun none() = AutomaticBackupRuntimeEffect(AutomaticBackupEffectKind.NONE)
    override fun toString() = "AutomaticBackupRuntime(redacted)"
}
