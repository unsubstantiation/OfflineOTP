@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*

/** The still-native vault supplies its key to the typed credential service through this boundary.
 * The session's admission capability MUST be used at the persistence mutation. */
interface IosAutomaticBackupConfigurationPersistence {
    @Throws(Exception::class)
    fun rememberBackupConfiguration(configuration: AutomaticBackupConfigurationRecord, admission: BackupWorkAdmission)
}

internal class IosBackupSessionDirectory(directory: NSURL) : AutomaticBackupSessionDirectory {
    private val lock = NSLock()
    private val lease = IosBackupLocation().lease(directory)
    private var references = 1
    private val managed: NSURL
    init {
        try {
            val root = checkNotNull(directory.URLByStandardizingPath?.URLByResolvingSymlinksInPath?.path)
            managed = NSURL.fileURLWithPath(IosAutomaticBackupServices().prepareDirectory(root), isDirectory = true)
        } catch (failure: Exception) { lease.close(); throw failure }
    }
    override fun retainForWorker(): Boolean {
        lock.lock()
        return try {
            if (references !in 1 until Int.MAX_VALUE) false else { references++; true }
        } finally { lock.unlock() }
    }
    override fun releaseReference() {
        lock.lock()
        val last = try { if (references <= 0) false else { references--; references == 0 } } finally { lock.unlock() }
        if (last) lease.close()
    }
    override fun write(encrypted: ByteArray, admission: BackupWorkAdmission, keep: Int, fileExtension: String): Boolean =
        IosCoordinatedAutomaticBackup().write(managed, admission, encrypted, keep, fileExtension)
    override fun toString() = "IosBackupSessionDirectory(redacted)"
}

/** Kotlin/Native OS bindings around the common session, not a second session workflow. */
class IosSessionAutomaticBackup {
    private val platformExecution = IosAutomaticBackupDispatch()
    private val writer = EncryptedBackupWriter(VaultBackupEncryption(VaultCryptoEngine(AppleVaultCryptoPrimitives())))
    private val session = AutomaticBackupSession(object : AutomaticBackupSessionExecution {
        override fun mutex(): AutomaticBackupMutex = object : AutomaticBackupMutex {
            private val native = NSLock()
            override fun lock() { native.lock() }
            override fun unlock() { native.unlock() }
        }
        override fun enqueue(action: () -> Unit) = platformExecution.enqueue(action)
        override fun dispatch(action: () -> Unit) = platformExecution.onMain(action)
        override fun schedule(delayMillis: Long, action: () -> Unit): AutomaticBackupTimer =
            platformExecution.schedule(delayMillis.toDouble() / 1000, action)
    }, object : AutomaticBackupExportSealer {
        override fun seal(password: String, document: String) = writer.seal(password, document)
    })
    val enabled: Boolean get() = session.enabled
    val busy: Boolean get() = session.busy
    val failed: Boolean get() = session.failed
    val vaultCopy: Boolean get() = session.vaultCopy
    val message: String get() = session.message
    fun disable() = session.disable()
    fun runNow() = session.runNow()
    fun vaultChanged() = session.vaultChanged()
    fun dismissNotice() = session.dismissNotice()
    fun reportRestoreFailure() = session.reportRestoreFailure()

    fun configure(directory: NSURL, settings: AutomaticBackupSessionSettings,
        sessionContext: () -> AutomaticBackupSessionContext, requestContext: () -> AutomaticBackupSessionContext, documentSnapshot: () -> String?, vaultSnapshot: (() -> ByteArray?)?,
        notifyHost: () -> Unit, persistence: IosAutomaticBackupConfigurationPersistence?): Boolean {
        // Persistence is synchronous configure-only authority. Do not keep the native host alive
        // through the enabled session; the other callbacks are supplied as weak-host closures.
        var pendingPersistence = persistence
        return try {
            session.configure(settings, object : AutomaticBackupSessionPort {
                override fun context() = sessionContext()
                override fun configurationContext() = requestContext()
                override fun prepareDirectory(): AutomaticBackupSessionDirectory = IosBackupSessionDirectory(directory)
                override fun snapshotDocument() = documentSnapshot()
                override fun snapshotVault() = vaultSnapshot?.invoke()
                override fun changed() = notifyHost()
                override fun remember(settings: AutomaticBackupSessionSettings, admission: BackupWorkAdmission) {
                    check(admission.active())
                    val config = IosAutomaticBackupCredentials().createConfiguration(directory, settings.password, settings.minutes, settings.keep, settings.vaultCopy)
                    check(admission.active())
                    checkNotNull(pendingPersistence).rememberBackupConfiguration(config, admission)
                }
            })
        } finally { pendingPersistence = null }
    }
    override fun toString() = "IosSessionAutomaticBackup(redacted)"
}
