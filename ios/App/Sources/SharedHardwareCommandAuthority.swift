import OfflineOTPPresentation

/// Live native session/surface facts; command sequencing remains in common code.
final class SharedHardwareCommandAuthority: HardwareCommandAuthority {
    private let readGeneration: () -> Int64
    private let isAuthorized: () -> Bool
    init(generation: @escaping () -> Int64, authorized: @escaping () -> Bool) {
        readGeneration = generation
        isAuthorized = authorized
    }
    func generation() -> Int64 { readGeneration() }
    func authorized() -> Bool { isAuthorized() }
}
