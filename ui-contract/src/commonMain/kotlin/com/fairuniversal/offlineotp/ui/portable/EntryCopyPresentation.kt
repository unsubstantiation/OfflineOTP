package com.fairuniversal.offlineotp.ui.portable

/** Command-to-label mapping belongs to the action catalogue, not native secret extraction.
 * An unknown command has no label and must not be turned into a generic copy action.
 */
enum class EntryCopyOutcome { COPIED, UNAVAILABLE, SAVE_FAILED, CLIPBOARD_FAILED }
class EntryCopyCompletion(val message: String, val minimize: Boolean)
object EntryCopyPresentation {
    fun complete(outcome: EntryCopyOutcome, minimizeOnCopy: Boolean, words: VaultOperationStrings,
                 controller: VaultControllerStrings): EntryCopyCompletion = EntryCopyCompletion(when (outcome) {
        EntryCopyOutcome.COPIED -> controller.copiedToClipboard
        EntryCopyOutcome.UNAVAILABLE -> words.noCopyableValue
        EntryCopyOutcome.SAVE_FAILED -> controller.copyNotSaved
        EntryCopyOutcome.CLIPBOARD_FAILED -> words.clipboardUnavailable
    }, minimizeOnCopy && outcome == EntryCopyOutcome.COPIED)
    fun confirmation(label: String, expirySeconds: Double, words: VaultOperationStrings): String =
        if (expirySeconds.isFinite() && expirySeconds >= 1 && expirySeconds <= Long.MAX_VALUE.toDouble())
            words.copyConfirmed(label, expirySeconds.toLong()) else words.copyConfirmedWithoutExpiry
    fun unavailable(label: String, words: VaultOperationStrings): String = words.noValueToCopy(label)
    fun outgoingLabel(position: Int, words: VaultOperationStrings): String = words.outgoingPasswordAt(position)
    fun label(command: String, words: VaultOperationStrings): String? = when (command) {
        "copyNote" -> words.note
        "copyPublic" -> words.publicKey
        "copyPrivate" -> words.privateKey
        "copySshPassword" -> words.sshPassword
        "copyImapPassword" -> words.incomingPassword
        "copySmtpPassword" -> words.outgoingPassword
        "copyPassword", "copyEntryPassword" -> words.password
        "copyUsername" -> words.userName
        else -> null
    }
}
