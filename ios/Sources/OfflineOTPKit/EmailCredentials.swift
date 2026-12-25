import Foundation

/// Temporary native EMAIL material/editor models. FairEmail backup transport, plaintext
/// interpretation/export and Thunderbird interchange are shared Kotlin implementations.
public enum EmailMaterial {
    public static let maxBytes = SecretLimit.email

    public struct Account: Equatable, CustomStringConvertible {
        public let account: [String: JSONValue]
        public let identities: [[String: JSONValue]]

        public init(account: [String: JSONValue], identities: [[String: JSONValue]], name: String, address: String) {
            self.account = account
            self.identities = identities
            self.name = name; self.address = address
        }

        public var identity: [String: JSONValue] { identities[0] }

        public let name: String
        public let address: String

        public var description: String {
            "EmailAccount(redacted)"
        }
    }

}

public enum EmailCredentialError: Error, Equatable {
    case invalidAccount
    case invalidBackup
    case passwordRequired
    case decryptionFailed
    case invalidThunderbirdCsv
    case noExportableAccounts
    case tooLarge
}

/// Typed, lossless FairEmail account/identity field mirroring `EmailFieldInput.kt` in `:jvm-adapters`.
public struct EmailFieldInput: Equatable, CustomStringConvertible {
    public enum Kind: String, Equatable {
        case text = "TEXT"
        case number = "NUMBER"
        case boolean = "BOOLEAN"
        case object = "OBJECT"
        case array = "ARRAY"
        case null = "NULL"
    }

    public let name: String
    public var value: String
    public let kind: Kind

    public init(name: String, value: String, kind: Kind) {
        self.name = name
        self.value = value
        self.kind = kind
    }

    public var description: String { "EmailFieldInput(redacted)" }

}

/// Comprehensive multi-identity email editor model mirroring `EmailEditInput.kt` in `:jvm-adapters`.
public struct EmailEditInput: Equatable, CustomStringConvertible {
    public var issuer: String
    public var label: String
    public var hiddenLabel: String
    public var thumbnail: String
    public var account: [EmailFieldInput]
    public var identities: [[EmailFieldInput]]

    public init(
        issuer: String,
        label: String,
        hiddenLabel: String,
        thumbnail: String,
        account: [EmailFieldInput],
        identities: [[EmailFieldInput]]
    ) {
        self.issuer = issuer
        self.label = label
        self.hiddenLabel = hiddenLabel
        self.thumbnail = thumbnail
        self.account = account
        self.identities = identities
    }

    public var description: String { "EmailEditInput(redacted)" }

}

/// Masked credential-only email password/token editor model mirroring `EmailPasswordInput.kt` in `:jvm-adapters`.
public struct EmailPasswordInput: Equatable, CustomStringConvertible {
    public var incoming: String
    public var outgoing: [String]

    public init(incoming: String = "", outgoing: [String] = []) {
        self.incoming = incoming
        self.outgoing = outgoing
    }

    public var description: String { "EmailPasswordInput(redacted)" }

}
