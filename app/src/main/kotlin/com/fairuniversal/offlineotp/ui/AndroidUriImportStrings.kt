package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.UriImportStrings

/**
 * The Android face of the shared OTP-URI import prompt.
 *
 * `UriImportComposeView` opens `UriImportDialog` from the vault's add menu, so all nineteen messages are
 * translated: `compose_uri_import_*` in `values/strings_compose.xml`. The desktop-only region action
 * uses the same resource fallback without enabling a mobile callback. Two pairs are deliberately separate
 * fields rather than one templated sentence — the allowed/excluded states of the issuer toggle, and the
 * camera, image and screen-region failure messages — because each has its own grammar and its own remedy.
 *
 * Parity is checked by `scripts/tests/test_uri_import_strings.py`.
 */
object AndroidUriImportStrings {
    fun of(context: Context): UriImportStrings {
        val res = context.resources
        return UriImportStrings(
            title = res.getString(R.string.compose_uri_import_title),
            note = res.getString(R.string.compose_uri_import_note),
            scanCamera = res.getString(R.string.compose_uri_import_scan_camera),
            scanRegion = res.getString(R.string.compose_uri_import_scan_region),
            chooseImage = res.getString(R.string.compose_uri_import_choose_image),
            cameraBusy = res.getString(R.string.compose_uri_import_camera_busy),
            readingImage = res.getString(R.string.compose_uri_import_reading_image),
            imageReadyNote = res.getString(R.string.compose_uri_import_image_ready),
            discardImage = res.getString(R.string.compose_uri_import_discard_image),
            cameraFailed = res.getString(R.string.compose_uri_import_camera_failed),
            imageFailed = res.getString(R.string.compose_uri_import_image_failed),
            regionCaptureFailed = res.getString(R.string.compose_uri_import_region_capture_failed),
            regionScanFailed = res.getString(R.string.compose_uri_import_region_scan_failed),
            uriField = res.getString(R.string.compose_uri_import_field),
            allowAdditional = res.getString(R.string.compose_uri_import_allow_additional),
            excludeAdditional = res.getString(R.string.compose_uri_import_exclude_additional),
            collectingNote = res.getString(R.string.compose_uri_import_collecting_note),
            importAction = res.getString(R.string.compose_uri_import_action),
            closeCancelBatch = res.getString(R.string.compose_uri_import_close_batch)
        )
    }
}
