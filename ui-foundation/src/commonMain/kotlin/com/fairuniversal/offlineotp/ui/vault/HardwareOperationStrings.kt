package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.VaultSentences

/** Progress/result wording for hardware lifecycle phases; no transport or write authority. */
class HardwareOperationStrings(
    val removalTitle: String = "Remove local hardware unlock",
    val removing: String = "Removing the local record… Closing cannot undo a deletion already started.",
    val removeQuestion: String = VaultSentences.hardware.removeConfirm,
    val removed: String = VaultSentences.hardware.removeDone,
    val removalFailed: String = VaultSentences.hardware.removeRecordFailed,
    val removeAction: String = VaultSentences.hardware.removeAction,
    val close: String = "Close",
    val cancel: String = "Cancel",
    val copying: String = "Writing to security key… Touch it if prompted.",
    val copied: String = VaultSentences.hardware.seedDone,
    val noKey: String = VaultSentences.hardware.noKeyFound,
    val copyUncertain: String = VaultSentences.hardware.seedUncertain,
    val enrolled: String = VaultSentences.hardware.enrollDone,
    val enrollmentUncertain: String = VaultSentences.hardware.enrollUncertain
)
