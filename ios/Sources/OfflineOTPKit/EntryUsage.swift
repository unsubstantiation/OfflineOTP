import Foundation

/// Native clock port and transitional counter vocabulary. Kotlin owns all entry mutations.
public enum EntryUsage {
    /// One step above the highest counter a client will advance to (`EntryUsage.MAX_COUNTER`).
    /// The counter chip stops here instead of overflowing into a negative value.
    public static let maxCounter: Int64 = Int64.max - 1

    /// The stamp unit both clients store: milliseconds since the epoch (`System.currentTimeMillis`).
    public static func nowMillis(_ date: Date = Date()) -> Int64 {
        Int64((date.timeIntervalSince1970 * 1000).rounded(.down))
    }

}
