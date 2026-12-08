package com.fairuniversal.offlineotp.ui.portable

/**
 * The shipped English, for a host that has no resource mapping to resolve a catalogue through.
 *
 * Each catalogue is a `data class` so a host *can* build a translated instance, and Android does
 * exactly that where it has string resources (`AndroidBackupDialogStrings`, `VaultStrings`, the
 * resources behind `BiometricWording`). The desktop and the iPhone have no translations at all —
 * there is no `Localizable.strings` in `ios/App` — and they spelled the sentences out instead:
 * eight in `ComposeMain.kt`, one in `DesktopEntryActions.kt`, fifteen across four Swift files. Those
 * literals were byte-identical to a value here, so the third-pass audit counted them as the same
 * statement made twice (finding 2). This object is the answer for a host in that position: read the
 * value, do not retype it.
 *
 * It states nothing new. Every member is one of the five catalogues above, and
 * `scripts/tests/test_vault_sentences.py` checks that the references a host writes resolve to real
 * members of the real catalogue — the compile the three hosts cannot get locally, done as a text
 * guard instead.
 *
 * The functions exist beside the properties for one reason: the Apple host reads this through the
 * framework, where a method on the shared instance is unambiguous (the same reason
 * `OtpTiming.periodSeconds` is a function). Kotlin reads the properties; Swift reads the functions.
 *
 * [export] and [hardware] are mutable by design — a host assigns `preferencesSection` and its own
 * hardware copy — and this hands out the one instance, so a host that customizes one builds its own
 * (`VaultExportStrings()`); reading a default is what this object is for.
 */
object VaultSentences {

    /** What a vault operation says — failures, refusals and the two "already done" lines. */
    val controller: VaultControllerStrings = VaultControllerStrings()

    /** What an entry operation says: the copy pickers, the exports, the counter prompt. */
    val operations: VaultOperationStrings = VaultOperationStrings()

    /** What the settings screens say: search fields, build version, the "don't show again" label. */
    val preferences: VaultPreferenceStrings = VaultPreferenceStrings()

    /** What the export surfaces say. */
    val export: VaultExportStrings = VaultExportStrings()

    /** What the hardware surfaces say. */
    val hardware: VaultHardwareStrings = VaultHardwareStrings()

    fun controllerStrings(): VaultControllerStrings = controller

    fun operationStrings(): VaultOperationStrings = operations

    fun preferenceStrings(): VaultPreferenceStrings = preferences

    fun exportStrings(): VaultExportStrings = export

    fun hardwareStrings(): VaultHardwareStrings = hardware
}
