import Foundation

/// The hash an entry uses for the HMAC half of its token; the stored spelling is an enum name.
public enum OtpHashAlgorithm: String, CaseIterable, Equatable {
    case sha1 = "SHA1"
    case sha256 = "SHA256"
    case sha512 = "SHA512"
}

/// Transitional token vocabulary only. Shared Kotlin owns token generation.
public enum TokenCalculator {
    public static let totpDefaultPeriod = 30
    public static let totpDefaultDigits = 6
    public static let hotpInitialCounter: Int64 = 1
    public static let steamDefaultDigits = 5
    /// mOTP rolls over every 10 seconds, independent of the period stored on the entry.
    public static let motpStepSeconds: Int64 = 10

    /// Steam's token alphabet, in mapping order; no vowels and no `L`, so a code cannot be misread.
    public static let steamAlphabet = Array("23456789BCDFGHJKMNPQRTVWXY")

}

public enum TokenError: Error, Equatable {
    case invalidSecret
}
