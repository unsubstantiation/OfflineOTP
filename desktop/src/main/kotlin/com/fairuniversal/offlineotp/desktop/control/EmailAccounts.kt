package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.FairEmailBackup

/**
 * Headless FairEmail-account support for the desktop client.
 *
 * Email entries store one IMAP/POP account plus its SMTP identities as JSON inside the encrypted
 * vault (see [EmailMaterial]); Android can create them by hand or import a FairEmail backup. This
 * class supplies the same three pieces without touching the UI, so the shell only renders
 * rows and file choosers while the parsing, mapping and validation stay unit-tested:
 *
 *  - [details] turns an entry into the shared [EmailMaterial.Detail] rows for the read-only
 *    "connection details" view, masking passwords unless they were explicitly revealed;
 *  - [importEntries] maps a FairEmail file backup onto new vault entries;
 *  - [exportBackup] writes the selected entries back in FairEmail's passwordless restore format.
 */
object EmailAccounts {
    /**
     * Largest FairEmail backup read from disk: the shared importer's own ceiling, so an oversized
     * file is rejected before it is parsed rather than after.
     */
    const val MAX_IMPORT_BYTES = com.fairuniversal.offlineotp.domain.FairEmailImport.MAX_BYTES

    /**
     * Detail rows for one entry, or `null` when the stored account cannot be decoded (a corrupt
     * entry must produce a message, never a crash or a partially revealed dialog). The rows come
     * from [EmailMaterial.details], the same builder Android's connection-details dialog uses.
     */
    @JvmStatic
    fun details(entry: Entry, revealSecrets: Boolean): List<EmailMaterial.Detail>? {
        if (!entry.isEmail()) return null
        return try {
            EmailMaterial.details(entry.getEmailAccount(), revealSecrets)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Map a FairEmail backup (plain JSON, the gzip agent form, or a password-encrypted export) to
     * new vault entries. The caller owns the returned entries: pass them to
     * [EntryEditor.importEntries] or destroy them.
     *
     * @throws IllegalArgumentException when the file is not a FairEmail backup, is oversized, or
     *   (for an encrypted export) needs a password that is missing or wrong.
     */
    @JvmStatic
    fun importEntries(backup: ByteArray, password: String?): List<Entry> {
        return FairEmailBackup.prepare(backup, password)
    }

    /**
     * Serialize [selected] as FairEmail's unencrypted JSON restore file.
     * The caller owns the returned bytes and must wipe them after writing.
     *
     * @throws IllegalArgumentException when the selection is empty or an entry is inconsistent.
     */
    @JvmStatic
    fun exportBackup(selected: List<Entry>): ByteArray {
        return FairEmailBackup.export(selected)
    }

}
