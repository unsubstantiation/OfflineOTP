package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry

/**
 * Formats read-only, non-secret metadata lines for OTP and SSH-key entries across Android and
 * Desktop (matching iOS `detailsSurface`).
 *
 * Never discloses OTP secrets, mOTP PINs, hidden passwords, SSH private keys, or SSH connection
 * passwords.
 */
object EntryMetadataDetails {

    private val otpTypes = setOf(
        Entry.OTPType.TOTP,
        Entry.OTPType.HOTP,
        Entry.OTPType.STEAM,
        Entry.OTPType.MOTP
    )

    @JvmStatic
    fun supports(entry: Entry): Boolean =
        entry.isSshKey() || entry.getType() in otpTypes

    @JvmStatic
    fun format(entry: Entry): String? {
        if (!supports(entry)) return null
        val connection = entry.getSshConnection()
        val keys = if (entry.isSshKey()) entry.getSshKeys() else null
        return com.fairuniversal.offlineotp.domain.EntryDetailsPresentation.format(
            com.fairuniversal.offlineotp.domain.EntryDetailsPresentation.metadata(
                entry.getType().name, entry.getIssuer(), entry.getLabel(), entry.getAlgorithm().name,
                entry.getDigits(), entry.getCounter(), entry.getPeriod(), keys?.publicKey.orEmpty(),
                !keys?.privateKey.isNullOrBlank(), connection?.host.orEmpty(), connection?.port ?: 0,
                connection?.username.orEmpty()))
    }
}
