package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared auto-lock timeout dialog.
 *
 * [selectedOption] is a formatter, not a prefix glued onto a label. The old code wrote
 * `if (seconds == selected) "Selected: $label" else label`, which put the marker first and the colon in the
 * middle in English; a language may mark the current choice after the label, with a different word, or with no
 * colon at all. The option labels themselves come from `AutoLockOptions.label` and are still English — see the
 * note below.
 *
 * [relockOnBackground] is the *shared* default wording for the checkbox. Each host overrides it with its own
 * phrase ("backgrounded or minimized" on Android, "window is minimized" on desktop, "enters background" on
 * iOS) because the affordance differs, so the dialog takes an optional override and falls back to this value.
 *
 * Not here: `AutoLockOptions.label` builds "Disabled", "1 minute", "30 seconds" by hand in `:ui-contract`,
 * including a hand-written plural. Those labels are rows in this dialog, so a translated dialog still shows
 * English durations until that function moves behind a value of its own.
 */
data class AutoLockStrings(
    val title: String = "Auto-lock timeout",
    val note: String = "Lock after inactivity. Disabled keeps the vault open until you lock or close it.",
    val selectedOption: (String) -> String = { label -> "Selected: $label" },
    val relockOnBackground: String = "Lock immediately when app is backgrounded or minimized",
    val saveFailed: String = "Could not save the setting. The previous timeout is still active.",
    val save: String = "Save",
    val cancel: String = "Cancel"
)
