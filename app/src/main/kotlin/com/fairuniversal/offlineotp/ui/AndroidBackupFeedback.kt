package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.BackupTaskResult
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.ui.portable.BackupFeedbackOutcome
import com.fairuniversal.offlineotp.ui.portable.BackupFeedbackPresentation

/** Native outcome/resource conversion only. Never reads or publishes the result payload. */
object AndroidBackupFeedback {
    fun completion(context: Context, outcome: TaskOutcome<BackupTaskResult>, showSuccess: Boolean) =
        BackupFeedbackPresentation.completion(
            outcome = when (outcome) {
                is TaskOutcome.Cancelled -> BackupFeedbackOutcome.CANCELLED
                is TaskOutcome.Failure -> BackupFeedbackOutcome.FAILED
                is TaskOutcome.Value -> if (outcome.value.success) BackupFeedbackOutcome.SUCCEEDED else BackupFeedbackOutcome.FAILED
            },
            showSuccess = showSuccess,
            reportedFailure = (outcome as? TaskOutcome.Value)?.value?.takeIf { !it.success }
                ?.messageId?.takeIf { it != 0 }?.let { context.getString(it) },
            saved = context.getString(R.string.backup_toast_export_success),
            failed = context.getString(R.string.backup_toast_export_failed)
        )
}
