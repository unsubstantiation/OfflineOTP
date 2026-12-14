package com.fairuniversal.offlineotp.ui.portable

/**
 * One entry, as much of it as the shared surfaces need to draw it — and nothing about how it is drawn.
 *
 * The host fills this from its own store: values, flags and indexes it already holds. Everything the
 * user sees for that entry — the action sheet, the details page, the copy pickers, the password editor,
 * the QR overlay — is built from here by [VaultOperationSurfaces], so the wording, the row order and
 * the conditions that decide which rows exist are in one place instead of once per platform. The iOS
 * host used to build all five and this is what replaced its copy of them.
 *
 * The class is deliberately mutable and defaulted rather than a long constructor: it is exported to
 * Swift, where a twenty-argument initializer is a place to make a mistake silently, while
 * `summary.kind = …` is checkable by reading. A field a host does not set stays empty, and an empty
 * value is what the surfaces treat as "this entry does not have one".
 *
 * Secret-bearing fields ([sshPrivateKey], [sshPassword], [passwordColumns] values, [emailDetails]
 * values) are only ever passed when the entry is revealed; the host decides that, because only it
 * knows whether the session still holds the key.
 */
class PortableEntrySummary {
    /** Where the entry sits in the host's list; part of every row key the host dispatches. */
    var index: Int = 0

    /** The stored kind spelling: `TOTP`, `HOTP`, `STEAM`, `MOTP`, `NOTE`, `SSH_KEY`, `PASSWORD`, `PASSWORD_ARCHIVE`, `EMAIL`. */
    var kind: String = ""
    var issuer: String = ""
    var label: String = ""
    var hiddenLabel: String = ""
    /** The entry's chosen artwork name; empty when it uses the default. */
    var thumbnail: String = ""
    var algorithm: String = ""
    var digits: Int = 0
    var counter: Long = 0
    var period: Int = 0

    /** The stored note; empty when the entry has none. */
    var note: String = ""
    /** The SSH destination line (`user@host:port`); empty when the entry has none. */
    var sshDestination: String = ""
    var sshPublicKey: String = ""
    /** Availability is sufficient for copy commands; concealed entries need not carry key material. */
    var hasSshPrivateKey: Boolean = false
    var hasSshPassword: Boolean = false
    var hasPasswordValue: Boolean = false
    var hasUsernameValue: Boolean = false
    val canCopySshPrivateKey: Boolean get() = hasSshPrivateKey || sshPrivateKey.isNotEmpty()
    val canCopySshPassword: Boolean get() = hasSshPassword || sshPassword.isNotEmpty()
    val canCopyPassword: Boolean get() = hasPasswordValue || !column("password")?.value.isNullOrEmpty()
    val canCopyUsername: Boolean get() = hasUsernameValue || !column("username")?.value.isNullOrEmpty()
    var sshPrivateKey: String = ""
    var sshPassword: String = ""

    /** Whether the session is currently showing this entry's secrets. */
    var revealed: Boolean = false
    /** Whether the host can build an otpauth payload for this entry, which is what the QR rows need. */
    var hasOtpUri: Boolean = false

    /** The account text the copy action offers; empty when there is nothing to copy. */
    var accountToCopy: String = ""
    /** Labels of the entry's copyable passwords, in the order the picker shows them. */
    var passwordChoices: List<String> = emptyList()

    /** A password entry's stored columns. Which of them are secret is decided by [VaultOperationSurfaces]. */
    var passwordColumns: List<PortableEntryColumn> = emptyList()
    /** The browser CSV dialect this password entry can be exported as; empty when it cannot. */
    var exportPasswordCsvDialect: String = ""
    /** Size of a password archive's stored bytes. */
    var archiveBytes: Int = 0
    /** True for `PASSWORD_ARCHIVE`, whose editor has no common fields. */
    var archiveMode: Boolean = false
    /** True when a password entry's columns are custom, which decides whether the common fields apply. */
    var commonPasswordEdit: Boolean = false

    /** Whether an email entry has an incoming password. */
    var emailIncomingSecret: Boolean = false
    /** Indexes of the identities that have an outgoing password; the copy picker names them by position. */
    var emailOutgoingIdentities: List<Int> = emptyList()
    /** The email entry's detail rows, already resolved by the shared credentials codec. */
    var emailDetails: List<PortableDetailRow> = emptyList()

    /** The stored column named [name], matched the way the host's own lookup did: trimmed, ignoring case. */
    fun column(name: String): PortableEntryColumn? =
        passwordColumns.firstOrNull { it.name.trim().equals(name, ignoreCase = true) }

    val isOtp: Boolean
        get() = kind == "TOTP" || kind == "HOTP" || kind == "STEAM" || kind == "MOTP"
    val isSsh: Boolean get() = kind == "SSH_KEY"
    val isNote: Boolean get() = kind == "NOTE"
    val isPassword: Boolean get() = kind == "PASSWORD"
    val isEmail: Boolean get() = kind == "EMAIL"
}

/** One stored column of a password entry: its name, which is data, and its value. */
data class PortableEntryColumn(val name: String, val value: String)
