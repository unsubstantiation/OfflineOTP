import Foundation

/// The default name of every file the app hands to a save sheet, for Swift.
///
/// `ExportFileNames` in `:shared-domain` owns this table. This module does not link the Kotlin
/// framework — `OfflineOTPKit` predates it and stays Foundation-only on purpose — so the four names
/// are restated here rather than called, exactly as `InputPolicy` restates the Kotlin limits.
///
/// They used to be five: this app dated its FairEmail and Thunderbird exports
/// (`fairemail_backup_<stamp>.json`, `thunderbird_logins_<stamp>.csv`), named the browser CSV
/// `passwords.csv`, and prefixed the per-browser export with its dialect, while the phone and the
/// desktop proposed `fairemail-accounts.json`, `thunderbird-credentials.csv` and
/// `browser-passwords.csv`. A manual export is a file the user names in a save sheet, so no name here
/// carries a timestamp; the encrypted backup, which is written repeatedly without asking, keeps its
/// stamp in `BackupFileNames`.
///
/// `scripts/tests/test_cross_build_second_pass.py` fails if this table and the Kotlin one disagree.
public enum ExportFileNames {
    /// Browser-import CSV, whichever dialect it was written in.
    public static let browserPasswords = "browser-passwords.csv"
    /// Thunderbird's `logins.csv` shape — credentials, not only passwords.
    public static let thunderbirdCredentials = "thunderbird-credentials.csv"
    /// FairEmail accounts JSON.
    public static let fairEmailAccounts = "fairemail-accounts.json"
    /// Portable preferences JSON.
    public static let preferences = "offlineotp-preferences.json"
}
