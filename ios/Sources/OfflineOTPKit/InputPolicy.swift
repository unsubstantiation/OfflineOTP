import Foundation

/// Portable input bounds owned by `:shared-domain`, mirrored here for the standalone Swift package.
///
/// The app host uses `PortableInputLimits` from Kotlin directly. `OfflineOTPKit` does not link
/// that framework, so the Python parity guards compare these
/// values with `PortableInputLimits.kt` and the other shared policy sources. A client accepting what
/// another rejects could write a vault the other cannot open, or silently drop data.
public enum InputPolicy {
    public static let maxEntries = 2000
    public static let maxJSONDepth = 32
    public static let maxTextChars = 1024
    public static let maxSecretBytes = 2048
    /// Mirrors `PortableInputLimits.MAX_NOTE_CHARACTERS`; pinned by the golden backup and parity tests.
    public static let maxNoteCharacters = 200
    public static let maxDocumentBytes = 16 * 1024 * 1024
    public static let maxVaultPasswordChars = maxTextChars
    /// The shortest password either client accepts when a vault is created (`Constants.AUTH_MIN_PASSWORD_LENGTH`).
    /// Enforced by the UIs, not by the vault engine.
    public static let minVaultPasswordChars = 8

    public static func validateText(_ value: String?, limit: Int) throws {
        guard let value else { return }
        guard value.utf16.count <= limit else { throw InputPolicyError.textTooLong }
    }
}

public enum InputPolicyError: Error, Equatable {
    case textTooLong
}
