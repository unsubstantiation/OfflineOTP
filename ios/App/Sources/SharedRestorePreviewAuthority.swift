import OfflineOTPPresentation

/// Native live authority facts for common restore preview/confirmation admission.
final class SharedRestorePreviewAuthority: RestorePreviewAuthority {
    private let readGeneration: () -> Int64
    private let isAuthorized: () -> Bool
    init(generation: @escaping () -> Int64, authorized: @escaping () -> Bool) {
        readGeneration = generation; isAuthorized = authorized
    }
    func generation() -> Int64 { readGeneration() }
    func authorized() -> Bool { isAuthorized() }
}
