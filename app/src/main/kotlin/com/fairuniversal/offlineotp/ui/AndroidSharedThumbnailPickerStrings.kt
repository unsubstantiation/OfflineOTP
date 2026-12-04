package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedThumbnailPickerStrings

/**
 * The Android face of the shared artwork picker.
 *
 * The picker is embedded in the manual-entry, password and both email forms, so its chrome — the search
 * field, the "default uses a letter tile" note, the empty-result line, the "(selected)" marker and the back
 * action — is on screen whenever someone picks artwork. Nine names: `compose_thumbnail_picker_*`, nine of them, including the standalone
 * dialog's dismiss button, which used to read "Cancel" hard-coded in the `:ui` adapter.
 *
 * The "(selected)" marker is a formatter with a `%1$s` name rather than a suffix glued on in code, so a
 * language can put the marker where its grammar wants it.
 *
 * Parity is checked by `scripts/tests/test_shared_thumbnail_picker_strings.py`.
 */
object AndroidSharedThumbnailPickerStrings {
    fun of(context: Context): SharedThumbnailPickerStrings {
        val res = context.resources
        return SharedThumbnailPickerStrings(
            title = res.getString(R.string.compose_thumbnail_picker_title),
            searchField = res.getString(R.string.compose_thumbnail_picker_search),
            automatic = res.getString(R.string.compose_thumbnail_picker_automatic),
            keepCurrentArtwork = res.getString(R.string.compose_email_keep_current_artwork),
            defaultNote = res.getString(R.string.compose_thumbnail_picker_default_note),
            noMatch = res.getString(R.string.compose_thumbnail_picker_no_match),
            selectedName = { name -> res.getString(R.string.compose_thumbnail_picker_selected, name) },
            backAction = res.getString(R.string.compose_thumbnail_picker_back),
            close = res.getString(R.string.compose_thumbnail_picker_close),
            saving = res.getString(R.string.compose_thumbnail_picker_saving)
        )
    }
}
