package com.fairuniversal.offlineotp.domain

/** Non-secret durable retry state; fingerprints are keyed, never plaintext vault digests. */
data class PendingBackupMarker(val token: String, val before: String?)
data class PendingBackupStage(val marker: PendingBackupMarker, val previous: PendingBackupMarker?, val durable: Boolean)

interface PendingBackupStore {
    fun read(): PendingBackupMarker?
    /** Atomically replace both fields, or clear both for null. False means durability uncertain. */
    fun write(marker: PendingBackupMarker?): Boolean
}

/** Caller serializes persistence operations with vault mutation admission. Claims have their own
 * mutex so cancellation can release without taking the vault lock (and reversing lock order).
 * Platform storage/UUID capabilities do not decide retry, rollback or stale completion policy. */
class PendingBackupOwner(private val store: PendingBackupStore, private val claimsMutex: AutomaticBackupMutex,
    private val newToken: () -> String) {
    private val inFlight = mutableSetOf<String>()
    private val policy = BackupAutomationPolicy()
    private fun <T> claims(action: () -> T): T {
        claimsMutex.lock()
        return try { action() } finally { claimsMutex.unlock() }
    }
    fun read(): PendingBackupMarker? = store.read()
    fun claim(token: String): Boolean = store.read()?.token == token && claims { inFlight.add(token) }
    fun release(token: String) { claims { inFlight.remove(token) } }
    fun stage(before: String?): PendingBackupStage {
        val previous = store.read()
        val token = newToken()
        require(token.isNotEmpty() && token != previous?.token)
        val marker = PendingBackupMarker(token, previous?.before ?: if (previous == null) before else null)
        return PendingBackupStage(marker, previous, store.write(marker))
    }
    fun rollback(stage: PendingBackupStage) {
        if (store.read()?.token == stage.marker.token) store.write(stage.previous)
    }
    fun canDropReverted(marker: PendingBackupMarker, digest: String?): Boolean = policy.canDropReverted(
        store.read() == marker, marker.before, digest, claims { inFlight.any { it != marker.token } })
    fun complete(token: String) {
        val current = store.read() ?: return
        if (current.token == token) store.write(null)
        else if (policy.clearPriorDigest(false, current.before != null)) {
            // An older successful copy invalidates the original pre-change digest: newer work
            // must still be retried even if the vault later returns to its original contents.
            store.write(PendingBackupMarker(current.token, null))
        }
    }
    fun clear(): Boolean { claims { inFlight.clear() }; return store.write(null) }
}

/** Triggered backups share workers with foreground sessions, but retain a durable retry marker
 * rather than a foreground timer. Native tasks must invoke finished on cancellation/completion. */
enum class PendingBackupMode { VAULT_COPY, LOGIN_KEY, SEPARATE_PASSWORD }
enum class PendingBackupLaunchFailure { UNAVAILABLE, AWAITING_PASSWORD }
class PendingBackupAvailability(val folder: Boolean, val unlocked: Boolean, val vaultCopy: Boolean,
    val login: Boolean, val passwordAuthentication: Boolean, val loginKey: Boolean, val separatePassword: Boolean)
interface PendingBackupTask {
    fun start()
    fun cancel()
}
interface PendingBackupLaunchPort {
    fun claim(): Boolean
    fun release()
    fun complete()
    fun availability(): PendingBackupAvailability
    /** Transfers task/resource ownership. If construction throws, the capability cleans up. */
    fun prepare(mode: PendingBackupMode, finished: (Boolean) -> Unit): PendingBackupTask
    fun failed(reason: PendingBackupLaunchFailure)
}

/** Common launch/claim owner. Persistence capabilities serialize with vault mutation admission;
 * task capabilities enforce live authority during execution. Completion can arrive on a worker.
 * Never holds its own mutex while calling persistence or tasks. */
