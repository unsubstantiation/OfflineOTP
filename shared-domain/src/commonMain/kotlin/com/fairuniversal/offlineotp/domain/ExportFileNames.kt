package com.fairuniversal.offlineotp.domain

/**
 * The default name of every file the app hands to a save sheet.
 *
 * The *format* of these exports is a platform's business — the browser CSV carries the dialect its
 * exporter wrote, the FairEmail JSON its own schema — but the *name* is not: it is the string a user
 * recognises in a folder listing, and the three builds were proposing five answers between them
 * (`passwords.csv`, `browser-passwords.csv`, `thunderbird-credentials.csv`,
 * `thunderbird-passwords.csv`, `thunderbird_logins_<stamp>.csv`, plus `fairemail-accounts.json`
 * against `fairemail_backup_<stamp>.json`). Two of them named the same export differently on two
 * builds, so a user looking for the file the phone wrote did not find it under the desktop's name.
 *
 * None of these carries a timestamp. A plaintext export is a one-off transfer the user performs and
 * then names in a save sheet, on every build; the file that is written repeatedly without asking —
 * the encrypted backup — keeps its stamp through `BackupFileNames`, which is where overwrite
 * protection belongs.
 *
 * `:ui-contract` mirrors two of these rather than depending on this module (it states no engine
 * dependency on purpose). iOS reads this object through Kotlin/Native.
 */
object ExportFileNames {
    /** Browser-import CSV, whichever dialect it was written in. */
    const val BROWSER_PASSWORDS = "browser-passwords.csv"

    /** Thunderbird's `logins.csv` shape — credentials, not only passwords. */
    const val THUNDERBIRD_CREDENTIALS = "thunderbird-credentials.csv"

    /** FairEmail accounts JSON. */
    const val FAIR_EMAIL_ACCOUNTS = "fairemail-accounts.json"

    /** Portable preferences JSON, from the settings page and the vault's tools. */
    const val PREFERENCES = "offlineotp-preferences.json"

    // Instance properties expose the same constants to the Swift host.
    val browserPasswords: String get() = BROWSER_PASSWORDS
    val thunderbirdCredentials: String get() = THUNDERBIRD_CREDENTIALS
    val fairEmailAccounts: String get() = FAIR_EMAIL_ACCOUNTS
}
