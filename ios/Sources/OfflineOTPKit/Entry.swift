import Foundation

/// An entry kind as stored in the `type` field. The stored spelling is part of the format.
public enum EntryKind: String, CaseIterable, Equatable {
    case totp = "TOTP"
    case hotp = "HOTP"
    case motp = "MOTP"
    case steam = "STEAM"
    case note = "NOTE"
    case sshKey = "SSH_KEY"
    case password = "PASSWORD"
    case passwordArchive = "PASSWORD_ARCHIVE"
    case email = "EMAIL"

    /// Kinds whose seed is an OTP seed this client can generate codes from.
    public var isOtp: Bool {
        switch self {
        case .totp, .hotp, .motp, .steam: return true
        case .note, .sshKey, .password, .passwordArchive, .email: return false
        }
    }
}

/// Per-kind seed limits, mirroring `EntryJson`'s choice of limit: the framed kinds carry much more
/// material than an OTP seed, and applying one limit to all of them would either reject a real SSH
/// key or let an oversized OTP seed through.
public enum SecretLimit {
    public static let otp = InputPolicy.maxSecretBytes
    public static let sshKey = 2 * (32 * 1024) + 8
    public static let password = 4 * 1024 * 1024
    public static let email = 128 * 1024

}

/// Read-only projection of the authoritative shared Kotlin model. No native field defaults.
public protocol EntryModelView {
    var kindName: String { get }
    var algorithmName: String { get }
    var digits: Int { get }
    var period: Int { get }
    var counter: Int64 { get }
    var issuer: String { get }
    var label: String { get }
    var hiddenLabel: String { get }
    var thumbnail: String { get }
    var pin: String { get }
    var tags: [String] { get }
    var lastUsed: Int64 { get }
    var usedFrequency: Int64 { get }
    var detailsVisible: Bool { get }
    var encodedPayload: String { get }
    var recordJson: String { get }
    var accountHash: Int { get }
    func sameAccount(_ other: EntryModelView) -> Bool
    var sshHost: String? { get }
    var sshPort: Int? { get }
    var sshUsername: String? { get }
    var sshPassword: String? { get }
    var noteText: String? { get }
    var rawSecretText: String? { get }
    var extensionFieldsJson: [String: String] { get }
    func payloadBytes() -> [UInt8]
}

/// Transitional host handle only. Kotlin owns validation, identity, typed values and serialization.
public struct Entry: Equatable, Hashable, CustomStringConvertible {
    private let model: EntryModelView
    private let credentialProjection: EntryCredentialProjection
    /// Compatibility view only. Never used to reconstruct the persisted record.
    public let fields: [String: JSONValue]
    public init(model: EntryModelView, fields: [String: JSONValue], credentialProjection: EntryCredentialProjection) {
        self.model = model; self.fields = fields; self.credentialProjection = credentialProjection
    }
    public var kind: EntryKind? { EntryKind(rawValue: model.kindName) }
    public var algorithm: OtpHashAlgorithm { OtpHashAlgorithm(rawValue: model.algorithmName)! }
    public var secretBase32: String? { model.encodedPayload }
    public var secretBytes: [UInt8]? { model.payloadBytes() }
    public var digits: Int { model.digits }
    public var period: Int { model.period }
    public var counter: Int64 { model.counter }
    public var issuer: String { model.issuer }
    public var label: String { model.label }
    public var hiddenLabel: String { model.hiddenLabel }
    public var thumbnail: String { model.thumbnail }
    public var pin: String { model.pin }
    public var tags: [String] { model.tags }
    public var lastUsed: Int64 { model.lastUsed }
    public var usedFrequency: Int64 { model.usedFrequency }
    public var detailsVisible: Bool { model.detailsVisible }
    public var sshHost: String? { model.sshHost }
    public var sshPort: Int? { model.sshPort }
    public var sshUsername: String? { model.sshUsername }
    public var sshPassword: String? { model.sshPassword }
    public var noteText: String? { model.noteText }
    public var rawSecretText: String? { model.rawSecretText }
    public var validatedExtensionFields: [String: String] { model.extensionFieldsJson }
    public var accountToCopy: String { credentialProjection.accountToCopy }
    public var passwordChoicesToCopy: [(label: String, secret: String)] { credentialProjection.passwordChoices }
    public var passwordArchiveBytes: Data? { kind == .passwordArchive ? Data(model.payloadBytes()) : nil }
    public func passwordFields() throws -> PasswordMaterial.Fields {
        guard let fields = credentialProjection.passwordFields else { throw EntryError.invalidSecret }; return fields
    }
    public func emailAccount() throws -> EmailMaterial.Account {
        guard let account = credentialProjection.emailAccount else { throw EntryError.invalidSecret }; return account
    }
    public static func == (lhs: Entry, rhs: Entry) -> Bool { lhs.model.sameAccount(rhs.model) }
    public func hash(into hasher: inout Hasher) { hasher.combine(model.accountHash) }
    public func compact() -> String { model.recordJson }
    public var description: String { "Entry(redacted)" }
    public static let motpNoPinCode = "PINREQ"

}

public enum EntryError: Error, Equatable {
    case notAnObject
    case missingSecret
    case invalidSecret
    case unsupportedKind
    case missingCounter
    case invalidParameters
    case invalidNote
    case tooManyTags
    case notAnOtpEntry
}
