package androidx.compose.ui.graphics.painter
// Compile-only subset; no resources are loaded or rendered.
open class Painter

class BitmapPainter(val image: androidx.compose.ui.graphics.ImageBitmap) : Painter()
