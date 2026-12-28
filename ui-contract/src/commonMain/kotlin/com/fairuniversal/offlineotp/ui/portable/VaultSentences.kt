package com.fairuniversal.offlineotp.ui.portable

/**
 * The shipped English, for a host that has no resource mapping to resolve a catalogue through.
 *
 * Each catalogue is a `data class` so a host *can* build a translated instance, and Android does
 * exactly that where it has string resources (`AndroidBackupDialogStrings`, `VaultStrings`, the
 * resources behind `BiometricWording`). Callers without a localized face still read them here rather than retyping them. The iOS vault
 * host now resolves available catalogue entries through [VaultWordingResolver]; many untranslated
 * fields and other iOS surfaces still use these English defaults.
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

    /**
     * What a refused unlock says: the failure kinds and the quick unlock's five sentences.
     *
     * The phones carried the quick-unlock sentences as their own constants and the desktop had none
     * at all, so a refused Hello prompt told a desktop user to check a FIDO PIN. The five are here
     * now, and each phone's translated `R.string` face stays a face of the same sentence.
     */
    val failure: VaultFailureStrings = VaultFailureStrings()

    fun controllerStrings(): VaultControllerStrings = controller

    fun preferenceStrings(): VaultPreferenceStrings = preferences

    fun exportStrings(): VaultExportStrings = export

    fun hardwareStrings(): VaultHardwareStrings = hardware

    fun failureStrings(): VaultFailureStrings = failure
}
