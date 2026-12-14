package com.fairuniversal.offlineotp.ui.portable

/** Storage/session capabilities only. Implementations must verify live authority at the write boundary. */
interface SearchFieldsPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun save(selection: List<String>): Boolean
}

/**
 * Search-field editing has one operation owner, including validation, failure retention and completion.
 * Native windows only attach/detach the common renderer and implement [SearchFieldsPort]. The same
 * PortableVaultController operation is used by the portable vault host.
 */
class SearchFieldsFlow(
    private val port: SearchFieldsPort,
    selected: List<String>,
    surfaceStrings: VaultSurfaceStrings = VaultHostWording.surface,
    controllerStrings: VaultControllerStrings = VaultHostWording.controller
) {
    private val initial = selected.toList()
    private val controller = PortableVaultController().also {
        it.surfaceStrings = surfaceStrings
        it.strings = controllerStrings
        it.open("searchIncludes", port.generation(), false)
    }
    private var closed = false
    val state: PortableSurfaceState get() = controller.searchSurface(initial)

    val initialSelected: Set<Int> get() {
        val choices = state.sections.flatMap { it.rows }.filter { it.key.startsWith("choice:") }
        return choices.indices.filter { choices[it].checked }.toSet()
    }

    fun confirmSelection(selected: Set<Int>): Boolean {
        if (closed) return false
        val choices = state.sections.flatMap { it.rows }.filter { it.key.startsWith("choice:") }
        if (!selected.all { it in choices.indices }) return false
        change("selectedIndices", selected.sorted().joinToString(",") { choices[it].key.removePrefix("choice:") })
        return confirm()
    }

    fun change(key: String, value: String) {
        if (!closed) controller.change(key, value, port.authorized(), false)
    }

    /** True means successfully persisted. Failed/stale/duplicate submits cannot close as successes. */
    fun confirm(): Boolean {
        if (closed) return false
        val request = controller.beginPreferences(port.generation(), port.authorized(), false) ?: return false
        val saved = try { port.save(request.selection) } catch (_: Exception) { false }
        val result = controller.completePreferences(request, if (saved) "saved" else "failed", 0,
            port.generation(), port.authorized())
        if (result.closeSurface) closed = true
        return result.closeSurface
    }

    /** Revoke this operation even when the platform detaches it without a UI dismissal callback. */
    fun close() {
        closed = true
        controller.close()
    }
}
