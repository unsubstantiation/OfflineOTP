package com.fairuniversal.offlineotp.Utilities

import com.yubico.yubikit.core.YubiKeyDevice
import com.yubico.yubikit.core.smartcard.SmartCardConnection
import com.yubico.yubikit.oath.Credential
import com.yubico.yubikit.oath.CredentialData
import com.yubico.yubikit.oath.HashAlgorithm
import com.yubico.yubikit.oath.OathSession
import com.yubico.yubikit.oath.OathType
import com.fairuniversal.offlineotp.Database.Entry
import java.nio.charset.StandardCharsets

/** Accesses OATH-app-compatible smart cards without copying their stored secrets into the vault. */
object HardwareOathClient {
    class Account(val credential: Credential, val code: String?, val validUntil: Long,
                  val validFrom: Long = 0) {
        fun usableAt(time: Long): Boolean = code != null &&
            (credential.oathType == OathType.HOTP || time >= validFrom && time < validUntil)
        override fun toString(): String = "HardwareOathAccount(redacted)"
    }
    class Accounts(val deviceId: String, val items: List<Account>)

    fun list(device: YubiKeyDevice, password: CharArray?, permitted: () -> Boolean): Accounts =
        withSession(device, password, permitted) { session ->
        if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
        val codes = session.calculateCodes()
        if (codes.size > InputPolicy.MAX_ENTRIES) throw IllegalArgumentException("Too many hardware accounts")
        Accounts(session.deviceId, codes.entries.map {
            Account(it.key, it.value?.value, it.value?.validUntil ?: 0, it.value?.validFrom ?: 0)
        }
            .sortedWith(compareBy({ it.credential.issuer.orEmpty().lowercase() },
                { it.credential.accountName.lowercase() })))
    }

    /**
     * HOTP calculation advances the hardware counter and must only follow explicit user action, so
     * [counterConsent] is the host's record of that consent and this call is the one admission point.
     * The decision itself is the shared [com.fairuniversal.offlineotp.domain.OathOperationPolicy]
     * leaf — the Apple hardware reader already used it, while the JVM hosts left it to their dialogs.
     */
    fun calculate(device: YubiKeyDevice, password: CharArray?, deviceId: String, credential: Credential,
                  counterConsent: Boolean, permitted: () -> Boolean): Account {
        require(com.fairuniversal.offlineotp.domain.OathOperationPolicy().permitsCalculation(
            credential.period.toLong(), counterConsent)) {
            "A counter-based code needs explicit consent and a representable period"
        }
        return withSession(device, password, permitted) { session ->
            if (session.deviceId != deviceId) throw IllegalArgumentException("Different hardware key")
            // HOTP increments its counter on the key; do not issue it after cancellation.
            if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
            val code = session.calculateCode(credential)
            Account(credential, code.value, code.validUntil, code.validFrom)
        }
    }

    /** Irreversible single-account deletion. Never calculate codes or retry an uncertain write. */
    fun deleteFromKey(device: YubiKeyDevice, password: CharArray?, deviceId: String, credential: Credential,
                      confirmed: Boolean, permitted: () -> Boolean) {
        require(confirmed) { "Explicit account-deletion confirmation required" }
        withSession(device, password, permitted) { session ->
            require(session.deviceId == deviceId) { "Different hardware key" }
            val credentials = session.credentials
            require(credentials.size <= InputPolicy.MAX_ENTRIES)
            val matches = credentials.filter {
                it.id.contentEquals(credential.id) && it.oathType == credential.oathType &&
                    it.period == credential.period && it.issuer == credential.issuer && it.accountName == credential.accountName
            }
            require(matches.size == 1) { "Account identity changed or is ambiguous" }
            if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
            session.deleteCredential(matches.single())
        }
    }

