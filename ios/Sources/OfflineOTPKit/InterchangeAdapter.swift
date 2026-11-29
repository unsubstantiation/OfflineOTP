import Foundation

/// Production injects the shared codecs. Standalone SwiftPM retains native compatibility oracles;
/// shared failures never fall back to a different parser. Material remains local to the operation.
public struct InterchangeCsvTable: CustomStringConvertible, CustomDebugStringConvertible {
    public var description: String { "InterchangeCsvTable(redacted)" }
    public var debugDescription: String { description }
    public let columns: [String]
    public let rows: [[String]]
    public init(columns: [String], rows: [[String]]) { self.columns = columns; self.rows = rows }
}
public struct InterchangeIniSection: CustomStringConvertible, CustomDebugStringConvertible {
    public var description: String { "InterchangeIniSection(redacted)" }
    public var debugDescription: String { description }
    public let name: String
    public let fields: [String: String]
    public init(name: String, fields: [String: String]) { self.name = name; self.fields = fields }
}
public protocol MigrationBatchAuthority: AnyObject {
    var received: Int { get }
    var expected: Int { get }
    var isOpen: Bool { get }
    func add(_ payload: MigrationPayload, generation: Int, sessionReady: Bool) -> MigrationBatchStatus
    func take(generation: Int, sessionReady: Bool) -> Bool
    func cancel()
}
public protocol InterchangeAdapter {
    func browserDialect(_ columns: [String]) -> String?
    func browserHeader(_ dialect: String) -> [String]
    func browserCommonEdit(_ columns: [String]) -> Bool
    func migrationBatch(generation: Int) -> MigrationBatchAuthority
    func otpUri(_ entry: Entry) -> String?
    func otp(_ input: String) throws -> OtpUri
    func migration(_ input: String) throws -> MigrationPayload
    func csv(_ data: Data, thunderbird: Bool) throws -> InterchangeCsvTable
    func exportCsv(columns: [String], rows: [[String]]) throws -> Data
    func preferences(_ data: Data, platform: String) throws -> Data
    func linScp(_ text: String, bundle: Bool) throws -> String
    func linScpIni(_ text: String) throws -> [InterchangeIniSection]
}

/// Why an `otpauth://` link was refused. The names are the ones `OtpParseError` in `:core` reports,
/// so the same link is rejected for the same reason on all three clients.
public enum OtpParseError: String, Error, Equatable {
    case inputTooLong = "INPUT_TOO_LONG"
    case invalidUri = "INVALID_URI"
    case unsupportedType = "UNSUPPORTED_TYPE"
    case duplicateParameter = "DUPLICATE_PARAMETER"
    case missingSecret = "MISSING_SECRET"
    case invalidSecret = "INVALID_SECRET"
    case missingCounter = "MISSING_COUNTER"
    case invalidNumber = "INVALID_NUMBER"
    case invalidParameters = "INVALID_PARAMETERS"
    case invalidAlgorithm = "INVALID_ALGORITHM"
    case textTooLong = "TEXT_TOO_LONG"
    case tooManyTags = "TOO_MANY_TAGS"

    /// A sentence for the form. It never repeats the user's input back, so a wrong link cannot put a
    /// secret on screen next to an error.
    public var message: String {
        switch self {
        case .inputTooLong, .invalidUri:
            return "That is not a valid otpauth:// link."
        case .unsupportedType:
            return "That link is not for a TOTP, HOTP, Steam or mOTP account."
        case .duplicateParameter:
            return "That link sets the same parameter twice."
        case .missingSecret, .invalidSecret:
            return "That link has no usable secret."
        case .missingCounter:
            return "A counter-based link needs a counter."
        case .invalidNumber, .invalidParameters:
            return "That link has an invalid period, digit count or counter."
        case .invalidAlgorithm:
            return "That link uses an unsupported hash algorithm."
        case .textTooLong, .tooManyTags:
            return "That link carries too much text or too many tags."
        }
    }
}


/// Transitional parsed-value DTO. No native URI parser or serializer.
public struct OtpUri: Equatable {
    public init(kind: EntryKind, secret: [UInt8], period: Int, digits: Int, counter: Int64,
                issuer: String, label: String, algorithm: OtpHashAlgorithm, tags: [String]) {
        self.kind = kind; self.secret = secret; self.period = period; self.digits = digits
        self.counter = counter; self.issuer = issuer; self.label = label; self.algorithm = algorithm; self.tags = tags
    }

    public let kind: EntryKind
    /// The seed. For mOTP this is the UTF-8 of the hexadecimal text, as `:core` stores it.
    public let secret: [UInt8]
    public let period: Int
    public let digits: Int
    public let counter: Int64
    public let issuer: String
    public let label: String
    public let algorithm: OtpHashAlgorithm
    public let tags: [String]

}

/// Transitional result DTO; classification and parsing are shared Kotlin operations.
public enum QrPayload: Equatable {
    case otp(OtpUri)
    case migration
    case invalid(String)
    case unrecognized
}
