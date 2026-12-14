import OfflineOTPPresentation

/// Native decoding/storage/authority capabilities. Ordering and admission belong to common code.
final class SharedFirstRunRestorePort: FirstRunRestoreExecutionPort {
    private let readGeneration: () -> Int64
    private let readPermission: () -> Bool
    private let readDestinationEmpty: () -> Bool
    private let decodeNative: () -> FirstRunRestoreDecoded?
    private let installNative: () -> Bool
    private let releaseNative: () -> Void

    init(generation: @escaping () -> Int64, permitted: @escaping () -> Bool,
         destinationEmpty: @escaping () -> Bool, decode: @escaping () -> FirstRunRestoreDecoded?,
         install: @escaping () -> Bool, release: @escaping () -> Void) {
        readGeneration = generation
        readPermission = permitted
        readDestinationEmpty = destinationEmpty
        decodeNative = decode
        installNative = install
        releaseNative = release
    }

    func generation() -> Int64 { readGeneration() }
    func permitted() -> Bool { readPermission() }
    func destinationEmpty() -> Bool { readDestinationEmpty() }
    func decode() -> FirstRunRestoreDecoded? { decodeNative() }
    func install() -> Bool { installNative() }
    func releaseDecoded() { releaseNative() }
}
