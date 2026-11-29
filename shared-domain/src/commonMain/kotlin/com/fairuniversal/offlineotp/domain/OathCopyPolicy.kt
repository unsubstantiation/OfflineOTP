package com.fairuniversal.offlineotp.domain

/** Secret-free admission for explicit vault-to-key seed export. The native SDK bridge must
 * separately check seed bounds, raw identifier collisions and cancellation before provisioning.
 * Copying HOTP does not synchronize subsequent counter advances between the vault and the key.
 */
class OathCopyPolicy {
    fun names(kind: String, digits: Int, period: Long, counter: Long, issuer: String, account: String): OathRenameNames? {
        if (kind != "TOTP" && kind != "HOTP") return null
        if (digits !in 6..8 || period !in 1L..InterchangeLimits.MAX_PERIOD_SECONDS.toLong()) return null
        if (kind == "HOTP" && counter !in 0L..Int.MAX_VALUE.toLong()) return null
        return OathRenamePolicy().names(kind == "HOTP", period, issuer, account)
    }
}
