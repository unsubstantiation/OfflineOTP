package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared one-frame camera QR capture prompt.
 *
 * Desktop renders the one-frame device prompt. Live mobile scanner controls reuse only [cancel],
 * explicitly supplied by the Android host from its localized button resource. Device-prompt
 * fields are not drawn by the Android live preview; this value does not imply FFmpeg on mobile.
 *
 * [requirements] stays one message even though it names three platforms. It is a single sentence with a
 * single remedy ("image/URI import remains available"), and splitting it by platform would leave a host
 * with a fragment it cannot render.
 */
data class CameraCaptureStrings(
    val title: String = "Capture camera QR",
    val note: String = "Capture one frame, then review the hidden QR payload before importing. No image is saved. Position the QR code before capture; this adapter has no live preview.",
    val requirements: String = "Requires locally installed FFmpeg with camera support and camera permission. Linux: /dev/video0; macOS: numeric camera index; Windows: exact DirectShow camera name. Image/URI import remains available if capture is unsupported.",
    val deviceField: String = "Camera device",
    val captureAction: String = "Capture one frame",
    val cancel: String = "Cancel"
)
