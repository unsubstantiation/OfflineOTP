package com.fairuniversal.offlineotp.domain

interface AutomaticBackupMutex { fun lock(); fun unlock() }
interface AutomaticBackupTimer { fun cancel() }
interface AutomaticBackupSessionExecution {
    fun mutex(): AutomaticBackupMutex
    @Throws(Exception::class) fun enqueue(action: () -> Unit)
    @Throws(Exception::class) fun dispatch(action: () -> Unit)
    @Throws(Exception::class) fun schedule(delayMillis: Long, action: () -> Unit): AutomaticBackupTimer
}
class AutomaticBackupSessionContext(val generation: Long, val permitted: Boolean)
class AutomaticBackupSessionSettings(val password: String, val confirmation: String, val minutes: Int,
    val keep: Int, val vaultCopy: Boolean, val remember: Boolean) {
    override fun toString() = "AutomaticBackupSessionSettings(redacted)"
}
/** Explicit, thread-safe reference lifetime: prepare returns one session reference; retain adds a
 * worker reference. Each reference is released once, including cancellation before worker entry.
 */
interface AutomaticBackupSessionDirectory {
    fun retainForWorker(): Boolean
    fun releaseReference()
    @Throws(Exception::class)
    fun write(encrypted: ByteArray, admission: BackupWorkAdmission, keep: Int, fileExtension: String): Boolean
}
interface AutomaticBackupSessionPort {
    fun context(): AutomaticBackupSessionContext
    /** Optional thread-safe authority probe; never call presentation-confined state here.
     * Platforms without published authority must synchronously disable on lifecycle revocation. */
    fun workerPermitted(generation: Long): Boolean = true
    fun configurationContext(): AutomaticBackupSessionContext = context()
    @Throws(Exception::class) fun prepareDirectory(): AutomaticBackupSessionDirectory
    @Throws(Exception::class) fun snapshotDocument(): String?
    /** Transfers owned saved-container bytes. The session clears the returned buffer. */
    @Throws(Exception::class) fun snapshotVault(): ByteArray?
    @Throws(Exception::class) fun remember(settings: AutomaticBackupSessionSettings, admission: BackupWorkAdmission)
    fun changed()
}

/** Presentation-executor session owner; all worker gates use the supplied platform mutex.
 * Platforms supply snapshots/capabilities, never a second configuration or scheduling workflow.
 * Lock/background/close must call disable synchronously to revoke mutation-time worker admission.
 */
class AutomaticBackupSession(private val execution: AutomaticBackupSessionExecution, private val sealer: AutomaticBackupExportSealer) {
    private class Work(private var payload: AutomaticBackupPayload?, private val mutex: AutomaticBackupMutex, private val permitted: () -> Boolean) : BackupWorkAdmission {
        private val handoff = AutomaticBackupHandoff()
        private fun <T> locked(action: () -> T): T { mutex.lock(); return try { action() } finally { mutex.unlock() } }
        fun take(): AutomaticBackupPayload? = locked {
            if (!handoff.take()) null else payload.also { payload = null }
        }
        fun cancel() {
            val dropped = locked { handoff.cancel(); payload.also { payload = null } }
            try { dropped?.dispose() } catch (_: Exception) { /* No sensitive diagnostics. */ }
        }
        fun finish(): Boolean = locked { handoff.finish() }
        override fun active(): Boolean = locked { handoff.active() } && permitted()
    }
    private val runtime = AutomaticBackupRuntime()
    private var port: AutomaticBackupSessionPort? = null
    private var directory: AutomaticBackupSessionDirectory? = null
    private var password = charArrayOf()
    private var keep = 10
    var vaultCopy = false
        private set
    private var work: Work? = null
    private var timer: AutomaticBackupTimer? = null
    private var timerEpoch: Any? = null
    private var configuring: Any? = null
    val enabled: Boolean get() = runtime.enabled
    val busy: Boolean get() = runtime.busy
    val failed: Boolean get() = runtime.failed
    val message: String get() = runtime.message

