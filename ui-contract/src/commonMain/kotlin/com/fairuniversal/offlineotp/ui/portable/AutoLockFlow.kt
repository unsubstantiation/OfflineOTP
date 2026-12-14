package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.ui.vault.AutoLockOptions

/** Native storage, monotonic-session admission and timer activation only. */
interface AutoLockPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun persist(seconds: Int, relockOnBackground: Boolean): Boolean
    /** Called only after persistence succeeds and the old deadline is checked again. */
    fun activate(seconds: Int, relockOnBackground: Boolean): Boolean
}

/** Shared persist-before-activate execution for native flows and the portable controller route. */
object AutoLockSubmission {
    fun submit(controller: PortableVaultController, currentRelock: Boolean, port: AutoLockPort): PortableSubmitCompletion {
        val request = controller.beginAutoLock(currentRelock, port.generation(), port.authorized())
            ?: return PortableSubmitCompletion(false, false, controller.submitError)
        val persisted = try { port.persist(request.seconds.toInt(), request.relockOnBackground) }
            catch (_: Exception) { false }
        // A slow failed write must check expiry too. Never reset a deadline to revive an expired session.
        val live = port.authorized() && request.generation == port.generation() && controller.ownsSubmission(request)
        val activated = if (persisted && live) {
            try { port.activate(request.seconds.toInt(), request.relockOnBackground) } catch (_: Exception) { false }
        } else false
        return controller.completeAutoLock(request, if (activated) "saved" else "failed",
            port.generation(), port.authorized())
    }
}

/** Dialog-owned draft, offered-choice validation, retry and single-use completion. */
class AutoLockFlow(
    private val port: AutoLockPort,
    val currentSeconds: Int,
    val relockOnBackground: Boolean,
    surfaceStrings: VaultSurfaceStrings = VaultHostWording.surface,
    private val controllerStrings: VaultControllerStrings = VaultHostWording.controller
) {
    private val generation = port.generation()
    private val controller = PortableVaultController().also {
        it.surfaceStrings = surfaceStrings
        it.strings = controllerStrings
        it.open("autoLock", generation, false)
    }
    private var closed = false
    private var selectionError = ""
    val state: PortableSurfaceState get() = controller.autoLockSurface(currentSeconds.toLong(), relockOnBackground).let {
        if (selectionError.isEmpty()) it else it.copy(message = selectionError)
    }
    val failed: Boolean get() = !closed && state.message.isNotEmpty()

    fun submit(seconds: Int, background: Boolean): Boolean {
        if (!port.authorized() || closed || port.generation() != generation || controller.submitting) return false
        if (seconds < 0 || seconds !in AutoLockOptions.including(currentSeconds)) {
            selectionError = controllerStrings.autoLockDelayUnsupported
            return false
        }
        selectionError = ""
        controller.change("seconds", seconds.toString(), port.authorized(), false)
        controller.change("relockOnBackground", background.toString(), port.authorized(), false)
        val result = AutoLockSubmission.submit(controller, relockOnBackground, port)
        if (result.closeSurface) closed = true
        return result.closeSurface
    }

    fun close() { closed = true; controller.close() }
}
