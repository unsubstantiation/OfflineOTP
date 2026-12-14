package com.fairuniversal.offlineotp.ui.portable

/** Semantic native operation results, without keys, credentials or Android task classes. */
enum class SecurityOperation { CREDENTIALS, ENCRYPTION }
enum class SecurityOperationOutcome { SUCCESS, MISSING_NEW_KEY, DECRYPTION_FAILED, TASK_CREATION_FAILED, BACKUP_FAILURE, CHANGE_FAILURE }
enum class SecurityOperationText(val fallback: String) {
    TITLE("Settings"), WORKING("Changing encryption…"),
    AUTH_FAILED("Authentication failed."), NO_KEY("No encryption key was returned."),
    SUCCESS("Encryption changed."), FAILED("Could not change encryption."),
    BACKUP_FAILED("Could not create an internal backup. Encryption was not changed.")
}

/** Shared result-to-presentation decisions. Native session/lifetime admission precedes this projection. */
class SecurityOperationCompletion internal constructor(
    val publishReplacementKey: Boolean,
    val refreshSettings: Boolean,
    val feedback: SecurityOperationText?
)

object SecurityOperationPresentation {
    fun completion(operation: SecurityOperation, outcome: SecurityOperationOutcome,
                   replacementKeyAvailable: Boolean): SecurityOperationCompletion {
        if (outcome == SecurityOperationOutcome.SUCCESS) return SecurityOperationCompletion(
            publishReplacementKey = replacementKeyAvailable,
            refreshSettings = operation == SecurityOperation.CREDENTIALS,
            feedback = if (operation == SecurityOperation.ENCRYPTION) SecurityOperationText.SUCCESS else null)
        return SecurityOperationCompletion(false, false,
            if (operation == SecurityOperation.ENCRYPTION && outcome == SecurityOperationOutcome.BACKUP_FAILURE)
                SecurityOperationText.BACKUP_FAILED else SecurityOperationText.FAILED)
    }
}
