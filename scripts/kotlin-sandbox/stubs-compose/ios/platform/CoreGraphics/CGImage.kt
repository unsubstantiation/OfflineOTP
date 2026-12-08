// Compile-only ownership signature, not Apple runtime validation.
package platform.CoreGraphics

import platform.UIKit.StubCGImage

fun CGImageRelease(image: StubCGImage) { error("CoreGraphics stub must not execute") }

// Apple declares both as `size_t CGImageGetWidth(CGImageRef)`. The seam reads them to apply the
// shared image bound before Vision runs, so the compile-only stub has to carry their shape too —
// without them `compile-ui.sh` could not type-check `ui-foundation/src/iosMain` at all, and that
// phase is the only place an iOS-side Kotlin mistake is caught without a macOS runner.
fun CGImageGetWidth(image: StubCGImage): Int = error("CoreGraphics stub must not execute")
fun CGImageGetHeight(image: StubCGImage): Int = error("CoreGraphics stub must not execute")