    /** Rename one uniquely revalidated account. Refuse collisions rather than overwrite. */
    fun renameOnKey(device: YubiKeyDevice, password: CharArray?, deviceId: String, credential: Credential,
                    issuer: String, account: String, confirmed: Boolean, permitted: () -> Boolean) {
        require(confirmed) { "Explicit rename confirmation required" }
        val names = requireNotNull(com.fairuniversal.offlineotp.domain.OathRenamePolicy().names(
            credential.oathType == OathType.HOTP, credential.period.toLong(), issuer, account
        )) { "Unsupported account name" }
        withSession(device, password, permitted) { session ->
            require(session.deviceId == deviceId) { "Different hardware key" }
            val credentials = session.credentials
            require(credentials.size <= InputPolicy.MAX_ENTRIES)
            val matches = credentials.filter {
                it.id.contentEquals(credential.id) && it.oathType == credential.oathType &&
                    it.period == credential.period && it.issuer == credential.issuer && it.accountName == credential.accountName
            }
            require(matches.size == 1) { "Account identity changed or is ambiguous" }
            val newId = names.identifier.toByteArray(StandardCharsets.UTF_8)
            require(!newId.contentEquals(credential.id)) { "Account name is unchanged" }
            require(credentials.none { it.id.contentEquals(newId) }) { "Hardware account already exists" }
            if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
            session.renameCredential(matches.single().id, newId)
        }
    }

    /** True only when the account's OATH parameters and name can be represented without ambiguity. */
    fun canCopy(entry: Entry): Boolean = copyNames(entry) != null

    /** Shared admission and naming for an explicit vault-to-key copy; null means not copyable. */
    private fun copyNames(entry: Entry): com.fairuniversal.offlineotp.domain.OathRenameNames? {
        val kind = when (entry.getType()) {
            Entry.OTPType.TOTP -> "TOTP"
            Entry.OTPType.HOTP -> "HOTP"
            else -> return null
        }
        return com.fairuniversal.offlineotp.domain.OathCopyPolicy().names(
            kind, entry.getDigits(), entry.getPeriod().toLong(), entry.getCounter(),
            entry.getIssuer(), entry.getLabel()
        )
    }

    /** Copies an existing vault entry; never overwrites a credential with the same hardware ID. */
    fun copyToKey(device: YubiKeyDevice, password: CharArray?, entry: Entry,
                  requireTouch: Boolean, permitted: () -> Boolean) {
        entry.validate()
        val names = copyNames(entry) ?: throw IllegalArgumentException("Unsupported account parameters or name")
        val type = if (entry.getType() == Entry.OTPType.HOTP) OathType.HOTP else OathType.TOTP
        val accountName = names.account
        val issuer = names.issuer
        val seed = entry.getSecret() ?: throw IllegalArgumentException("Missing secret")
        try {
            val counter = if (type == OathType.HOTP) entry.getCounter().toInt() else 0
            val data = CredentialData(accountName, type, HashAlgorithm.valueOf(entry.getAlgorithm().name),
                seed, entry.getDigits(), entry.getPeriod(), counter, issuer)
            try {
                withSession(device, password, permitted) { session ->
                    if (session.credentials.any { it.id.contentEquals(data.id) })
                        throw IllegalArgumentException("An account with this hardware ID already exists")
                    if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
                    session.putCredential(data, requireTouch)
                }
            } finally { data.destroy() }
        } finally { seed.fill(0) }
    }

    private fun <T> withSession(device: YubiKeyDevice, password: CharArray?, permitted: () -> Boolean,
                                action: (OathSession) -> T): T {
        if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
        val connection = device.openConnection(SmartCardConnection::class.java)
        // If session construction fails, close the connection even before it has an owner.
        val session = try { OathSession(connection) } catch (error: Exception) {
            connection.close()
            throw error
        }
        session.use {
            if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
            if (it.isLocked) {
                if (password == null) throw IllegalArgumentException("Hardware OATH authentication required")
                if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
                if (!it.unlock(password)) throw IllegalArgumentException("Hardware OATH authentication required")
            }
            if (!permitted()) throw IllegalStateException("Hardware operation was canceled")
            return action(it)
        }
    }
}
