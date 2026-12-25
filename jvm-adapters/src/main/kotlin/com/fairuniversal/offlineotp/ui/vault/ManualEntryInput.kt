package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.EntryDraftCodec
import com.fairuniversal.offlineotp.domain.EntryKindPolicy
import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.domain.ThumbnailCatalog

/** Ephemeral form values, never saveable or logged. Strings cannot be zeroized. */
data class ManualEntryInput(
    val type: Entry.OTPType = Entry.OTPType.TOTP,
    val issuer: String = "", val label: String = "", val secret: String = "",
    val digits: String = "6", val timing: String = "30",
    val algorithm: TokenCalculator.HashAlgorithm = TokenCalculator.HashAlgorithm.SHA1,
    val pin: String = "", val publicKey: String = "", val hiddenLabel: String = "",
    val sshHost: String = "", val sshPort: String = "",
    val sshUser: String = "", val sshPassword: String = "",
    /** Null means automatic on creation, preserve current artwork on edit. Default means letter tile. */
    val thumbnailName: String? = null,
    /** Explicit edit-only deletion intent. Blank text alone always preserves stored values. */
    val clearPin: Boolean = false, val clearSshPassword: Boolean = false,
    val clearHiddenLabel: Boolean = false
) {
    /**
     * The entry this form describes, assembled by the shared draft codec the iPhone uses. A blank
     * secret field keeps the stored value on an edit. Throws [IllegalArgumentException] when a value
     * is refused.
     */
    fun build(existing: Entry? = null): Entry {
        require(thumbnailName == null || thumbnailName in ThumbnailCatalog.names || thumbnailName == existing?.getThumbnailName()) { "Unknown thumbnail" }
        val chosen = thumbnailName?.takeIf { it in ThumbnailCatalog.names }
        val ssh = type == Entry.OTPType.SSH_KEY
        val brand = if (ssh) issuer.ifEmpty { label } else issuer
        val result = EntryDraftCodec().submit(
            existingDocument = existing?.let { VaultJson.entriesToString(listOf(it)) }, kind = type.name,
            fields = mapOf("issuer" to issuer, "label" to label, "hiddenLabel" to hiddenLabel,
                "secret" to if (ssh) "" else secret, "privateKey" to if (ssh) secret else "", "publicKey" to publicKey,
                "digits" to digits, "period" to timing, "counter" to timing, "algorithm" to algorithm.name, "pin" to pin,
                "sshHost" to sshHost, "sshPort" to sshPort, "sshUsername" to sshUser, "sshPassword" to sshPassword,
                "clearPin" to clearPin.toString(), "clearSshPassword" to clearSshPassword.toString(),
                "clearHiddenLabel" to clearHiddenLabel.toString()),
            thumbnail = chosen ?: ThumbnailCatalog.resolveName(brand),
            existingDefaultThumbnail = existing?.let { ThumbnailCatalog.resolveName(it.getIssuer()) }.orEmpty(),
            validThumbnailOverride = chosen,
            preserveCustomThumbnail = existing?.getThumbnailName() in ThumbnailCatalog.names,
            now = EntryUsage.now())
        val json = result.json ?: throw IllegalArgumentException("Entry refused: ${result.error}")
        return VaultJson.stringToEntries(json).single().also { built -> existing?.let { built.setColor(it.getColor()) } }
    }

    companion object {
        /** The kinds the form offers; password and email entries have forms of their own. */
        val offerableTypes: List<Entry.OTPType> = EntryDraftCodec().offerableKinds().map { Entry.OTPType.valueOf(it) }
        val otpTypes: List<Entry.OTPType> = EntryKindPolicy.otpKindNames.map { Entry.OTPType.valueOf(it) }

        /** Explicit edit form disclosure for notes and SSH public keys as well as OTP entries. */
        fun forEntryEdit(entry: Entry): ManualEntryInput = when {
            entry.isNote() -> fromEntry(entry).copy(secret = entry.getNote())
            entry.isSshKey() -> fromEntry(entry).copy(publicKey = entry.getSshKeys().publicKey)
            else -> forOtpEdit(entry)
        }

        /** Explicit edit-only disclosure of OTP credentials, never used to seed creation forms. */
        fun forOtpEdit(entry: Entry): ManualEntryInput {
            val metadata = fromEntry(entry)
            if (!entry.isTimeBased() && !entry.isCounterBased()) return metadata
            return metadata.copy(secret = entry.getSecretEncoded(), pin = entry.getPin(), hiddenLabel = entry.getHiddenLabel())
        }

        /** Seeds editable metadata only. Never preload OTP seeds, notes, keys, PINs or passwords. */
        fun fromEntry(entry: Entry): ManualEntryInput {
            require(entry.getType() in offerableTypes)
            val connection = entry.takeIf { it.isSshKey() }?.getSshConnection()
            return ManualEntryInput(type = entry.getType(), issuer = entry.getIssuer(), label = entry.getLabel(),
                digits = entry.getDigits().toString(),
                timing = if (entry.isCounterBased()) entry.getCounter().toString() else entry.getPeriod().toString(),
                algorithm = entry.getAlgorithm(),
                thumbnailName = entry.getThumbnailName(),
                sshHost = connection?.host.orEmpty(), sshUser = connection?.username.orEmpty(),
                sshPort = connection?.port?.takeIf { it != 0 }?.toString().orEmpty())
        }
    }

    fun withoutSecrets(): ManualEntryInput = copy(secret = "", pin = "", publicKey = "", sshPassword = "", hiddenLabel = "",
        clearPin = false, clearSshPassword = false, clearHiddenLabel = false)
    override fun toString(): String = "ManualEntryInput(redacted)"
}
