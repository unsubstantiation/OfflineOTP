package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.ScreenTimerController
import com.fairuniversal.offlineotp.domain.*
import com.fairuniversal.offlineotp.desktop.storage.DesktopManagedBackupDirectory
import com.fairuniversal.offlineotp.desktop.storage.PrivateFiles
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.locks.ReentrantLock

/** Desktop capabilities for the common foreground backup session. */
class DesktopAutomaticBackup(
    private val state: DesktopVaultState,
    private val scheduler: ScreenTimerController.Scheduler,
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val changed: () -> Unit,
    private val snapshot: () -> String = { VaultJson.entriesToString(state.snapshot()) },
    private val seal: (String, String) -> ByteArray = EncryptedBackupCodec::seal,
    private val rawSnapshot: ((javax.crypto.SecretKey) -> ByteArray)? = null
) {
    @Volatile private var closed = false
    private val session = AutomaticBackupSession(object : AutomaticBackupSessionExecution {
        override fun mutex(): AutomaticBackupMutex = object : AutomaticBackupMutex {
            private val lock = ReentrantLock()
            override fun lock() = lock.lock()
            override fun unlock() = lock.unlock()
        }
        override fun enqueue(action: () -> Unit) = worker.execute(action)
        override fun dispatch(action: () -> Unit) = dispatch(Runnable(action))
        override fun schedule(delayMillis: Long, action: () -> Unit): AutomaticBackupTimer {
            val callback = Runnable(action)
            scheduler.postDelayed(callback, delayMillis)
            return object : AutomaticBackupTimer { override fun cancel() = scheduler.remove(callback) }
        }
    }, object : AutomaticBackupExportSealer {
        override fun seal(password: String, document: String) = seal.invoke(password, document)
    })
    val vaultCopy get() = session.vaultCopy
    val enabled get() = session.enabled
    val busy get() = session.busy
    val failed get() = session.failed
    val message get() = session.message
    fun dismissNotice() = session.dismissNotice()
    fun vaultChanged() = session.vaultChanged()
    fun disable() = session.disable()
    fun close() { closed = true; disable() }
    fun runNow() = session.runNow()
    fun reportRestoreFailure() = session.reportRestoreFailure()

    fun configure(folder: File, password: CharArray, confirmation: CharArray, minutes: Int, retention: Int,
                  beforeEnable: () -> Unit = {}): Boolean = try {
        configureSession(folder, AutomaticBackupSessionSettings(password.concatToString(), confirmation.concatToString(),
            minutes, retention, false, true), beforeEnable)
    } finally { password.fill('\u0000'); confirmation.fill('\u0000') }

    fun configureSnapshots(folder: File, minutes: Int, retention: Int, beforeEnable: () -> Unit = {}): Boolean =
        configureSession(folder, AutomaticBackupSessionSettings("", "", minutes, retention, true, true), beforeEnable)

    private fun configureSession(folder: File, settings: AutomaticBackupSessionSettings, beforeEnable: () -> Unit): Boolean =
        session.configure(settings, object : AutomaticBackupSessionPort {
            override fun context() = AutomaticBackupSessionContext(state.generation, !closed && !state.isLocked)
            override fun workerPermitted(generation: Long) = !closed && !state.isLocked && state.generation == generation
            override fun prepareDirectory(): AutomaticBackupSessionDirectory {
                val canonical = folder.toPath().toRealPath().toFile()
                require(canonical.isDirectory)
                val managed = File(canonical, "OfflineOTP-automatic")
                require(!Files.isSymbolicLink(managed.toPath()))
                PrivateFiles.ensureDirectory(managed)
                return Directory(managed)
            }
            override fun snapshotDocument() = snapshot()
            override fun snapshotVault() = rawSnapshot?.invoke(state.key)
            override fun remember(settings: AutomaticBackupSessionSettings, admission: BackupWorkAdmission) {
                check(admission.active()); beforeEnable(); check(admission.active())
            }
            override fun changed() = changed.invoke()
        })

    private class Directory(private val folder: File) : AutomaticBackupSessionDirectory {
        private var references = 1
        @Synchronized override fun retainForWorker(): Boolean {
            if (references == 0) return false
            references++; return true
        }
        @Synchronized override fun releaseReference() { if (references > 0) references-- }
        override fun write(encrypted: ByteArray, admission: BackupWorkAdmission, keep: Int, fileExtension: String): Boolean {
            val executor = AutomaticBackupExecutor()
            val name = requireNotNull(executor.name(System.currentTimeMillis(), UUID.randomUUID().toString(), fileExtension))
            return executor.write(DesktopManagedBackupDirectory(folder), admission, name, encrypted, keep, fileExtension).saved
        }
    }
    companion object {
        internal fun prune(folder: File, keep: Int, extension: String = "aes", active: () -> Boolean = { true }) {
            check(AutomaticBackupExecutor().prune(DesktopManagedBackupDirectory(folder), object : BackupWorkAdmission {
                override fun active() = active()
            }, keep, extension).saved)
        }
    }
}
