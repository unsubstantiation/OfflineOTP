package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the storage-location dialog. Guidance keeps the portable default. */
object StorageLocationWording {
    fun of(locale: String?): StorageLocationStrings {
        val d = StorageLocationStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return StorageLocationStrings(
            title = t("compose_storage_location", d.title),
            currentDirectoryLabel = t("compose_storage_location_current", d.currentDirectoryLabel),
            filenamesLabel = t("compose_storage_location_managed", d.filenamesLabel),
            guidance = d.guidance,
            close = t("compose_close", d.close)
        )
    }
}
