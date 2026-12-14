package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.ui.portable.EncryptedExportInput
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportFlow
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportFailure
import com.fairuniversal.offlineotp.ui.portable.BackupExportAuthority
import com.fairuniversal.offlineotp.desktop.storage.EncryptedBackupFile
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import java.io.File
import java.nio.file.FileAlreadyExistsException
import java.util.concurrent.Executor

/** UI-thread requests, detached plaintext snapshot, worker encryption/write, guarded UI delivery. */
class DesktopEncryptedExport(
    private val state: DesktopVaultState,
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val changed: () -> Unit,
    private val seal: (String, String) -> ByteArray = EncryptedBackupCodec::seal,
    private val write: (File, ByteArray) -> Unit = EncryptedBackupFile::writeNew,
    private val snapshot: () -> String = { VaultJson.entriesToString(state.entries()) },
    private val plainSeal: ((String) -> ByteArray)? = null,
    private val rawSnapshot: ((javax.crypto.SecretKey) -> ByteArray)? = null,
    private val migrateSnapshot: ((String, javax.crypto.SecretKey, () -> Boolean) -> ByteArray)? = null
) {
    enum class Failure { PASSWORD, EXPORT, EXISTS }
    class Request internal constructor(internal val target: File, internal val generation: Long) {
        internal val flow = EncryptedBackupExportFlow(generation)
        val busy: Boolean get() = flow.busy
        val failure: Failure? get() = flow.failure?.let { Failure.valueOf(it.name) }
    }
    private class Input(val password: String, val document: String, val plainText: Boolean,
                        val key: ByteArray? = null) : AutoCloseable {
        override fun close() { key?.fill(0) }
        override fun toString() = "BackupInput(redacted)"
    }
    /** One export: [delivery] decides whether this session may still write, the handoff owns [Input]. */
    private class Work(input: Input, generation: Long) {
        private val delivery = com.fairuniversal.offlineotp.domain.InterchangeWorkflow(generation).also { check(it.preview(0)) }
        private val handoff = OperationHandoff<Input, Unit>(input, JvmOperationLock(), wipe = { it.close() })
        fun take(generation: Long, ready: Boolean): Input? {
            if (!delivery.consume(generation, ready)) { cancel(); return null }
            return handoff.take()
        }
        fun cancel() { delivery.cancel(); handoff.cancel() }
        // Cancellation before this point suppresses the write. Once writing starts it may finish.
        fun claimWrite(generation: Long, ready: Boolean): Boolean = !handoff.isCanceled() && delivery.current(generation, ready)
    }
    var pending: Request? = null
        private set
    private var completedFlow: EncryptedBackupExportFlow? = null
    val saved: Boolean get() = completedFlow?.succeeded == true
    private var work: Work? = null
    private var closed = false

    fun open(target: File) {
        if (closed || state.isLocked || pending?.busy == true) return
        pending?.flow?.close()
        completedFlow?.close(); completedFlow = null
        pending = Request(target, state.generation)
        changed()
    }
    fun dismiss(request: Request) {
        if (pending !== request) return
        request.flow.close()
        work?.cancel(); work = null; pending = null
        changed()
    }
    fun dismissNotice() { completedFlow?.close(); completedFlow = null; changed() }
    fun close() {
        closed = true; work?.cancel(); work = null
        pending?.flow?.close(); pending = null
        completedFlow?.close(); completedFlow = null
    }

    private fun authority(request: Request) = object : BackupExportAuthority {
        override fun generation() = state.generation
        override fun authorized() = !closed && !state.isLocked && pending === request
    }
    private fun begin(request: Request): Boolean = request.flow.begin(authority(request))
    private fun refuse(request: Request, reason: EncryptedBackupExportFailure): Boolean {
        if (request.flow.preparationFailed(authority(request), reason)) changed()
        return false
    }

    /** Copies ciphertext only. The worker owns a revocable key copy, never the live session key. */
    fun submitSnapshot(request: Request): Boolean {
        if (rawSnapshot == null || !begin(request)) return false
        val key = try { state.key.encoded?.copyOf() } catch (_: Exception) { null }
        if (key == null) return refuse(request, EncryptedBackupExportFailure.EXPORT)
        return start(request, Input("", "", false, key))
    }

    fun submitMigration(request: Request, recoveryPassword: String): Boolean {
        if (migrateSnapshot == null || !begin(request)) return false
        if (!EncryptedExportInput.valid(recoveryPassword, recoveryPassword))
            return refuse(request, EncryptedBackupExportFailure.PASSWORD)
        val key = try { state.key.encoded?.copyOf() } catch (_: Exception) { null }
        if (key == null) return refuse(request, EncryptedBackupExportFailure.EXPORT)
        return start(request, Input(recoveryPassword, "", false, key))
    }

    fun submit(request: Request, password: String, confirmation: String, plainText: Boolean = false): Boolean {
        if (!begin(request)) return false
        if ((plainText && plainSeal == null) || (!plainText && !EncryptedExportInput.valid(password, confirmation)))
            return refuse(request, EncryptedBackupExportFailure.PASSWORD)
        // Common admission reserves preparation BEFORE this native serializer can reenter.
        val document = try { snapshot() } catch (_: Exception) {
            return refuse(request, EncryptedBackupExportFailure.EXPORT)
        }
        return start(request, Input(if (plainText) "" else password, document, plainText))
    }

    private fun start(request: Request, input: Input): Boolean {
        if (!request.flow.prepared(authority(request))) { input.close(); return false }
        val task = Work(input, request.generation)
        work = task; changed()
        if (work !== task || closed || state.isLocked) { task.cancel(); return false }
        try {
            worker.execute {
                if (state.isLocked) { task.cancel(); return@execute }
                val input = task.take(state.generation, !state.isLocked) ?: return@execute
                var encrypted: ByteArray? = null
                val failure = try {
                    encrypted = if (input.key != null) {
                        val key = javax.crypto.spec.SecretKeySpec(input.key, "AES")
                        try {
                            if (input.password.isEmpty()) requireNotNull(rawSnapshot).invoke(key)
                            else requireNotNull(migrateSnapshot).invoke(input.password, key) { !state.isLocked && task.claimWrite(state.generation, !state.isLocked) }
                        } finally { runCatching { key.destroy() } }
                    } else if (input.plainText) requireNotNull(plainSeal).invoke(input.document) else seal(input.password, input.document)
                    if (state.isLocked || !task.claimWrite(state.generation, !state.isLocked)) return@execute
                    val target = if (input.plainText) File(request.target.parentFile,
                        request.target.name.removeSuffix(".aes").removeSuffix(".json") + ".json") else request.target
                    write(target, encrypted)
                    null
                } catch (_: FileAlreadyExistsException) { Failure.EXISTS }
                catch (_: Exception) { Failure.EXPORT }
                finally { input.close(); encrypted?.fill(0) }
                try { dispatch(Runnable { complete(request, task, failure) }) }
                catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            complete(request, task, Failure.EXPORT)
        }
        return true
    }

    private fun complete(request: Request, task: Work, failure: Failure?) {
        if (work !== task) return
        val accepted = request.flow.complete(authority(request), failure?.let { EncryptedBackupExportFailure.valueOf(it.name) })
        work = null
        if (!accepted) { task.cancel(); return }
        if (request.flow.succeeded) { pending = null; completedFlow = request.flow }
        changed()
    }
}
