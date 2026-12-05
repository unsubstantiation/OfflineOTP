package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.StorageLocationStrings

/**
 * The Android face of the shared storage-location dialog.
 *
 * Two members are **reused translated resources**, not new names: the title is the same text as the tools-menu
 * entry (`compose_storage_location`, "Portable storage location"), and the guidance is the phone's own pair —
 * an app data directory and "use password-encrypted backups to move accounts" — which the shared portable-folder
 * text does not describe. The two headings and the close verb are new.
 *
 * Android's two openers still pass their own title ("Storage location", `settings_title_storage_location`),
 * which is a shorter name than the shared default; that difference predates this slice.
 *
 * Parity is checked by `scripts/tests/test_storage_location_strings.py`, which asserts the guidance *names*
 * rather than comparing the list against the shared text.
 */
object AndroidStorageLocationStrings {
    fun of(context: Context): StorageLocationStrings {
        val res = context.resources
        return StorageLocationStrings(
            title = res.getString(R.string.compose_storage_location),
            currentDirectoryLabel = res.getString(R.string.compose_storage_location_current),
            filenamesLabel = res.getString(R.string.compose_storage_location_managed),
            guidance = listOf(
                res.getString(R.string.storage_location_guidance_private),
                res.getString(R.string.storage_location_guidance_backup)
            ),
            close = res.getString(R.string.compose_close)
        )
    }
}
