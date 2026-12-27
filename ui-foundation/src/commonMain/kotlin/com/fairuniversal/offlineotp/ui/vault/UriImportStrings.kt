package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared OTP-URI import prompt.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages sit beside the dialog with the English text as the default, and a host that has translations
 * resolves them (Android: `AndroidUriImportStrings.of(context)`).
 *
 * Two pairs are separate fields rather than one template. [cameraBusy] and [readingImage] say what the
 * dialog is waiting for, and collapsing them would lose that distinction. [allowAdditional] and
 * [excludeAdditional] are the two states of one toggle, and a translator may need different grammar for
 * the allowed and the excluded branch; [cameraFailed], [imageFailed], [regionCaptureFailed] and
 * [regionScanFailed] are different failures (a camera with its own setup, an image file, a desktop
 * session that refuses screen capture, and a selection that held no code) and stay apart for the
 * same reason.
 */
data class UriImportStrings(
    val title: String = "Add OTP entry",
    val note: String = "Scan a QR code with your camera, or choose a screenshot or saved image. The QR code determines the entry type. You can also paste an otpauth:// link.",

    val scanCamera: String = "Scan QR code…",
    val scanRegion: String = "Capture QR screen region…",
    val chooseImage: String = "Choose QR image…",
    val cameraBusy: String = "Capturing one camera frame… Close to cancel.",
    val readingImage: String = "Reading QR image…",

    val imageReadyNote: String = "A QR payload is ready (hidden). Choose Import to validate and save it.",
    val discardImage: String = "Discard image payload",

    val cameraFailed: String = "Could not capture a QR code. Check the camera device, FFmpeg installation and camera permissions, position the QR code, then retry. Image/URI import remains available.",
    val imageFailed: String = "Could not read a supported QR image. Check the image and its size.",

    val regionCaptureFailed: String = "Could not capture the screen region. Screen capture may be unavailable in this desktop session. Use the image or the pasted link instead.",
    val regionScanFailed: String = "No QR code was found in the selected screen region. Retry with a tighter rectangle drawn around the QR code.",

    val uriField: String = "Or paste an otpauth:// link",
    val allowAdditional: String = "Additional accounts from repeated issuers: allowed",
    val excludeAdditional: String = "Additional accounts from repeated issuers: excluded",
    val collectingNote: String = "Issuer policy is fixed for this batch. Cancel discards all buffered parts.",

    val importAction: String = "Import",
    val closeCancelBatch: String = "Close / cancel batch"
)
