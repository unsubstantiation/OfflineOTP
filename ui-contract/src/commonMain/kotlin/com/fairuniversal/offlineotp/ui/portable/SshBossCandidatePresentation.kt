package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.AccountName

/** One display-name policy for untrusted SSHBoss import/export candidates. Identity remains native.
 * Use [name] for a portable candidate snapshot and [label] when a native adapter supplies a row.
 */
object SshBossCandidatePresentation {
    fun name(issuer: String, account: String): String =
        AccountName.of(issuer, account, VaultSentences.operations.credentialFallback)

    fun label(kind: String, issuer: String, account: String,
              words: VaultSshBossStrings = VaultSshBossStrings()): String =
        words.candidateLabel(kind, name(issuer, account))
}
