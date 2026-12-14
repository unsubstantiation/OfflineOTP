package com.fairuniversal.offlineotp.ui.portable

/**
 * The numbers and the labels the four export surfaces show, as a host measured them.
 *
 * Nothing here is a format decision: the host reads its own store, counts what it found and names
 * the entries; [VaultExportSurfaces] decides which rows exist, in what order, and what they say.
 */
class PortableExportSummary {
    // ---- browser password export
    var foreignPasswords: Int = 0
    var archives: Int = 0
    var passwordGroups: List<PortableExportGroup> = emptyList()

    // ---- password-archive export
    /** The archive entries the user can pick, in the order the host stores them. */
    var archiveCandidates: List<PortableExportCandidate> = emptyList()

    // ---- preferences import preview
    /** How many settings the file would apply, and how many it would skip, once inspected. */
    var preferencesApplied: Int = 0
    var preferencesSkipped: Int = 0
    /** Native decoding supplies failure metadata; common surfaces own the recovery wording. */
    var preferencesFailure: PreferencesImportFailure? = null
    var preferencesSourcePlatform: String = ""
    var preferencesTargetPlatform: String = ""
}

/** One browser dialect's worth of plaintext records. */
class PortableExportGroup(val dialect: String, val records: Int)

/** One entry the user can pick to export. */
class PortableExportCandidate(val index: Int, val name: String)
