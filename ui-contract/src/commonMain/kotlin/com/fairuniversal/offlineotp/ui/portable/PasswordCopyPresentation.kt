package com.fairuniversal.offlineotp.ui.portable

/** Hosts supply equality/count metadata, never secrets. Equal passwords with different labels
 * are one copy action; distinct passwords require an explicit choice on every platform.
 */
enum class PasswordCopyRoute { UNAVAILABLE, COPY_FIRST, CHOOSE }
object PasswordCopyPresentation {
    fun route(choiceCount: Int, allValuesEqual: Boolean): PasswordCopyRoute = when {
        choiceCount <= 0 -> PasswordCopyRoute.UNAVAILABLE
        choiceCount == 1 || allValuesEqual -> PasswordCopyRoute.COPY_FIRST
        else -> PasswordCopyRoute.CHOOSE
    }

    /** Whether the host may copy the single/first value without asking.
     *
     * Swift must not compare against `PasswordCopyRoute.copyFirst`: the entry is exported as a class
     * member whose name begins with `copy`, and Kotlin/Native hands the Objective-C `copy` family a
     * different Swift name — the same rename that cost `copySelectSurface` its selector. The iOS host
     * called `.copyFirst`, so xcodebuild rejected it as *"type 'NSObject' has no member 'copyFirst'"*
     * and the whole lane failed at compilation. Answering the question here keeps the enum out of the
     * Swift surface entirely.
     */
    fun copiesFirstValue(choiceCount: Int, allValuesEqual: Boolean): Boolean =
        route(choiceCount, allValuesEqual) == PasswordCopyRoute.COPY_FIRST
}
