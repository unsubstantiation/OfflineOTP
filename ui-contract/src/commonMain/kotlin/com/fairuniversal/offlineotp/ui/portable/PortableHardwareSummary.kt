package com.fairuniversal.offlineotp.ui.portable

/** Shared removal lifecycle; status text is never used to infer whether deletion completed. */
enum class PortableHardwareRemovalPhase { CONFIRM, REMOVING, REMOVED, FAILED }

/**
 * What a host knows about the security key in front of the user, and nothing about how it is drawn.
 *
 * The hardware screens were the last family of surfaces each host built for itself: iOS in Swift,
 * Android and the desktop in their own dialogs. [VaultHardwareSurfaces] owns the rows now, and this
 * is what a host fills from its own reader — transport availability, whether an operation is running,
 * the typed PIN, the status line the reader produced. No key, credential or account secret goes in
 * here beyond what a code row already shows on screen.
 */
class PortableHardwareSummary {
    /** The host's own capability flags: whether this device can read a key over NFC and over USB. */
    var supportedNfc: Boolean = false
    var supportedUsb: Boolean = false
    /** Whether this host offers a device capability summary in the idle status area. */
    var showTransportAvailability: Boolean = false

    /** True while the host's reader is running; every row that starts an operation is disabled. */
    var busy: Boolean = false

    /** Common command stages; terminal results never silently re-enable a hardware write. */
    var enrollmentPhase: HardwareEnrollmentStage = HardwareEnrollmentStage.INPUT
    var copyPhase: HardwareSeedCopyStage = HardwareSeedCopyStage.SELECT

    /** Native operation outcome, reset only when opening a fresh removal operation. */
    var removalPhase: PortableHardwareRemovalPhase = PortableHardwareRemovalPhase.CONFIRM

    /** The FIDO PIN the user typed for this enrollment; empty means user verification on the key. */
    var fidoPin: String = ""

    /** The reader's own progress line ("Hold the key to the phone…"), empty when there is none. */
    var transportStatus: String = ""

    /** The reader's failure line, empty when the last operation succeeded or none ran. */
    var message: String = ""

    /** Common composition, separate from native transport progress or protocol diagnostics. */
    fun status(words: VaultHardwareStrings): String {
        val availability = if (showTransportAvailability)
            words.transportAvailability(supportedNfc, supportedUsb) else ""
        return listOf(availability, transportStatus, message).filter { it.isNotBlank() }.joinToString(" ")
    }

    // ---- copying one vault account's seed to the key

    /** The vault entry the user picked to copy, or -1 while the picker is showing. */
    var copyIndex: Int = -1
    /** The picked entry's display name; empty while the picker is showing. */
    var copyName: String = ""
    /** The entries this vault can send to a key, already filtered by the host's own policy. */
    var copyCandidates: List<PortableHardwareCandidate> = emptyList()
    /** The OATH password typed for this copy. */
    var copyPassword: String = ""
    /** Whether the copied credential should require a touch for each code. */
    var copyTouch: Boolean = true
    /** The user's explicit authorization to send this seed to the key. */
    var copyConsent: Boolean = false

    // ---- the accounts the key is holding

    var oathPassword: String = ""
    var counterConsent: Boolean = false
    var accounts: List<PortableHardwareAccount> = emptyList()
    /** The account whose rename is being confirmed, or -1; the typed names and the typed word. */
    var renameIndex: Int = -1
    var renameIssuer: String = ""
    var renameName: String = ""
    var renameConfirmation: String = ""
    /** The account whose deletion is being confirmed, or -1, and the typed word. */
    var deleteIndex: Int = -1
    var deleteConfirmation: String = ""
    /** The calculated code and the word the user must type to rename or delete. */
    var code: String = ""
}

/** One vault entry the host may send to a key. */
class PortableHardwareCandidate(val index: Int, val name: String)

/**
 * One account the key itself is holding.
 *
 * [counterBased] is the key's own report (HOTP advances its counter); [canRename] is whether the
 * key's ID is canonical enough for the rename command the host implements.
 */
class PortableHardwareAccount(
    val label: String,
    val counterBased: Boolean,
    val canRename: Boolean
)

/** Presentation admission only. Hosts must still validate session, device and credential identity
 * immediately before effects; a rendered enabled row is never authorization to use a key.
 * Busy is row-scoped so the shared surface's close/cancel action remains available.
 */
object HardwareInteractionPolicy {
    fun canCopy(busy: Boolean, selected: Boolean, consent: Boolean, supported: Boolean): Boolean =
        !busy && selected && consent && supported

    fun canCalculate(busy: Boolean, counterBased: Boolean, counterConsent: Boolean): Boolean =
        !busy && (!counterBased || counterConsent)

    fun canRename(busy: Boolean, capable: Boolean, name: String, confirmation: String): Boolean =
        !busy && capable && name.isNotEmpty() && confirmation == "RENAME"

    fun canDelete(busy: Boolean, confirmation: String): Boolean =
        !busy && confirmation == "DELETE"
}
