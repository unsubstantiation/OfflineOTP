import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Value conversion only. Kotlin owns record interpretation and token generation.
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
