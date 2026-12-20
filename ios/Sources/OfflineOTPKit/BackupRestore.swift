/// What a restore produced: the list to save, and how many entries the vault gained.
public struct RestorePlan: Equatable {
    public let entries: [Entry]
    /// Imported entries the vault did not already hold — what a merge reports as "N new entries".
    public let added: Int
    public init(entries: [Entry], added: Int) { self.entries = entries; self.added = added }
}

/// The words a restore uses, in one place so the same question is asked the same way as on the phone
/// and the desktop client, and so a test can pin them.
public enum BackupWording {
    public static let emptyBackup = "The backup contains no entries."
    public static let duplicateBackup =
        "The restored entries would duplicate entries already in the vault."
    public static let wrongPassword = "That password does not open this backup."
    public static let unreadableBackup = "The backup cannot be read."
}
