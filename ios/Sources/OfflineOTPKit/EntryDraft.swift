import Foundation

/// Why a hand-typed entry was refused. The wording matches the shared builder's messages, so the
/// same value typed into the phone, the desktop form and this one is refused for the same reason,
/// with the same sentence.
public enum EntryDraftError: Error, Equatable {
    case kindNotOfferable
    case invalidSecret
    case digitsNotANumber
    case periodNotANumber
    case counterNotANumber
    case titleRequired
    case sshKeyRequired
    case invalidSshPort
    case invalidSshConnection

    public var message: String {
        switch self {
        case .kindNotOfferable: return "This kind of entry can only be imported"
        case .invalidSecret: return "Invalid secret"
        case .digitsNotANumber: return "Digits must be a number"
        case .periodNotANumber: return "Period must be a number"
        case .counterNotANumber: return "HOTP counter must be a number"
        case .titleRequired: return "This entry needs a title"
        case .sshKeyRequired: return "Provide a public key, a private key, or both"
        case .invalidSshPort: return "SSH port must be between 1 and 65535"
        case .invalidSshConnection: return "Invalid SSH host, user name, or password"
        }
    }
}
