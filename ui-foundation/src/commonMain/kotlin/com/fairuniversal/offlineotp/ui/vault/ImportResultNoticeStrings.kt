package com.fairuniversal.offlineotp.ui.vault

/** Result disclosures; importers still own counts and the authority to acknowledge a result. */
class ImportResultNoticeStrings(
    val ok: String = "OK",
    val close: String = "Close",
    val title: (ImportResultKind) -> String = { kind ->
        when (kind) {
            ImportResultKind.SSHBOSS -> "SSHBoss import"
            ImportResultKind.EMAIL -> "FairEmail import"
            ImportResultKind.THUNDERBIRD -> "Thunderbird import"
            ImportResultKind.PASSWORDS -> "Password import"
            ImportResultKind.RESTORE -> "Restore complete"
            ImportResultKind.PREFERENCES -> "Preferences imported"
        }
    },
    val message: (ImportResultKind, Int) -> String = { kind, count ->
        when (kind) {
            ImportResultKind.SSHBOSS -> "Imported $count entries. Identical entries were skipped. Original files are unchanged."
            ImportResultKind.EMAIL -> "Imported $count accounts. Identical accounts were skipped. The original file is unchanged."
            ImportResultKind.THUNDERBIRD -> "Imported $count email accounts. Identical entries were skipped. Protect or remove the original plaintext CSV separately."
            ImportResultKind.PASSWORDS -> "Imported $count items. Identical entries were skipped. Protect or remove the original plaintext file separately."
            ImportResultKind.RESTORE -> "$count entries restored or added. Existing accounts are kept unchanged when merging."
            ImportResultKind.PREFERENCES -> "Applied $count settings. Vault entries and authentication material were not changed."
        }
    }
)
