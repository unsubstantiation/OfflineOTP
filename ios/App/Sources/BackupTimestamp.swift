import Foundation
import OfflineOTPPresentation

/// Foundation supplies the local time zone and locale-independent digits; Kotlin owns the pattern.
enum BackupTimestamp {
    static func format(_ date: Date, timeZone: TimeZone = .current) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = timeZone
        formatter.dateFormat = BackupExportNaming.shared.timestampPattern
        return formatter.string(from: date)
    }
}
