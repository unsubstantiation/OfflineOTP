import Foundation
import OfflineOTPPresentation

/// Which sensor the device uses for the quick unlock. Only ever used for wording: the decision the
/// system makes is the same one either way.
public enum BiometryKind: Equatable {
    case faceID
    case touchID
    case opticID
    /// The device has a biometric sensor of a kind this build does not name.
    case other

    /// The name Apple gives it, in the sentence the person reads.
    public var title: String {
        switch self {
        case .faceID: return "Face ID"
        case .touchID: return "Touch ID"
        case .opticID: return "Optic ID"
        case .other: return "Biometrics"
        }
    }

    /// The SF Symbol the interface draws for it, so the lock screen shows a face on a phone with a
    /// face sensor and a fingerprint on one with a fingerprint sensor.
    public var symbol: String {
        switch self {
        case .faceID: return "faceid"
        case .touchID: return "touchid"
        case .opticID: return "opticid"
        case .other: return "touchid"
        }
    }
}

/// Whether the quick unlock can be offered, and why not when it cannot.
public enum BiometryAvailability: Equatable {
    case available(BiometryKind)
    /// The sensor is there but this device has no enrolled face or finger.
    case notEnrolled(BiometryKind)
    /// No sensor, no passcode, or the device forbids it.
    case unavailable(BiometryKind)

    public var kind: BiometryKind {
        switch self {
        case .available(let kind), .notEnrolled(let kind), .unavailable(let kind): return kind
        }
    }

    public var isAvailable: Bool {
        if case .available = self { return true }
        return false
    }

    /// What to say when the switch cannot be turned on. Empty when it can.
    public var refusal: String {
        switch self {
        case .available:
            return ""
        case .notEnrolled(let kind):
            return "Set up \(kind.title) on this device first."
        case .unavailable(let kind):
            return "\(kind.title) is not available on this device."
        }
    }
}

/// Why a quick unlock did not happen. Deliberately small: the sentence a person sees is separate, and
/// never repeats anything the system said — a biometric failure explains nothing about the vault.
public enum BiometricKeyError: Error, Equatable {
    /// No sensor, or the device forbids biometrics.
    case unavailable
    /// No face or finger is enrolled on this device.
    case notEnrolled
    /// The person cancelled, or chose the password instead.
    case cancelled
    /// Too many failed attempts; the system wants the device passcode before it will try again.
    case lockedOut
    /// The system refused for another reason.
    case failed
    /// No key is filed for this vault — it was removed, or the item was invalidated because the
    /// enrolled face or finger changed.
    case missing

    /// The shared outcome this error is. What happens next — the page stays, and whether the button
    /// is offered again — is `QuickUnlockPolicy` in the shared contract, never a `switch` per host;
    /// the sentence below stays this build's face of the same catalogue value.
    public var quickUnlock: QuickUnlockFailure {
        switch self {
        case .unavailable: return .unavailable
        case .notEnrolled: return .notEnrolled
        case .cancelled: return .cancelled
        case .lockedOut: return .lockedOut
        case .failed: return .failed
        case .missing: return .missing
        }
    }

    public var message: String {
        switch self {
        case .unavailable:
            return BiometricWording.unavailable
        case .notEnrolled:
            return BiometricWording.notEnrolled
        case .cancelled:
            return BiometricWording.cancelled
        case .lockedOut:
            return BiometricWording.lockedOut
        case .failed, .missing:
            return BiometricWording.stale
        }
    }
}