class PendingBackupLauncher(private val mutex: AutomaticBackupMutex) {
    private fun <T> locked(action: () -> T): T {
        mutex.lock()
        return try { action() } finally { mutex.unlock() }
    }
    fun launch(port: PendingBackupLaunchPort) {
        fun failed(reason: PendingBackupLaunchFailure) { try { port.failed(reason) } catch (_: Exception) { } }
        val claimed = try { port.claim() } catch (_: Exception) {
            failed(PendingBackupLaunchFailure.UNAVAILABLE); return
        }
        if (!claimed) return
        var finished = false
        fun finish(success: Boolean) {
            if (!locked { if (finished) false else { finished = true; true } }) return
            try { if (success) port.complete() } finally { port.release() }
        }
        var task: PendingBackupTask? = null
        try {
            val state = port.availability()
            val mode = when {
                !state.folder -> null
                state.vaultCopy -> if (state.unlocked) PendingBackupMode.VAULT_COPY else null
                state.login -> if (state.passwordAuthentication && state.loginKey) PendingBackupMode.LOGIN_KEY else null
                state.separatePassword -> PendingBackupMode.SEPARATE_PASSWORD
                else -> null
            }
            if (mode == null) {
                finish(false)
                failed(if (state.folder && !state.vaultCopy && state.login && state.passwordAuthentication && !state.loginKey)
                    PendingBackupLaunchFailure.AWAITING_PASSWORD else PendingBackupLaunchFailure.UNAVAILABLE)
                return
            }
            task = port.prepare(mode, ::finish)
            // A capability may synchronously cancel during construction (e.g. revoked key lease).
            if (locked { finished }) { task.cancel(); return }
            task.start()
        } catch (_: Exception) {
            try { task?.cancel() } catch (_: Exception) { }
            try { finish(false) } catch (_: Exception) { }
            failed(PendingBackupLaunchFailure.UNAVAILABLE)
        }
    }
}

enum class BackupTriggerFailure { DISABLED, NO_LOCATION, NO_PASSWORD, UNSUPPORTED_ENCRYPTION }
/** Lazy probes preserve gate order: never acquire a throttle slot or read credentials for an
 * ineligible trigger. Work execution must independently revalidate settings/session authority. */
interface BackupTriggerPort {
    fun enabled(): Boolean
    fun locationAvailable(): Boolean
    fun unlocked(): Boolean
    fun vaultCopy(): Boolean
    fun loginPassword(): Boolean
    fun automaticEnabled(): Boolean
    fun pending(): Boolean
    fun acquireSlot(): Boolean
    fun passwordAvailable(): Boolean
    fun supportedEncryption(): Boolean
    fun failed(reason: BackupTriggerFailure)
    fun enqueueUnique()
}

/** A broadcast retries committed pending work; it never creates a snapshot or bootstraps a key. */
class PendingBackupTrigger {
    fun receive(port: BackupTriggerPort) {
        if (!port.enabled()) { port.failed(BackupTriggerFailure.DISABLED); return }
        if (!port.locationAvailable()) { port.failed(BackupTriggerFailure.NO_LOCATION); return }
        if (!port.unlocked() || port.vaultCopy() || port.loginPassword() || !port.automaticEnabled() || !port.pending()) return
        if (!port.acquireSlot()) return
        if (!port.passwordAvailable()) { port.failed(BackupTriggerFailure.NO_PASSWORD); return }
        if (!port.supportedEncryption()) { port.failed(BackupTriggerFailure.UNSUPPORTED_ENCRYPTION); return }
        port.enqueueUnique()
    }
}

/** Tracks a native task's delivery lifetime. Queued cancellation releases immediately; cancellation
 * after worker entry leaves release to the worker's finally path. No callbacks run under the lock. */
class BackupTaskCompletion(private val mutex: AutomaticBackupMutex, private val completed: (Boolean) -> Unit) {
    private var started = false
    private var finished = false
    private fun <T> locked(action: () -> T): T {
        mutex.lock()
        return try { action() } finally { mutex.unlock() }
    }
    fun started() { locked { started = true } }
    fun cancelled() {
        val notify = locked {
            if (started || finished) false else { finished = true; true }
        }
        if (notify) completed(false)
    }
    fun finish(success: Boolean) {
        val notify = locked { if (finished) false else { finished = true; true } }
        if (notify) completed(success)
    }
}
