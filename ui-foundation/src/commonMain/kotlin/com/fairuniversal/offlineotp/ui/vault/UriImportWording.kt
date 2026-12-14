package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the OTP URI import prompt. */
object UriImportWording {
    fun of(locale: String?): UriImportStrings {
        val d = UriImportStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return UriImportStrings(
            title = t("compose_uri_import_title", d.title),
            note = t("compose_uri_import_note", d.note),
            scanCamera = t("compose_uri_import_scan_camera", d.scanCamera),
            chooseImage = t("compose_uri_import_choose_image", d.chooseImage),
            cameraBusy = t("compose_uri_import_camera_busy", d.cameraBusy),
            readingImage = t("compose_uri_import_reading_image", d.readingImage),
            imageReadyNote = t("compose_uri_import_image_ready", d.imageReadyNote),
            discardImage = t("compose_uri_import_discard_image", d.discardImage),
            cameraFailed = t("compose_uri_import_camera_failed", d.cameraFailed),
            imageFailed = t("compose_uri_import_image_failed", d.imageFailed),
            uriField = t("compose_uri_import_field", d.uriField),
            allowAdditional = t("compose_uri_import_allow_additional", d.allowAdditional),
            excludeAdditional = t("compose_uri_import_exclude_additional", d.excludeAdditional),
            collectingNote = t("compose_uri_import_collecting_note", d.collectingNote),
            importAction = t("compose_uri_import_action", d.importAction),
            closeCancelBatch = t("compose_uri_import_close_batch", d.closeCancelBatch)
        )
    }
}
