package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.ui.portable.RestorePreviewFlow
import com.fairuniversal.offlineotp.ui.portable.RestorePreviewAuthority
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import java.io.File
import java.util.concurrent.Executor

/** Detached worker decoding; explicit UI-thread confirmation transfers ownership to the coordinator. */
class DesktopEncryptedRestore(
    private val state: DesktopVaultState,
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val changed: () -> Unit,
    /** Must consume all imported entries on both success and failure. */
    private val install: (ArrayList<Entry>, Boolean) -> Int,
    private val decode: (File, String) -> ArrayList<Entry> = ::readBackup,
    private val decodeSelected: (File, String, String) -> ArrayList<Entry> = ::readSelectedBackup
) {
    class Request internal constructor(internal val source: File, internal val authorityKey: javax.crypto.SecretKey,
                                       internal val generation: Long) {
        internal val flow = RestorePreviewFlow(generation)
        val busy: Boolean get() = flow.busy
        val failed: Boolean get() = flow.failed
        internal var entries: ArrayList<Entry>? = null
        val count: Int? get() = flow.count
    }
    /** One decryption: the shared handoff owns the password handoff and the entries it offered. */
    private class Work(password: String) {
        val handoff = OperationHandoff<String, ArrayList<Entry>>(
            password, JvmOperationLock(), wipe = {},
            discard = { entries -> entries.forEach { it.destroy() }; entries.clear() })
        fun takePassword(): String? = handoff.take()
        fun offer(entries: ArrayList<Entry>): Boolean = handoff.offer(entries)
        fun take(): ArrayList<Entry>? = handoff.takeResult()
        fun cancel() { handoff.cancel() }
    }
    var pending: Request? = null
        private set
    var restoredCount: Int? = null
        private set
    private var resultIdentity: Any = Any()
    val noticeIdentity: Any? get() = if (restoredCount == null) null else resultIdentity
    private var closed = false
    private var work: Work? = null

    fun open(source: File) {
        if (closed || state.isLocked || pending != null) return
        restoredCount = null; pending = Request(source, state.key, state.generation); changed()
    }
    fun dismiss(request: Request) {
        if (pending !== request) return
        work?.cancel(); work = null
        request.flow.close()
        request.entries?.let(::destroy); request.entries = null
        pending = null; changed()
    }
    /** Reject acknowledgements captured by an older result, even if its count was identical. */
    fun dismissNotice(expectedIdentity: Any? = noticeIdentity): Boolean {
        if (closed || state.isLocked || expectedIdentity == null || expectedIdentity !== noticeIdentity) return false
        restoredCount = null; changed(); return true
    }
    fun close() {
        closed = true; work?.cancel(); work = null
        pending?.flow?.close()
        pending?.entries?.let(::destroy); pending?.entries = null
        pending = null; restoredCount = null
    }
    fun submit(request: Request, password: String, active: () -> Boolean): Boolean = submitInternal(request, password, null, active)
    fun submitSelected(request: Request, password: String, format: String, active: () -> Boolean): Boolean =
        submitInternal(request, password, format, active)
    private fun submitInternal(request: Request, password: String, format: String?, active: () -> Boolean): Boolean {
        val authority = authority(request, active)
        val ticket = request.flow.beginRead(authority, password, format)
        if (ticket == 0L) {
            if (valid(request) && request.failed) changed()
            return false
        }
        val task = Work(password)
        work = task; changed()
        try {
            worker.execute {
                if (state.isLocked || state.generation != request.generation) { task.cancel(); return@execute }
                val text = task.takePassword() ?: return@execute
                val entries = try { if (format == null) decode(request.source, text) else decodeSelected(request.source, text, format) } catch (_: Exception) { null }
                if (entries != null && !task.offer(entries)) return@execute
                if (state.isLocked || state.generation != request.generation) { task.cancel(); return@execute }
                try { dispatch(Runnable {
                    if (!valid(request) || work !== task) { task.cancel(); return@Runnable }
                    work = null
                    val decoded = task.take()
                    if (decoded != null && request.flow.decoded(ticket, authority, decoded.size,
                            decoded.toHashSet().size == decoded.size)) request.entries = decoded
                    else {
                        decoded?.let(::destroy)
                        if (decoded == null) request.flow.readFailed(ticket, authority)
                    }
                    changed()
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (work === task) {
                work = null
                request.flow.readFailed(ticket, authority)
                if (valid(request)) changed()
            }
        }
        return true
    }
    /** The final confirmation deliberately uses the current vault, never a stale pre-decode snapshot. */
    fun confirm(request: Request, replace: Boolean, active: () -> Boolean): Boolean {
        if (!valid(request)) {
            if (pending === request) dismiss(request)
            return false
        }
        if (request.busy) return false
        val entries = request.entries ?: return false
        val authority = authority(request, active)
        if (!request.flow.beginInstall(authority, replace, entries.size)) return false
        request.entries = null
        val count = try { install(entries, request.flow.replace) } catch (_: Exception) { null }
        val accepted = request.flow.complete(authority, count != null)
        if (accepted && count != null) {
            restoredCount = count; resultIdentity = Any()
            if (pending === request) pending = null
        }
        if (valid(request) || pending == null) changed()
        return accepted && count != null
    }

    private fun authority(request: Request, active: () -> Boolean) = object : RestorePreviewAuthority {
        override fun generation() = state.generation
        override fun authorized() = valid(request) && active() && valid(request)
    }

    private fun valid(request: Request) = !closed && !state.isLocked && pending === request && state.generation == request.generation && state.key === request.authorityKey

    companion object {
        private fun destroy(entries: ArrayList<Entry>) { entries.forEach { it.destroy() }; entries.clear() }
        private fun readSelectedBackup(source: File, password: String, format: String): ArrayList<Entry> {
            val bytes = source.inputStream().use { BoundedInputReader.read(it, BoundedInputReader.MAX_DOCUMENT_BYTES) }
            val imported = try { VaultJson.stringToEntries(EncryptedBackupCodec.openSelected(password, bytes, format)) }
                finally { bytes.fill(0) }
            try { require(imported.toHashSet().size == imported.size); return imported }
            catch (error: Exception) { destroy(imported); throw error }
        }
        private fun readBackup(source: File, password: String): ArrayList<Entry> {
            val bytes = source.inputStream().use { BoundedInputReader.read(it, BoundedInputReader.MAX_DOCUMENT_BYTES) }
            val imported = try { VaultJson.stringToEntries(EncryptedBackupCodec.open(password, bytes)) }
                finally { bytes.fill(0) }
            try {
                require(imported.isNotEmpty() && imported.toHashSet().size == imported.size)
                return imported
            } catch (error: Exception) { destroy(imported); throw error }
        }
    }
}
