package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.ui.portable.PortableCardDetail
import com.fairuniversal.offlineotp.ui.portable.VaultCardContent
import com.fairuniversal.offlineotp.ui.portable.VaultCardPolicy
import com.fairuniversal.offlineotp.View.EntryListPresentation

/**
 * Builds one [VaultCardState] from one borrowed entry.
 *
 * [VaultProjection] uses this to turn a whole frame at once. The rules live here once: which code a
 * row shows, how it is grouped, whether the step is running out, and which artwork identifies it.
 *
 * The clock is an argument, so the same row shows the same second whether it was reached through a
 * frame or through a paint, and a test can pin it.
 *
 * This reads the token the entry has already cached and never computes one: the entry is borrowed,
 * not owned. A host with a tick refreshes tokens there (as the desktop vault state and the Android
 * adapter do) and [VaultProjection] refreshes for the frame it is building; painting must not, or a
 * repaint could block the UI thread on a slow token calculation.
 */
object VaultCards {

    /** Whether [entry] carries a one-time code at all, as opposed to content shown on demand. */
    fun hasCode(entry: Entry): Boolean = VaultCardPolicy.isOtp(entry.getType().name)

    /** The shared rule for which tab an entry belongs to, and therefore how its card is drawn. */
    fun kindOf(entry: Entry): VaultEntryKind = when (EntryListPresentation.categoryOf(entry)) {
        EntryListPresentation.Category.OTP -> VaultEntryKind.OTP
        EntryListPresentation.Category.NOTES -> VaultEntryKind.NOTES
        EntryListPresentation.Category.SSH_KEYS -> VaultEntryKind.SSH_KEYS
        EntryListPresentation.Category.PASSWORDS -> VaultEntryKind.PASSWORDS
        EntryListPresentation.Category.EMAILS -> VaultEntryKind.EMAILS
    }

    /**
     * One row at [nowMillis].
     *
     * Whether the row is revealed is the entry's own `details_visible`, the one place any host keeps
     * it. A concealed row carries its identity and the mask of its code and nothing else, so no value
     * the user has hidden is in the frame at all.
     */
    fun of(
        entry: Entry,
        nowMillis: Long,
        appearance: VaultAppearance = VaultAppearance()
    ): VaultCardState {
        val revealed = entry.areDetailsVisible()
        val kind = kindOf(entry)
        val hasCode = hasCode(entry)
        val nativeKind = entry.getType().name
        val pinRequired = VaultCardPolicy.pinRequired(nativeKind, entry.getPin().isNotEmpty())
        val rawToken = if (hasCode && !pinRequired) entry.getCurrentOTP().orEmpty() else ""
        val token = if (rawToken.isEmpty()) null else TokenDisplay.group(rawToken, appearance.groupTokens, appearance.tokenGroupSize)
        if (!revealed) return VaultCardState(
            id = entry.getListId(),
            kind = kind,
            issuer = if (appearance.showIssuer) entry.getIssuer() else "",
            label = entry.getLabel(),
            thumbnailName = if (appearance.showIssuer) entry.getThumbnailName() else "",
            token = token?.let(VaultCardContent::mask)
        )
        // Only a time-based code has a step to count down; an HOTP entry keeps a period field but
        // never expires.
        val stepSeconds = if (hasCode && !pinRequired && entry.isTimeBased()) entry.getTokenStepSeconds() else 0
        val remaining = if (stepSeconds > 0) TokenDisplay.remainingSeconds(stepSeconds, nowMillis) else null
        return VaultCardState(
            id = entry.getListId(),
            kind = kind,
            issuer = entry.getIssuer(),
            label = entry.getLabel(),
            thumbnailName = entry.getThumbnailName(),
            token = token,
            previousToken = if (token != null && VaultCardPolicy.previousAllowed(nativeKind, appearance.showPreviousToken, true)) {
                entry.getPrevOTP()?.takeIf { it.isNotEmpty() }
                    ?.let { TokenDisplay.group(it, appearance.groupTokens, appearance.tokenGroupSize) }
            } else {
                null
            },
            counter = if (entry.isCounterBased()) entry.getCounter() else null,
            showCountdown = VaultCardPolicy.showCountdown(nativeKind, entry.getPeriod(), appearance.showIndividualCountdowns),
            customPeriodSeconds = if (VaultCardPolicy.customPeriod(nativeKind, entry.getPeriod())) entry.getTokenStepSeconds() else null,
            remainingSeconds = remaining,
            progress = if (remaining != null) TokenDisplay.progress(stepSeconds, nowMillis) else null,
            expiring = remaining != null && remaining <= appearance.expiringSeconds,
            revealed = true,
            revealedContent = revealedContent(entry, kind),
            detailLabel = detailLabel(entry).ifEmpty { null },
            pinRequired = pinRequired,
            // What a revealed row may put on the clipboard is one rule here, not a host copy:
            // a code copies its token, a note copies its body, an SSH row copies its material.
            copyable = VaultCardPolicy.copyable(nativeKind, token != null, entry.hasCopyableToken(),
                noteAvailable = entry.isNote() && entry.getNote().isNotEmpty(),
                sshMaterialAvailable = entry.isSshKey() && runCatching {
                    entry.getSshKeys().let { it.publicKey.isNotBlank() || it.privateKey.isNotBlank() }
                }.getOrDefault(false)),
            // A revealed password row opens the structured editor only where the shared editor
            // understands its columns, so both hosts show the same command.
            canEditPassword = PasswordEntryInput.supports(entry) || PasswordEntryInput.supportsAny(entry),
            canCopyAccount = entry.hasCopyableAccount(),
            canCopyPassword = entry.hasCopyablePassword()
        )
    }

    /**
     * The auxiliary line a revealed row may print under its title: the entry's own hidden label, or
     * for an SSH key the connection summary. Empty when the row has neither, so a card shows nothing
     * rather than an empty strip.
     */
    fun detailLabel(entry: Entry): String = PortableCardDetail.detailLabel(
        entry.getHiddenLabel(),
        if (entry.isSshKey()) runCatching { entry.getSshConnection()?.summary().orEmpty() }.getOrDefault("") else ""
    )

    /**
     * The one non-code line a revealed card may print. Only public-facing metadata is used: a note
     * body, the account's mail address, the public half of an SSH key, or a password entry's site.
     * A password entry's stored columns are named, never valued, so an unrecognized export cannot
     * leak a password into the list.
     */
    fun revealedContent(entry: Entry, kind: VaultEntryKind): String? = when (kind) {
        VaultEntryKind.NOTES -> entry.getNote()
        VaultEntryKind.EMAILS -> entry.getEmailAccount().let { account ->
            PortableCardDetail.emailContent(account.address, account.name)
        }
        VaultEntryKind.SSH_KEYS -> PortableCardDetail.sshContent(entry.getSshKeys().publicKey)
        VaultEntryKind.PASSWORDS -> if (entry.isPasswordArchive()) {
            PortableCardDetail.archiveContent(entry.getSecretSize())
        } else {
            entry.getPasswordFields().let { fields ->
                PortableCardDetail.passwordContent(
                    fields.value("url"), fields.value("host"), fields.value("site"),
                    fields.columns().joinToString(", ")
                )
            }
        }
        VaultEntryKind.OTP -> null
    }
}
