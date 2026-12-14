package com.fairuniversal.offlineotp.ui.portable

class CredentialExportChecklistState(val title: String, val message: String, val confirmLabel: String, val dismissLabel: String)

/** One definition of the credential checklist. Native hosts only differ in whether a destination
 * must be picked next. All candidates start checked, matching portable export snapshot admission;
 * an empty user selection is still rejected by the shared confirmation owner.
 */
object CredentialExportChecklist {
    fun label(operation: String, issuer: String, account: String,
              words: VaultOperationStrings = VaultSentences.operations): String {
        require(operation == "fairEmailExportSelect" || operation == "thunderbirdExportSelect")
        val fallback = if (operation == "fairEmailExportSelect") words.emailAccountFallback else words.credentialFallback
        return com.fairuniversal.offlineotp.domain.AccountName.of(null, words.choiceLabel(issuer, account), fallback)
    }
    fun initialSelection(count: Int): Set<Int> = (0 until count.coerceAtLeast(0)).toSet()
    fun describe(operation: String, chooseFile: Boolean, words: VaultOperationStrings = VaultSentences.operations): CredentialExportChecklistState {
        require(operation == "fairEmailExportSelect" || operation == "thunderbirdExportSelect")
        val email = operation == "fairEmailExportSelect"
        return CredentialExportChecklistState(if (email) words.exportFairEmail else words.exportThunderbirdCsv,
            if (email) words.emailExportWarning else words.thunderbirdExportWarning,
            if (chooseFile) words.chooseExportFile else if (email) words.exportFairEmailAction else words.exportThunderbirdAction,
            words.cancel)
    }
}
