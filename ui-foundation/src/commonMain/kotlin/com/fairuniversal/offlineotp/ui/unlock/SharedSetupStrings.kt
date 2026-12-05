package com.fairuniversal.offlineotp.ui.unlock

/**
 * The step counter of the first-run wizard.
 *
 * `"${step + 1} / $count"` was built in Kotlin, which fixed the separator and the order of the two numbers in
 * English. [stepCounter] takes them as arguments — already one-based, because whether the wizard counts from zero
 * is a property of the wizard, not of the language — and fills `%1$d` and `%2$d`.
 *
 * The Back and Next labels are not here: the host supplies them, because the wizard's last step means "Finish" on
 * some platforms and "Next" on others.
 */
data class SharedSetupStrings(
    val stepCounter: (Int, Int) -> String = { step, count -> "$step / $count" }
)
