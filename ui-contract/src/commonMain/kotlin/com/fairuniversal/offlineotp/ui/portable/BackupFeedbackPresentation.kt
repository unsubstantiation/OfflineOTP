package com.fairuniversal.offlineotp.ui.portable

/** Backup producer completion, not decode/restore success. No document names or payloads belong in
 * a notice: it may outlive a window and be delivered through an OS notification adapter. */
enum class BackupFeedbackOutcome { CANCELLED, SUCCEEDED, FAILED }
class BackupFeedbackNotice(val success: Boolean, val message: String) {
    override fun toString() = "BackupFeedbackNotice(redacted)"
}
object BackupFeedbackPresentation {
    fun completion(outcome: BackupFeedbackOutcome, showSuccess: Boolean, reportedFailure: String?,
                   saved: String, failed: String): BackupFeedbackNotice? = when (outcome) {
        BackupFeedbackOutcome.CANCELLED -> null
        BackupFeedbackOutcome.SUCCEEDED -> if (showSuccess) BackupFeedbackNotice(true, saved) else null
        BackupFeedbackOutcome.FAILED -> BackupFeedbackNotice(false, reportedFailure?.takeIf { it.isNotBlank() } ?: failed)
    }
}
