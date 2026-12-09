@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import platform.UIKit.UIViewController

interface ScannerControlActions { fun cancel() }

/**
 * App-owned camera action; the camera/permissions/guidance remain VisionKit-owned.
 *
 * The action's word is a value like every other word in the shared layer: it used to be an English
 * literal in this file, which is a word a build cannot translate and no guard could notice.
 * [CameraCaptureStrings] already names it, so a host that translates passes its own.
 */
class ScannerControlsPresentation(
    private val strings: CameraCaptureStrings
) {
    /**
     * The no-argument initializer the app calls.
     *
     * It is a real constructor rather than a defaulted parameter because Kotlin/Native does not export
     * Kotlin's default arguments: a `strings = CameraCaptureStrings()` default leaves Swift with only
     * `init(strings:)`, and `ScannerControlsPresentation()` there fails to compile with "'init()' is
     * unavailable" — which is exactly how the iOS build died, at a call site no gate could compile.
     */
    constructor() : this(CameraCaptureStrings())

    private var active = true
    fun close() { active = false }
    fun viewController(actions: ScannerControlActions): UIViewController = ComposeUIViewController {
        ForestTheme {
            // The camera surface underneath is the platform's, so this row is the only chrome the
            // app draws over it: one action, at the same 8 dp inset every overlay bar uses.
            Row(Modifier.padding(ScannerOverlayMetrics.INSET_DP.dp)) {
                ForestTextAction(strings.cancel, onClick = { if (active) { active = false; actions.cancel() } })
            }
        }
    }
}

/** Chrome the app draws over a platform camera surface. */
private object ScannerOverlayMetrics {
    /** Around an overlay bar. */
    const val INSET_DP = 8
}
