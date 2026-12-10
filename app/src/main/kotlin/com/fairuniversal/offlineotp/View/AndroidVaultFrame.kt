package com.fairuniversal.offlineotp.View

import com.fairuniversal.offlineotp.ui.vault.VaultUiState

/** Existing Android card capabilities, independent of gestures and row positions. */
enum class AndroidCardCommand {
    PRIVACY, COPY, COPY_ACCOUNT, COPY_PASSWORD, EDIT, TOGGLE_REVEAL, REVEAL_TOKEN, NEXT_COUNTER,
    EDIT_COUNTER, ENTER_PIN, DELETE, SINGLE_TAP, DOUBLE_TAP, MOVE_UP, MOVE_DOWN, EMAIL_DETAILS
}

/**
 * Shared display state plus commands bound to the identities and generation that produced it.
 * [perform] reports whether a command was dispatched, not whether a later dialog/save succeeded.
 * Hosts must discard frames on lock; immutable strings already issued cannot be zeroized here.
 */
class AndroidVaultFrame internal constructor(
    val state: VaultUiState,
    private val dispatch: (Long, AndroidCardCommand) -> Boolean
) {
    fun perform(id: Long, command: AndroidCardCommand): Boolean =
        dispatch(id, command)

    override fun toString(): String = "AndroidVaultFrame(redacted)"
}
