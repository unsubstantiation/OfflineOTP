import Foundation

/// The input bounds `:core` enforces, restated for Swift.
///
/// Every number here mirrors `core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/InputPolicy.kt`
/// (plus `Constants.kt`, `BoundedInputReader.kt` and `ImageLimits.kt` in `:shared-domain`); the Python
/// guards fail when a bound drifts. A client accepting what another rejects would write a vault the
/// other cannot open, or silently drop data.
public enum InputPolicy {
    public static let maxEntries = 2000
    public static let maxJSONDepth = 32
    public static let maxTextChars = 1024
    public static let maxTags = 32
    public static let maxTagChars = 128
    public static let maxSecretBytes = 2048
    /// Mirrors `:core`'s `MAX_NOTE_CHARACTERS`; pinned by `GoldenBackupTests.swift` and the Python parity guards.
    public static let maxNoteCharacters = 200
    public static let maxDocumentBytes = 16 * 1024 * 1024
    public static let maxVaultPasswordChars = 1024
    /// The shortest password either client accepts when a vault is created (`Constants.AUTH_MIN_PASSWORD_LENGTH`).
    /// Enforced by the UIs, not by the vault engine.
    public static let minVaultPasswordChars = 6

    public static func validateText(_ value: String?, limit: Int) throws {
        guard let value else { return }
        guard value.count <= limit else { throw InputPolicyError.textTooLong }
    }
}

public enum InputPolicyError: Error, Equatable {
    case textTooLong
}
