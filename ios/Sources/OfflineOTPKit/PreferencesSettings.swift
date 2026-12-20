import Foundation

/// Temporary settings-port vocabulary and key names. Interchange policy lives in Kotlin.
public enum PreferencesExport {

    public static let format = "offlineotp.preferences"
    public static let version = 1

    public enum Kind: String {
        case boolean = "BOOLEAN"
        case integer = "INTEGER"
        case string = "STRING"
        case stringSet = "STRING_SET"
        case secret = "SECRET"
        case deviceBound = "DEVICE_BOUND"
    }

    public struct Setting: Equatable {
        public let key: String
        public let kind: Kind

        public init(key: String, kind: Kind) {
            self.key = key
            self.kind = kind
        }
    }

    /// One typed preference value. `customStringConvertible` never prints a value.
    public enum Value: Equatable, CustomStringConvertible {
        case boolean(Bool)
        case integer(Int)
        case text(String)
        case textSet([String])

        public var description: String {
            switch self {
            case .boolean(let value): return "boolean(\(value))"
            case .integer(let value): return "integer(\(value))"
            case .text(let value): return "text(\(value.count) chars)"
            case .textSet(let values): return "textSet(\(values.count) values)"
            }
        }
    }

    /// The platform side of the exchange: a flat key/value store, plus how to store the two kinds.
    public protocol SettingsPort {
        func storedKeys() -> Set<String>
        func read(_ key: String) -> Value?
        func write(_ key: String, _ value: Value)
    }

    /// Native persistent stores commit a validated import in one operation and report IO failure.
    public protocol AtomicSettingsPort: SettingsPort {
        func writeBatch(_ values: [String: Value]) throws
    }

    public struct Export {
        public init(bytes: Data, keysWritten: Int, skipped: [String], includesSecrets: Bool) { self.bytes = bytes; self.keysWritten = keysWritten; self.skipped = skipped; self.includesSecrets = includesSecrets }
        public let bytes: Data
        public let keysWritten: Int
        public let skipped: [String]
        /// Always false on this client: it stores no backup password to carry.
        public let includesSecrets: Bool
    }

    public struct Import {
        public init(applied: Int, unknownKeys: [String], refusedKeys: [String], includesSecrets: Bool) { self.applied = applied; self.unknownKeys = unknownKeys; self.refusedKeys = refusedKeys; self.includesSecrets = includesSecrets }
        public let applied: Int
        public let unknownKeys: [String]
        public let refusedKeys: [String]
        public let includesSecrets: Bool
    }

    public enum PreferencesError: Error, Equatable, CustomStringConvertible {
        case invalidSize
        case invalidEncoding
        case invalidDocument
        case unsupportedVersion
        case missingSettings
        case tooManyKeys
        case typeMismatch(String)
        case wrongPlatform(source: String, target: String)

        public var description: String {
            switch self {
            case .invalidSize: return "the file is empty or too large"
            case .invalidEncoding: return "the file is not UTF-8"
            case .invalidDocument: return "the file is not a preferences document"
            case .unsupportedVersion: return "the file was written by an unsupported version"
            case .missingSettings: return "the file has no settings"
            case .tooManyKeys: return "the file has too many settings"
            case .typeMismatch(let key): return "\(key) has the wrong type"
            case .wrongPlatform(let source, let target):
                return "preferences for \(source) cannot be applied to \(target)"
            }
        }
    }

}
