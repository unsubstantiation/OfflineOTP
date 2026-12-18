package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.host.ComposeDialogHostStack

/**
 * Back closes the dialog covering this screen before the Activity does anything else.
 *
 * The shared dialog frame draws its chrome inside this window, so the back button no longer stops at
 * a Material dialog window on its way here. Every Activity that shows those dialogs asks this first
 * and returns while it was true; when nothing is covering the screen the Activity keeps the back
 * behaviour it already had.
 *
 * This belongs to the host rather than to `:ui` on purpose: the composable layer keeps no
 * `androidx.activity` dependency, and the Activities already own their back handling.
 */
internal fun dismissComposeDialogOnBack(): Boolean = ComposeDialogHostStack.dismissTop()
