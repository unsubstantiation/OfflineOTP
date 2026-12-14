package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.portable.AutoLockFlow
import com.fairuniversal.offlineotp.ui.portable.AutoLockPort

/** Desktop slot/storage/timer adapter. Validation, retry and completion belong to AutoLockFlow. */
class DesktopAutoLockSettings(
    private val state: DesktopVaultState,
    private val read: () -> Int,
    private val writeSelection: (Int, Boolean) -> Boolean,
    private val readRelockOnBackground: () -> Boolean = { false }
) {
    class Request internal constructor(val currentSeconds: Int, val relockOnBackground: Boolean, internal val generation: Long) {
        internal var flow: AutoLockFlow? = null
        val failed: Boolean get() = flow?.failed == true
    }
    var pending: Request? = null
        private set
    private var closed = false

    fun open() {
        if (closed || state.isLocked) return
        pending?.flow?.close()
        pending = Request(read(), readRelockOnBackground(), state.generation)
    }
    fun dismiss(request: Request) {
        request.flow?.close()
        if (pending === request) pending = null
    }
    fun close() { closed = true; pending?.flow?.close(); pending = null }

    fun submit(request: Request, seconds: Int, lifetime: DesktopSessionLifetime): Boolean =
        submit(request, seconds, request.relockOnBackground, lifetime)

    fun submit(request: Request, seconds: Int, relockOnBackground: Boolean, lifetime: DesktopSessionLifetime): Boolean {
        val flow = flow(request, lifetime) ?: return false
        val saved = flow.submit(seconds, relockOnBackground)
        if (saved && pending === request) pending = null
        return saved
    }

    fun flow(request: Request, lifetime: DesktopSessionLifetime): AutoLockFlow? {
        if (!valid(request)) return null
        return request.flow ?: AutoLockFlow(object : AutoLockPort {
            private val generation = request.generation
            override fun generation() = state.generation
            override fun authorized(): Boolean = lifetime.checkActive() && valid(request) && state.generation == generation
            override fun persist(seconds: Int, relockOnBackground: Boolean): Boolean =
                authorized() && writeSelection(seconds, relockOnBackground)
            override fun activate(seconds: Int, relockOnBackground: Boolean): Boolean =
                authorized() && lifetime.changeTimeout(seconds) && valid(request)
        }, request.currentSeconds, request.relockOnBackground).also { request.flow = it }
    }

    private fun valid(request: Request) = !closed && !state.isLocked && pending === request

    companion object { val OPTIONS = com.fairuniversal.offlineotp.ui.vault.AutoLockOptions.seconds }
}