/// The sentences the quick unlock uses, in one place so a test can pin them and so the same words are
/// used on the lock screen and in the settings sheet.
///
/// Android owns translated faces of these sentences (`strings_settings.xml` / `strings_auth.xml`,
/// with the `BiometricKeyStore.kt` constants as fallbacks); iOS has no string table, so these are
/// ours — they follow the other clients' voice: short, and never explaining what the system refused.
/// The unlock-failure sentence is the shared catalogue's, read from it rather than typed again.
public enum BiometricWording {
    public static let reason = "Unlock your OfflineOTP vault."
    /// The one unlock-failure sentence; the shared retry policy owns it, so all three builds say it.
    ///
    /// It used to read the catalogue directly. The policy is the better source because it is also
    /// what says a wrong password keeps the page — one value, one sentence, one decision.
    public static let wrongPassword = UnlockRetryPolicy.companion.shared.wrongPasswordMessage()
    public static let saveFailed = "This device could not keep the unlock key. Try again."
    /// The four quick-unlock refusals are the shared catalogue's, read rather than retyped; the
    /// phone's translated faces live in `strings_settings.xml`, and a guard asserts the two agree.
    public static let unavailable = VaultSentences.shared.failureStrings().quickUnlockUnavailable
    public static let notEnrolled = VaultSentences.shared.failureStrings().quickUnlockNotEnrolled
    public static let cancelled = VaultSentences.shared.failureStrings().quickUnlockCancelled
    public static let lockedOut = VaultSentences.shared.failureStrings().quickUnlockLockedOut
    public static let stale = VaultSentences.shared.failureStrings().quickUnlockStale
    public static let turnedOn = "Biometric unlock is on for this vault."
    /** The turn-off confirmation is the shared disable flow's sentence (finding 2, this pass). */
    public static let turnedOff = BiometricDisableText.complete.fallback
}

/// The Keychain half of the quick unlock, behind a protocol so the app's tests can drive it without a
/// sensor.
public protocol BiometricKeyStore {
    /// What this device can do right now — it changes when a face is enrolled or removed, so it is
    /// asked again every time the lock screen appears.
    func availability() -> BiometryAvailability

    /// Files `key` for `account` behind the sensor. Replaces an earlier key for the same account.
    func save(key: [UInt8], account: String) throws

    /// Asks the system for the key, which prompts for the sensor and calls back on the main queue.
    func load(account: String, reason: String,
              completion: @escaping (Result<[UInt8], BiometricKeyError>) -> Void)

    /// Removes the key for `account`. Safe to call when there is none.
    func remove(account: String)
}

/// Compatibility DTO/callback bridge only. Kotlin/Native owns LocalAuthentication and Keychain I/O.
public struct KeychainBiometricKeyStore: BiometricKeyStore {
    private let engine = IosBiometricKeyStore()
    public init() {}

    public func availability() -> BiometryAvailability {
        let device = engine.availability()
        let kind: BiometryKind
        switch device.sensor {
        case .face: kind = .faceID
        case .touch: kind = .touchID
        case .optic: kind = .opticID
        default: kind = .other
        }
        switch device.state {
        case .available: return .available(kind)
        case .notEnrolled: return .notEnrolled(kind)
        default: return .unavailable(kind)
        }
    }
    public func save(key: [UInt8], account: String) throws {
        guard key.count <= 32 else { throw BiometricKeyError.failed }
        let bytes = KotlinByteArray(size: Int32(key.count))
        for (index, value) in key.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        if let failure = engine.save(key: bytes, account: account) { throw Self.error(failure) }
    }
    public func load(account: String, reason: String,
                     completion: @escaping (Result<[UInt8], BiometricKeyError>) -> Void) {
        engine.load(account: account, reason: reason) { result in
            defer { result.destroy() }
            if let failure = result.failure { completion(.failure(Self.error(failure))); return }
            guard let bytes = result.keyBytes() else { completion(.failure(.missing)); return }
            defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
            completion(.success((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) }))
        }
    }
    public func remove(account: String) { engine.remove(account: account) }
    private static func error(_ failure: BiometricFailure) -> BiometricKeyError {
        switch failure {
        case .unavailable: return .unavailable
        case .notEnrolled: return .notEnrolled
        case .cancelled: return .cancelled
        case .lockedOut: return .lockedOut
        case .missing: return .missing
        default: return .failed
        }
    }
}
