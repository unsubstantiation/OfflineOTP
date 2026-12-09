import Foundation

/// Native clock port and transitional counter vocabulary. Kotlin owns all entry mutations.
public enum EntryUsage {
    /// The stamp unit both clients store: milliseconds since the epoch (`System.currentTimeMillis`).
    public static func nowMillis(_ date: Date = Date()) -> Int64 {
        Int64((date.timeIntervalSince1970 * 1000).rounded(.down))
    }

}