    fun configure(settings: AutomaticBackupSessionSettings, port: AutomaticBackupSessionPort): Boolean {
        if (busy || configuring != null || !valid(settings)) return false
        val before = configurationContext(port)
        if (!before.permitted) return false
        val request = Any(); configuring = request
        var prepared: AutomaticBackupSessionDirectory? = null
        fun admitted(): Boolean {
            val fresh = configurationContext(port)
            return configuring === request && fresh.permitted && fresh.generation == before.generation
        }
        try {
            prepared = port.prepareDirectory()
            if (!admitted()) return false
            if (settings.vaultCopy) {
                val preflight = port.snapshotVault() ?: return false
                try { if (preflight.size !in 1..VaultProtocol.MAX_DOCUMENT_BYTES) return false }
                finally { preflight.fill(0) }
            }
            if (!admitted()) return false
            if (settings.remember) port.remember(settings, object : BackupWorkAdmission { override fun active() = admitted() })
            if (!admitted()) return false
            // Unlike public disable, replacing the old session must not cancel our own request.
            apply(runtime.disable())
            if (!admitted()) return false
            this.port = port; directory = prepared; prepared = null
            password = settings.password.toCharArray(); keep = settings.keep; vaultCopy = settings.vaultCopy
            if (!runtime.enable(before.generation, settings.minutes)) { releaseResources(); return false }
            val installed = directory
            runNow()
            return enabled && this.port === port && directory === installed && configuring === request
        } catch (_: Exception) { return false }
        finally {
            try { prepared?.releaseReference() } catch (_: Exception) { /* No sensitive diagnostics. */ }
            if (configuring === request) configuring = null
        }
    }
    fun disable() { configuring = null; apply(runtime.disable()) }
    fun reportRestoreFailure() { configuring = null; apply(runtime.restoreFailed()) }
    fun dismissNotice() { runtime.dismissNotice(); notify(port) }
    fun vaultChanged() { val fresh = context(port); apply(runtime.changed(fresh.generation, fresh.permitted)) }

