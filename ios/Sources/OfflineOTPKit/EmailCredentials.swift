import Foundation

/// Temporary native EMAIL material/editor models. FairEmail backup transport, plaintext
/// interpretation/export and Thunderbird interchange are shared Kotlin implementations.
public enum EmailMaterial {
    public static let maxBytes = SecretLimit.email
    public static let maxCredentialChars = 16 * 1024
    public static let maxImportBytes = 8 * 1024 * 1024
    public static let secretMask = "********"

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

    public struct Detail: Equatable {
        public let label: String
        public let value: String
        public let secret: Bool

        public init(label: String, value: String, secret: Bool = false) {
            self.label = label
            self.value = value
            self.secret = secret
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

/// Typed, lossless FairEmail account/identity field mirroring `EmailFieldInput.kt` in `:core`.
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

/// Comprehensive multi-identity email editor model mirroring `EmailEditInput.kt` in `:core`.
public struct EmailEditInput: Equatable, CustomStringConvertible {
    public var issuer: String
    public var label: String
    public var hiddenLabel: String
    public var tags: String
    public var thumbnail: String
    public var account: [EmailFieldInput]
    public var identities: [[EmailFieldInput]]

    public init(
        issuer: String,
        label: String,
        hiddenLabel: String,
        tags: String,
        thumbnail: String,
        account: [EmailFieldInput],
        identities: [[EmailFieldInput]]
    ) {
        self.issuer = issuer
        self.label = label
        self.hiddenLabel = hiddenLabel
        self.tags = tags
        self.thumbnail = thumbnail
        self.account = account
        self.identities = identities
    }

    public var description: String { "EmailEditInput(redacted)" }

}

/// Masked credential-only email password/token editor model mirroring `EmailPasswordInput.kt` in `:ui-model`.
public struct EmailPasswordInput: Equatable, CustomStringConvertible {
    public var incoming: String
    public var outgoing: [String]

    public init(incoming: String = "", outgoing: [String] = []) {
        self.incoming = incoming
        self.outgoing = outgoing
    }

    public var description: String { "EmailPasswordInput(redacted)" }

}

/// Non-secret transport settings for one incoming account or SMTP identity, mirroring `EmailConnectionInput.kt`.
public struct EmailConnectionInput: Equatable, CustomStringConvertible {
    public var host: String
    public var port: String
    public var encryption: Int
    public var username: String
    public var authentication: String?

    public init(host: String, port: String, encryption: Int, username: String, authentication: String? = nil) {
        self.host = host
        self.port = port
        self.encryption = encryption
        self.username = username
        self.authentication = authentication
    }

    public var description: String { "EmailConnectionInput(redacted)" }

}

/// Sender display name and email address for one SMTP identity, mirroring `EmailIdentityInput.kt`.
public struct EmailIdentityInput: Equatable, CustomStringConvertible {
    public var name: String
    public var address: String

    public init(name: String, address: String) {
        self.name = name
        self.address = address
    }

    public var description: String { "EmailIdentityInput(redacted)" }

}

/// Newly created outgoing SMTP identity staged inside `EmailSettingsInput`.
public struct AddedEmailIdentityInput: Equatable, CustomStringConvertible {
    public var identity: EmailIdentityInput
    public var connection: EmailConnectionInput
    public var password: String

    public init(
        identity: EmailIdentityInput,
        connection: EmailConnectionInput,
        password: String = ""
    ) {
        self.identity = identity
        self.connection = connection
        self.password = password
    }

    public func withoutSecret() -> AddedEmailIdentityInput {
        AddedEmailIdentityInput(identity: identity, connection: connection, password: "")
    }

    public var description: String { "AddedEmailIdentityInput(redacted)" }

}

/// Multi-identity connection & sender settings editor model mirroring `EmailSettingsInput.kt` in `:core`.
public struct EmailSettingsInput: Equatable, CustomStringConvertible {
    public static let maxIdentities = 16

    public var protocolMode: Int
    public var incoming: EmailConnectionInput
    public var outgoing: [EmailConnectionInput]
    public var identities: [EmailIdentityInput]?
    public var accountName: String?
    public var removedIdentities: Set<Int>
    public var removableIdentities: Set<Int>
    public var primaryIdentityIndex: Int?
    public var addedIdentities: [AddedEmailIdentityInput]

    public init(
        protocolMode: Int,
        incoming: EmailConnectionInput,
        outgoing: [EmailConnectionInput],
        identities: [EmailIdentityInput]? = nil,
        accountName: String? = nil,
        removedIdentities: Set<Int> = [],
        removableIdentities: Set<Int> = [],
        primaryIdentityIndex: Int? = nil,
        addedIdentities: [AddedEmailIdentityInput] = []
    ) {
        self.protocolMode = protocolMode
        self.incoming = incoming
        self.outgoing = outgoing
        self.identities = identities
        self.accountName = accountName
        self.removedIdentities = removedIdentities
        self.removableIdentities = removableIdentities
        self.primaryIdentityIndex = primaryIdentityIndex
        self.addedIdentities = addedIdentities
    }

    public func withoutSecrets() -> EmailSettingsInput {
        var copy = self
        copy.addedIdentities = addedIdentities.map { $0.withoutSecret() }
        return copy
    }

    public var description: String { "EmailSettingsInput(redacted)" }

}
