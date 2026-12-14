package com.fairuniversal.offlineotp.ui.portable

/** Callback admission, not encryption. A rendered enabled button is never export authority.
 * Candidate indexes may be sparse and belong to one native snapshot; hosts still recheck live
 * identity, revision and session before reading credentials or handing bytes to a destination.
 */
object SshBossExportInput {
    fun validationError(selected: List<Int?>, eligible: Set<Int>, plainText: Boolean,
                        password: String, confirmation: String,
                        words: VaultControllerStrings = VaultSentences.controller): String? {
        if (selected.isEmpty() || selected.any { it == null || it !in eligible } || selected.distinct().size != selected.size)
            return words.sshBossExportSelectionMissing
        if (plainText) return null
        return EncryptedExportInput.validationError(password, confirmation, words.copy(
            backupPasswordMissing = words.exportPasswordInvalid,
            backupPasswordMismatch = words.exportPasswordMismatch))
    }
}
