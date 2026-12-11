package com.fairuniversal.offlineotp.ui.vault

/**
 * Confirm rule shared by every secret-bearing shared form: the caller receives a snapshot of
 * [current], the live draft is replaced with its wiped state, and only then does [submit] run.
 *
 * Centralised so a new form cannot reorder the wipe behind the submit, or forget it — the two
 * steps always happen together, in this order.
 */
inline fun <T> secretFormSubmit(
    current: T,
    wipe: (T) -> T,
    update: (T) -> Unit,
    submit: (T) -> Unit
) {
    val submitted = current
    update(wipe(current))
    submit(submitted)
}
