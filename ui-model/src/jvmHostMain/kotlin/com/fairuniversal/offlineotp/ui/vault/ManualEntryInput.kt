package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryDraft
import com.fairuniversal.offlineotp.domain.EntryDraftEditPolicy
import com.fairuniversal.offlineotp.Utilities.SshConnection
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog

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
    fun build(existing: Entry? = null): Entry {
        require(type in EntryDraft.offerableTypes())
        require(thumbnailName == null || thumbnailName in ThumbnailCatalog.NAMES || thumbnailName == existing?.getThumbnailName()) { "Unknown thumbnail" }
        require(EntryDraftEditPolicy.permits(existing?.getType()?.name, type.name, secret,
            clearPin, pin, clearSshPassword, sshPassword, clearHiddenLabel, hiddenLabel)) { "Invalid edit" }
        val entered = EntryDraft.sanitizeSecret(type, secret)
        val material = EntryDraftEditPolicy.materialPlan(existing?.getType()?.name, type.name,
            entered.isEmpty(), entered.isEmpty(), publicKey.isEmpty(), pin.isEmpty(),
            sshPassword.isEmpty(), hiddenLabel.isEmpty(), clearPin, clearSshPassword, clearHiddenLabel)
        // Resolve previous material only if the common plan asks for it. The plan stores no secrets.
        val priorKeys by lazy { existing?.takeIf { it.isSshKey() }?.getSshKeys() }
        val resolvedSecret = material.secret.resolve(entered) {
            when (type) {
                Entry.OTPType.NOTE -> existing?.getNote().orEmpty()
                Entry.OTPType.SSH_KEY -> priorKeys?.privateKey.orEmpty()
                else -> existing?.getSecretEncoded().orEmpty()
            }
        }
        val parameters = EntryDraftEditPolicy.parameters(type.name, existing == null, digits, timing, algorithm.name)
        return EntryDraft.create(
            type, issuer, label, resolvedSecret,
            parameters.digits, parameters.timing, TokenCalculator.HashAlgorithm.valueOf(parameters.algorithm),
            pin = material.pin.resolve(pin) { existing?.getPin().orEmpty() },
            publicKey = material.publicKey.resolve(publicKey) { priorKeys?.publicKey.orEmpty() },
            sshConnection = if (type == Entry.OTPType.SSH_KEY)
                SshConnection.of(sshHost, SshConnection.port(sshPort), sshUser,
                    material.sshPassword.resolve(sshPassword) { existing?.getSshConnection()?.password.orEmpty() }) else null,
            hiddenLabel = material.hiddenLabel.resolve(hiddenLabel) { existing?.getHiddenLabel().orEmpty() }, newEntry = existing == null
        ).also { replacement ->
            if (existing != null) {
                replacement.preserveExtensionFieldsFrom(existing)
                replacement.setDetailsVisible(existing.areDetailsVisible())
                replacement.setLastUsed(existing.getLastUsed())
                replacement.setUsedFrequency(existing.getUsedFrequency())
                replacement.setThumbnailName(existing.getThumbnailName())
            }
            thumbnailName?.let { replacement.setThumbnailName(it) }
        }
    }

    companion object {
        val otpTypes = listOf(Entry.OTPType.TOTP, Entry.OTPType.HOTP, Entry.OTPType.STEAM, Entry.OTPType.MOTP)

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
            require(entry.getType() in EntryDraft.offerableTypes())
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
