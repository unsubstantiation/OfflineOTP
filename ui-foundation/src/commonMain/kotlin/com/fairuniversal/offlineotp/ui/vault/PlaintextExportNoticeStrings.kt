package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase
import com.fairuniversal.offlineotp.ui.portable.VaultSentences

/** Shared disclosures and write-result wording; hosts may supply a translated value. */
class PlaintextExportNoticeStrings(
    val exportSecrets: String = "Export plaintext secrets",
    val close: String = "Close",
    val cancel: String = "Cancel",
    val title: (PlaintextExportKind) -> String = { kind ->
        when (kind) {
            PlaintextExportKind.ARCHIVE -> "Export password archive (plaintext)"
            PlaintextExportKind.PASSWORDS -> VaultSentences.export.passwordsTitle
            PlaintextExportKind.EMAIL -> "Export FairEmail accounts (plaintext)"
            PlaintextExportKind.THUNDERBIRD -> "Export Thunderbird CSV (plaintext)"
        }
    },
    val confirmation: (PlaintextExportKind, Int, Int, Boolean) -> String = { kind, count, position, all ->
        when (kind) {
            PlaintextExportKind.ARCHIVE -> "Export archive $position? This file restores the exact stored bytes and may contain passwords, notes, OTP seeds and other secrets. No encryption is added. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
            PlaintextExportKind.PASSWORDS -> "Export group $position ($count records) from the snapshot? This unencrypted CSV contains passwords and may contain notes, OTP seeds and provider-specific secrets. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
            PlaintextExportKind.EMAIL -> "Export ${if (all) "ALL" else "$count selected"} email accounts, including hidden or filtered-out accounts? This unencrypted JSON file contains incoming and outgoing passwords or tokens and every stored identity. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
            PlaintextExportKind.THUNDERBIRD -> "Export $count selected credential(s)? This unencrypted CSV contains plaintext passwords. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
        }
    },
    val writing: (PlaintextExportKind) -> String = { kind ->
        when (kind) {
            PlaintextExportKind.ARCHIVE -> "Writing the archive. Closing cannot stop an already-started write."
            PlaintextExportKind.PASSWORDS -> "Writing plaintext CSV. Closing cannot stop an already-started write."
            PlaintextExportKind.EMAIL -> "Writing plaintext accounts. Closing this dialog cannot stop a write that has already started."
            PlaintextExportKind.THUNDERBIRD -> "Writing plaintext Thunderbird CSV. Closing cannot stop an already-started write."
        }
    },
    val saved: (PlaintextExportKind, Int) -> String = { kind, count ->
        when (kind) {
            PlaintextExportKind.ARCHIVE -> "Selected archive exported. Protect this plaintext file. Reopen Export for another archive."
            PlaintextExportKind.PASSWORDS -> "Selected group exported. Protect this plaintext file. Reopen Export for another group."
            PlaintextExportKind.EMAIL -> "Exported $count email accounts. The file contains plaintext secrets; protect it."
            PlaintextExportKind.THUNDERBIRD -> "Exported $count credential(s) to Thunderbird CSV. Protect this plaintext file."
        }
    },
    val exists: (PlaintextExportKind) -> String = { kind ->
        when (kind) {
            PlaintextExportKind.ARCHIVE, PlaintextExportKind.PASSWORDS -> "Destination already exists and was not overwritten. Reopen Export and choose a new filename."
            else -> "The destination already exists and was not overwritten. Choose a new filename."
        }
    },
    val failed: (PlaintextExportKind) -> String = { kind ->
        when (kind) {
            PlaintextExportKind.ARCHIVE, PlaintextExportKind.PASSWORDS -> "Export failed. A partial plaintext file may remain; inspect and remove it securely."
            PlaintextExportKind.EMAIL -> "Could not export email accounts (none available, invalid account or write failure). A partial plaintext file may remain; inspect and remove it securely."
            PlaintextExportKind.THUNDERBIRD -> "Could not export Thunderbird CSV. A partial plaintext file may remain; inspect and remove it securely."
        }
    }
) {
    fun message(notice: PlaintextExportNotice): String = when (notice.phase) {
        PlaintextExportPhase.SELECT -> error("Selection is not an export notice")
        PlaintextExportPhase.CONFIRM -> confirmation(notice.kind, notice.count, notice.selectedPosition, notice.allAccounts)
        PlaintextExportPhase.WRITING -> writing(notice.kind)
        PlaintextExportPhase.SAVED -> saved(notice.kind, notice.count)
        PlaintextExportPhase.EXISTS -> exists(notice.kind)
        PlaintextExportPhase.FAILED -> failed(notice.kind)
    }
}
