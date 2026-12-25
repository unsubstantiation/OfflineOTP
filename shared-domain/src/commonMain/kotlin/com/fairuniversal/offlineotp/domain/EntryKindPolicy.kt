package com.fairuniversal.offlineotp.domain

/**
 * The entry kinds understood by the manual editor, without admitting the dedicated password,
 * archive, or email forms. The order is also the stable order used when an editor cycles types.
 * Presentation may have a narrower view (for example, notes do not have manual credential details),
 * but it must derive that view from these catalogues rather than maintaining another allowlist.
 */
object EntryKindPolicy {
    val manualCreationKinds: List<EntryRecordKind> = listOf(
        EntryRecordKind.TOTP,
        EntryRecordKind.HOTP,
        EntryRecordKind.MOTP,
        EntryRecordKind.STEAM,
        EntryRecordKind.NOTE,
        EntryRecordKind.SSH_KEY
    )

    /** OTP kinds are a subset of manual creation; notes and SSH keys never enter OTP transitions. */
    val otpKinds: List<EntryRecordKind> = manualCreationKinds.filter {
        it != EntryRecordKind.NOTE && it != EntryRecordKind.SSH_KEY
    }

    /** Manual credential details exclude notes, while SSH keys retain their key-material details. */
    val manualDetailKinds: List<EntryRecordKind> = manualCreationKinds.filter {
        it != EntryRecordKind.NOTE
    }

    val manualCreationKindNames: List<String> = manualCreationKinds.map { it.name }
    val otpKindNames: List<String> = otpKinds.map { it.name }

    private val manualCreationNameSet = manualCreationKindNames.toSet()
    private val otpNameSet = otpKindNames.toSet()
    private val manualDetailNameSet = manualDetailKinds.map { it.name }.toSet()

    fun isManualCreation(kind: String): Boolean = kind in manualCreationNameSet
    fun isOtp(kind: String): Boolean = kind in otpNameSet
    fun isManualDetail(kind: String): Boolean = kind in manualDetailNameSet

    /** Creation and same-kind edits remain valid; a kind change is OTP-only. */
    fun allowsTransition(previousKind: String?, kind: String): Boolean =
        previousKind == null || previousKind == kind || (isOtp(previousKind) && isOtp(kind))
}
