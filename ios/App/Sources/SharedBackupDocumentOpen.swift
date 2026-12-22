import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// The app-side face of the shared backup reader (`BackupDocumentOpen` in `:shared-domain`),
/// the same implementation the Android and desktop clients restore through.
///
/// Format selection, framing, the BOM strip and the authenticated open belong to shared
/// Kotlin; this file converts buffers, runs the host's SSH reader callback (a host-owned
/// reader on the JVM too), and maps the shared failure names onto the `EncryptedBackupError`
/// sentences `VaultStore` already shows. It holds no format logic and no cryptography.
enum SharedBackupDocumentOpen {
    private static let reader = IosBackupDocumentOpen()

    /// The document text for these bytes, or an error the store's catch clauses know.
    /// `format` is `"auto"` when the bytes must say what they are.
    static func open(password: String, data: Data, format: String = "auto",
                     sshBossOpen: ((String, Data) throws -> String)? = nil) throws -> String {
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, value) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        guard let result = reader.open(password: password, bytes: bytes, format: format) else {
            guard let sshBossOpen else { throw EncryptedBackupError.invalidParameters }
            return try sshBossOpen(password, data)
        }
        if let failure = result.failure { throw map(failure) }
        guard let document = result.take() else { throw EncryptedBackupError.truncated }
        return document
    }

    /// Explicit source selection: the same reader, plus the decode a restore must not skip
    /// (duplicates are refused before any entry reaches the vault).
    static func openSelected(password: String, data: Data, format: String,
                             documents: EntryDocumentAdapter,
                             sshBossOpen: ((String, Data) throws -> String)? = nil) throws -> String {
        let text = try open(password: password, data: data, format: format, sshBossOpen: sshBossOpen)
        let entries = try documents.decode(text)
        guard Set(entries).count == entries.count else { throw EncryptedBackupError.invalidParameters }
        return text
    }

    private static func map(_ failure: BackupDocumentFailure) -> EncryptedBackupError {
        switch failure {
        // One bucket in the shared reader for a wrong key and an empty password alike;
        // Android shows its password reason for both, and the store's catch clauses do too.
        case .password, .parameters: return .invalidPassword
        case .size: return .tooLarge
        case .format: return .invalidParameters
        case .framing: return .truncated
        case .text: return .invalidUTF8
        // An exported Kotlin enum is a class to Swift, so no list of cases is exhaustive.
        default: return .invalidParameters
        }
    }
}
