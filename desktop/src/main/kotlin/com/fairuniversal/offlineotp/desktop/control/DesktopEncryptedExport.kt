package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.InputPolicy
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
    class Request internal constructor(internal val target: File) {
        var busy = false
            internal set
        var failure: Failure? = null
            internal set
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
    var saved = false
        private set
    private var work: Work? = null
    private var closed = false

    fun open(target: File) {
        if (closed || state.isLocked || pending?.busy == true) return
        pending = Request(target)
        saved = false
        changed()
    }
    fun dismiss(request: Request) {
        if (pending !== request) return
        work?.cancel(); work = null; pending = null
        changed()
    }
    fun dismissNotice() { saved = false; changed() }
    fun close() { closed = true; work?.cancel(); work = null; pending = null; saved = false }

    /** Copies ciphertext only. The worker owns a revocable key copy, never the live session key. */
    fun submitSnapshot(request: Request): Boolean {
        if (closed || state.isLocked || pending !== request || request.busy || rawSnapshot == null) return false
        val key = try { state.key.encoded?.copyOf() } catch (_: Exception) { null }
        if (key == null) { request.failure = Failure.EXPORT; changed(); return false }
        return start(request, Input("", "", false, key))
    }

    fun submitMigration(request: Request, recoveryPassword: String): Boolean {
        if (closed || state.isLocked || pending !== request || request.busy || migrateSnapshot == null) return false
        if (recoveryPassword.isEmpty() || recoveryPassword.length > InputPolicy.MAX_TEXT_CHARS ||
            com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(recoveryPassword)) {
            request.failure = Failure.PASSWORD; changed(); return false
        }
        val key = try { state.key.encoded?.copyOf() } catch (_: Exception) { null }
        if (key == null) { request.failure = Failure.EXPORT; changed(); return false }
        return start(request, Input(recoveryPassword, "", false, key))
    }

    fun submit(request: Request, password: String, confirmation: String, plainText: Boolean = false): Boolean {
        if (closed || state.isLocked || pending !== request || request.busy) return false
        if ((plainText && plainSeal == null) || (!plainText && (password.isEmpty() || password.length > InputPolicy.MAX_TEXT_CHARS || password != confirmation ||
                com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(password) ||
                com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(confirmation)))) {
            request.failure = Failure.PASSWORD; changed(); return false
        }
        // Serialization is on the UI thread so the worker never borrows mutable live entries/keys.
        val document = try { snapshot() } catch (_: Exception) {
            request.failure = Failure.EXPORT; changed(); return false
        }
        return start(request, Input(if (plainText) "" else password, document, plainText))
    }

    private fun start(request: Request, input: Input): Boolean {
        val task = Work(input, state.generation)
        work = task; request.busy = true; request.failure = null; changed()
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
        if (closed || state.isLocked || pending !== request || work !== task) return
        work = null; request.busy = false; request.failure = failure
        if (failure == null) { pending = null; saved = true }
        changed()
    }
}
