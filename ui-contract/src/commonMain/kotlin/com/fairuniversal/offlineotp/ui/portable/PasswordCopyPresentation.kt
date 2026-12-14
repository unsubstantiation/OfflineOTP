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
}
