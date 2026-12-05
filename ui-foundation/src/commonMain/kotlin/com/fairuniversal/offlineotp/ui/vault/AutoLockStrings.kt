package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared auto-lock timeout dialog.
 *
 * [selectedOption] is a formatter, not a prefix glued onto a label. The old code wrote
 * `if (seconds == selected) "Selected: $label" else label`, which put the marker first and the colon in the
 * middle in English; a language may mark the current choice after the label, with a different word, or with no
 * colon at all. [durationLabel] is where the option rows get their words, and it is a formatter for the same
 * reason: a row is a count, and a language owns both the unit word and its plural. Which unit a timeout is said
 * in stays shared — zero means disabled, whole minutes are said in minutes — but the sentences are the
 * language's.
 *
 * [relockOnBackground] is the *shared* default wording for the checkbox. Each host overrides it with its own
 * phrase ("backgrounded or minimized" on Android, "window is minimized" on desktop, "enters background" on
 * iOS) because the affordance differs, so the dialog takes an optional override and falls back to this value.
 *
 * The default delegates to `AutoLockOptions.label`, so the English wording exists once rather than twice: the
 * contract answers it, this value is the seam a host replaces, and the dialog only ever reads the seam.
 */
data class AutoLockStrings(
    val title: String = "Auto-lock timeout",
    val note: String = "Lock after inactivity. Disabled keeps the vault open until you lock or close it.",
    val selectedOption: (String) -> String = { label -> "Selected: $label" },
    val durationLabel: (Int) -> String = AutoLockOptions::label,
    val relockOnBackground: String = "Lock immediately when app is backgrounded or minimized",
    val saveFailed: String = "Could not save the setting. The previous timeout is still active.",
    val save: String = "Save",
    val cancel: String = "Cancel"
)
