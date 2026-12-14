package com.fairuniversal.offlineotp.ui.portable

/** Native atomic preference storage and monotonic session/window authority only. */
interface AppearancePort {
    fun generation(): Long
    fun authorized(): Boolean
    fun persist(values: Map<String, String>): Boolean
}

/** One save executor for portable/iOS and capability-backed desktop appearance forms. */
object AppearanceSubmission {
    fun submit(controller: PortableVaultController, port: AppearancePort): PortablePreferenceCompletion {
        val request = controller.beginPreferences(port.generation(), port.authorized(), false)
            ?: return PortablePreferenceCompletion(false, false, controller.submitError, false, false, false)
        // Authorization callbacks may synchronously replace or close the form. Recheck ownership
        // immediately before dispatch; the native port must still guard the actual atomic write.
        val admitted = port.authorized() && request.generation == port.generation() && controller.ownsSubmission(request)
        val saved = if (admitted && request.operation == "appearance") {
            try { port.persist(request.values) } catch (_: Exception) { false }
        } else false
        val live = port.authorized() && request.generation == port.generation() && controller.ownsSubmission(request)
        return controller.completePreferences(request, if (saved) "saved" else "failed", 0, port.generation(), live)
    }
}

/** The portable appearance pair: common normalization, validation, draft and save completion. */
class AppearanceFlow(
    private val port: AppearancePort,
    val currentTheme: String,
    val currentBlackInAuto: Boolean,
    controllerStrings: VaultControllerStrings = VaultHostWording.controller
) {
    private val generation = port.generation()
    private val controller = PortableVaultController().also {
        it.strings = controllerStrings
        it.open("appearance", generation, false)
    }
    private var closed = false
    var submitting: Boolean = false
        private set
    var theme: String = currentTheme
        private set
    var blackInAuto: Boolean = currentBlackInAuto
        private set
    val error: String get() = controller.submitError

    fun submit(theme: String, blackInAuto: Boolean): Boolean {
        if (closed || submitting || !port.authorized() || closed || port.generation() != generation) return false
        this.theme = theme
        this.blackInAuto = blackInAuto && theme.trim().lowercase() == "system"
        controller.change("theme", theme, true, false)
        controller.change("blackInAuto", this.blackInAuto.toString(), true, false)
        submitting = true
        val completion = AppearanceSubmission.submit(controller, port)
        submitting = false
        if (completion.closeSurface) {
            val values = VaultPreferenceSurfaces().appearanceChanges(mapOf("theme" to theme, "blackInAuto" to this.blackInAuto.toString()))!!
            this.theme = values.getValue("theme")
            this.blackInAuto = values.getValue("blackInAuto") == "true"
            closed = true
        }
        return completion.closeSurface
    }

    fun close() { closed = true; controller.close() }
}
