package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.ExportFileNames

/** Native transfer result only; common submission decides routing and completion. */
class PreferencesTransferResult(val outcome: String, val importedCount: Long = 0)
interface PreferencesTransferPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun hasImportData(): Boolean
    fun exportPreferences(): PreferencesTransferResult
    fun importPreferences(): PreferencesTransferResult
}

/** Portable/iOS transfer executor. No Data, passwords, platform pickers or codecs enter this owner. */
object PreferencesTransferSubmission {
    /** The save-sheet name comes from the one table, never a constant beside it. */
    fun exportFilename(): String = ExportFileNames.PREFERENCES
    // UI-executor confined; admission must precede even native capability callbacks.
    private val executing = mutableSetOf<PortableVaultController>()
    fun submit(controller: PortableVaultController, port: PreferencesTransferPort): PortablePreferenceCompletion {
        if (!executing.add(controller)) return PortablePreferenceCompletion(false, false, "", false, false, false)
        try { return execute(controller, port) } finally { executing.remove(controller) }
    }
    private fun execute(controller: PortableVaultController, port: PreferencesTransferPort): PortablePreferenceCompletion {
        if (controller.navigation.key !in setOf("prefsExportConfirm", "prefsConfirm"))
            return PortablePreferenceCompletion(false, false, "", false, false, false)
        val request = try {
            controller.beginPreferences(port.generation(), port.authorized(), port.hasImportData())
        } catch (_: Exception) { null }
            ?: return PortablePreferenceCompletion(false, false, controller.submitError, false, false, false)
        val admitted = try {
            val authorized = port.authorized()
            val generation = port.generation()
            authorized && request.generation == generation && controller.ownsSubmission(request)
        } catch (_: Exception) { false }
        if (!admitted) return controller.completePreferences(request, "failed", 0, request.generation, false)
        val result = try {
            when (request.operation) {
                "prefsExportConfirm" -> port.exportPreferences()
                "prefsConfirm" -> port.importPreferences()
                else -> PreferencesTransferResult("failed")
            }
        } catch (_: Exception) { PreferencesTransferResult("failed") }
        val authorized = try { port.authorized() } catch (_: Exception) { false }
        val generation = try { port.generation() } catch (_: Exception) { -1L }
        val live = authorized && request.generation == generation && controller.ownsSubmission(request)
        return controller.completePreferences(request, result.outcome, result.importedCount, generation, live)
    }
}
