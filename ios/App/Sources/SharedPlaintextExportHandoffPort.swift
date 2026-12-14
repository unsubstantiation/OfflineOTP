import OfflineOTPPresentation

/// Native payload/share capability. Common consent owns admission and single-use handoff.
final class SharedPlaintextExportHandoffPort: PlaintextExportHandoffPort {
    private let readGeneration: () -> Int64
    private let readRevision: () -> Int64
    private let isAuthorized: () -> Bool
    private let prepareNative: () -> Bool
    private let handoffNative: () -> Bool
    private let releaseNative: () -> Void

    init(generation: @escaping () -> Int64, revision: @escaping () -> Int64,
         authorized: @escaping () -> Bool, prepare: @escaping () -> Bool,
         handoff: @escaping () -> Bool, release: @escaping () -> Void) {
        readGeneration = generation; readRevision = revision; isAuthorized = authorized
        prepareNative = prepare; handoffNative = handoff; releaseNative = release
    }
    func generation() -> Int64 { readGeneration() }
    func revision() -> Int64 { readRevision() }
    func authorized() -> Bool { isAuthorized() }
    func prepare() -> Bool { prepareNative() }
    func handoff() -> Bool { handoffNative() }
    func release() { releaseNative() }
}
