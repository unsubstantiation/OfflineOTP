import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Transitional value conversion only. Kotlin owns record interpretation and token generation;
/// the app never falls back to the legacy Swift calculator on failure.
struct SharedTokenAdapter {
    private let engine = IosOtpEngine()
    func code(for entry: Entry, unixTime: Int64) throws -> String {
        guard entry.kind?.isOtp == true else { throw EntryError.notAnOtpEntry }
        let document = try SharedEntryDocumentAdapter().encode([entry])
        guard let code = engine.code(document: document, unixTime: unixTime) else {
            throw EntryError.invalidSecret
        }
        return code
    }
}
