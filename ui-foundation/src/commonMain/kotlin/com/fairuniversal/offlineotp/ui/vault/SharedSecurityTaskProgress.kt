package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.SecurityTaskProgress
import com.fairuniversal.offlineotp.ui.portable.SecurityOperationText

/** Non-cancellable modal policy is common, not an optional native cancel-button decision. */
@Composable
fun SecurityTaskProgressContent(progress: SecurityTaskProgress, text: (SecurityOperationText) -> String) {
    BusyProgressDialog(title = text(progress.title), message = text(progress.message))
}