    fun runNow() {
        val source = port ?: return
        val target = directory ?: return
        val before = context(source)
        if (port !== source || directory !== target) return
        val effect = runtime.begin(before.generation, before.permitted)
        if (effect.kind != AutomaticBackupEffectKind.START) { apply(effect); return }
        val ticket = effect.ticket
        stopTimer()
        val afterTimer = context(source)
        if (!runtime.acceptsSnapshot(ticket, afterTimer.generation, afterTimer.permitted)) {
            apply(runtime.complete(ticket, afterTimer.generation, afterTimer.permitted, false)); return
        }
        var bytes: ByteArray? = null
        var retained = false
        try {
            val document = if (vaultCopy) {
                bytes = source.snapshotVault() ?: error("Missing snapshot")
                require(bytes.size in 1..VaultProtocol.MAX_DOCUMENT_BYTES)
                ""
            } else source.snapshotDocument() ?: error("Missing snapshot")
            val fresh = context(source)
            if (!runtime.acceptsSnapshot(ticket, fresh.generation, fresh.permitted)) {
                apply(runtime.complete(ticket, fresh.generation, fresh.permitted, false)); return
            }
            check(target.retainForWorker()); retained = true
            val mutex = execution.mutex()
            val input = AutomaticBackupSnapshotPayload(document, password.concatToString(), bytes, sealer)
            val extension = input.fileExtension
            val retention = keep
            val payload = object : AutomaticBackupPayload {
                override fun materialize() = input.materialize()
                override fun dispose() { try { input.dispose() } finally { target.releaseReference() } }
            }
            val task = Work(payload, mutex) { source.workerPermitted(before.generation) }
            retained = false // The work token now owns the worker's directory reference.
            work = task
            notify(source)
            val afterNotification = context(source)
            if (work !== task) return
            if (!runtime.acceptsSnapshot(ticket, afterNotification.generation, afterNotification.permitted)) {
                task.cancel(); work = null
                apply(runtime.complete(ticket, afterNotification.generation, afterNotification.permitted, false)); return
            }
            try {
                execution.enqueue {
                    val selected = task.take() ?: return@enqueue
                    val saved = AutomaticBackupWorker().execute(selected, object : AutomaticBackupDestination {
                        override fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean =
                            target.write(encrypted, admission, retention, extension)
                    }, task)
                    try {
                        execution.dispatch {
                            if (work === task && task.finish()) {
                                work = null
                                val current = context(source)
                                apply(runtime.complete(ticket, current.generation, current.permitted, saved))
                            }
                        }
                    } catch (_: Exception) { task.cancel() }
                }
            } catch (_: Exception) {
                task.cancel()
                if (work === task) {
                    work = null
                    val current = context(source)
                    apply(runtime.complete(ticket, current.generation, current.permitted, false))
                }
            }
        } catch (_: Exception) {
            val current = context(source)
            apply(runtime.complete(ticket, current.generation, current.permitted, false))
        } finally {
            bytes?.fill(0)
            if (retained) try { target.releaseReference() } catch (_: Exception) { /* No sensitive diagnostics. */ }
        }
    }
    private fun apply(effect: AutomaticBackupRuntimeEffect) {
        when (effect.kind) {
            AutomaticBackupEffectKind.STOP -> releaseResources()
            AutomaticBackupEffectKind.SCHEDULE -> {
                val owner = directory
                val source = port
                stopTimer()
                if (directory !== owner || port !== source || !enabled || busy) return
                val epoch = Any(); timerEpoch = epoch
                try {
                    val scheduled = execution.schedule(effect.delayMillis) {
                        if (timerEpoch === epoch) { timerEpoch = null; timer = null; runNow() }
                    }
                    if (timerEpoch === epoch) timer = scheduled else scheduled.cancel()
                    notify(port)
                } catch (_: Exception) { if (timerEpoch === epoch) apply(runtime.fail()) }
            }
            else -> Unit
        }
    }
    private fun releaseResources() {
        val priorWork = work; work = null
        val priorDirectory = directory; directory = null
        val priorPort = port; port = null
        val priorPassword = password; password = charArrayOf(); priorPassword.fill('\u0000'); vaultCopy = false
        stopTimer()
        priorWork?.cancel()
        try { priorDirectory?.releaseReference() } catch (_: Exception) { /* No sensitive diagnostics. */ }
        notify(priorPort)
    }
    private fun stopTimer() {
        timerEpoch = null
        val prior = timer; timer = null
        try { prior?.cancel() } catch (_: Exception) { /* Epoch still rejects a late fire. */ }
    }
    private fun context(port: AutomaticBackupSessionPort?): AutomaticBackupSessionContext =
        try { port?.context() ?: AutomaticBackupSessionContext(-1, false) } catch (_: Exception) { AutomaticBackupSessionContext(-1, false) }
    private fun configurationContext(port: AutomaticBackupSessionPort): AutomaticBackupSessionContext =
        try { port.configurationContext() } catch (_: Exception) { AutomaticBackupSessionContext(-1, false) }
    private fun notify(port: AutomaticBackupSessionPort?) { try { port?.changed() } catch (_: Exception) { /* Sanitized host notification. */ } }
    private fun valid(settings: AutomaticBackupSessionSettings): Boolean =
        BackupAutomationPolicy().timing(settings.minutes, settings.keep) && settings.password.length <= EntryMetadata.MAX_TEXT_CHARS &&
            if (settings.vaultCopy) settings.password.isEmpty() && settings.confirmation.isEmpty()
            else BackupAutomationPolicy().valid(settings.minutes, settings.keep, settings.password.length, settings.password == settings.confirmation)
    override fun toString() = "AutomaticBackupSession(redacted)"
}
