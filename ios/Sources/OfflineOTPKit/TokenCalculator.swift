import Foundation

/// The hash an entry uses for the HMAC half of its token; the stored spelling is an enum name.
/// Shared Kotlin owns token generation.
public enum EntryRecordAlgorithm: String, CaseIterable, Equatable {
    case sha1 = "SHA1"
    case sha256 = "SHA256"
    case sha512 = "SHA512"
}
