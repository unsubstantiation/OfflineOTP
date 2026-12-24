import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Storage capability conversion only. Kotlin owns the complete operation, not just phase checks.
private final class PersistenceStoreBridge: NSObject, PersistenceByteStore {
    let store: AtomicByteStore
    init(_ store: AtomicByteStore) { self.store = store }
    func exists() throws -> PersistenceFlag { PersistenceFlag(value: store.exists()) }
    func hasPending() throws -> PersistenceFlag { PersistenceFlag(value: store.hasPending()) }
    func read() throws -> KotlinByteArray {
        let data = try store.read()
        guard data.count <= 16 * 1024 * 1024 else { throw FileByteStoreError.tooLarge }
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, value) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        return bytes
    }
    func writeAtomic(bytes: KotlinByteArray) throws {
        try store.writeAtomic(Data((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) }))
    }
}

struct SharedPersistenceAdapter: PersistenceAdapter {
    private let engine = IosVaultPersistence()
    private func opened(_ result: VaultPasswordOperationResult) throws -> VaultPasswordOpened {
        defer { result.destroy() }
        try checked(result)
        guard let key = result.keyBytes(), let document = result.document else { throw VaultOpenError.corrupt }
        defer { for index in 0..<key.size { key.set(index: index, value: 0) } }
        return VaultPasswordOpened(key: (0..<Int(key.size)).map { UInt8(bitPattern: key.get(index: Int32($0))) }, plaintext: Data(document.utf8))
    }
    func openPassword(password: String, vault: AtomicByteStore) throws -> VaultPasswordOpened {
        try opened(engine.openPassword(password: password, vault: PersistenceStoreBridge(vault)))
    }
    private func readError(_ failure: PersistenceReadFailure) -> Error {
        switch failure {
        case .missing: return VaultOpenError.missing
        case .authenticationFailed: return VaultOpenError.authenticationFailed
        case .corrupt: return VaultOpenError.corrupt
        default: return VaultOpenError.ioFailure
        }
    }
    func openWithKey(key: [UInt8], vault: AtomicByteStore) throws -> String {
        let result = try using([key]) { engine.openWithKey(key: $0[0], vault: PersistenceStoreBridge(vault)) }
        if let failure = result.failure { throw readError(failure) }
        guard let document = result.document else { throw VaultOpenError.corrupt }
        return document
    }
    func snapshot(key: [UInt8], vault: AtomicByteStore) throws -> Data {
        let result = try using([key]) { engine.snapshot(key: $0[0], vault: PersistenceStoreBridge(vault)) }
        defer { result.destroy() }
        if let failure = result.failure {
            if failure == .corrupt { throw PersistenceWriteFailure.invalidInput }
            throw readError(failure)
        }
        guard let bytes = result.bytes() else { throw VaultOpenError.corrupt }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return Data((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) })
    }
    private func checked(_ result: VaultPasswordOperationResult) throws {
        if let failure = result.readFailure {
            switch failure {
            case .missing: throw VaultOpenError.missing
            case .authenticationFailed: throw VaultOpenError.authenticationFailed
            case .corrupt: throw VaultOpenError.corrupt
            default: throw VaultOpenError.ioFailure
            }
        }
        if let failure = result.failure {
            switch failure {
            case .alreadyExists: throw PersistenceWriteFailure.alreadyExists
            case .invalidInput: throw PersistenceWriteFailure.invalidInput
            case .recoveryRequired: throw PersistenceWriteFailure.recoveryRequired
            default: throw PersistenceWriteFailure.ioFailure
            }
        }
    }
    func create(password: String, document: String, vault: AtomicByteStore, backup: AtomicByteStore) throws {
        let result = engine.create(password: password, document: document, vault: PersistenceStoreBridge(vault),
            backup: PersistenceStoreBridge(backup))
        defer { result.destroy() }
        try checked(result)
    }
    func rekey(currentPassword: String, newPassword: String, vault: AtomicByteStore, backup: AtomicByteStore) throws -> VaultPasswordOpened {
        try opened(engine.rekey(currentPassword: currentPassword, newPassword: newPassword,
            vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup)))
    }
    private func using<T>(_ arrays: [[UInt8]], _ block: ([KotlinByteArray]) throws -> T) throws -> T {
        guard arrays.allSatisfy({ $0.count <= 16 * 1024 * 1024 }) else { throw PersistenceWriteFailure.invalidInput }
        let buffers = arrays.map { input in
            let bytes = KotlinByteArray(size: Int32(input.count))
            for (index, value) in input.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
            return bytes
        }
        defer { for bytes in buffers { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } } }
        return try block(buffers)
    }
    func save(document: String, key: [UInt8], vault: AtomicByteStore, backup: AtomicByteStore) throws {
        let result = try using([key]) {
            engine.save(document: document, key: $0[0], vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup))
        }
        guard result.saved else {
            if engine.recoveryRequired { throw PersistenceWriteFailure.recoveryRequired }
            if result.failure == .invalidInput { throw PersistenceWriteFailure.invalidInput }
            throw PersistenceWriteFailure.ioFailure
        }
    }
    func canInitialize(vault: AtomicByteStore, backup: AtomicByteStore) -> Bool {
        engine.canInitialize(vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup))
    }
    func backup(vault: AtomicByteStore, backup: AtomicByteStore, key: [UInt8]) -> Bool {
        (try? using([key]) { engine.backup(vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup), key: $0[0]).saved }) ?? false
    }
    func restore(vault: AtomicByteStore, backup: AtomicByteStore, key: [UInt8]) -> Bool {
        (try? using([key]) { engine.restore(vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup), key: $0[0]).saved }) ?? false
    }
}

/// Thin native model compatibility port. All real file I/O and atomic promotion are Kotlin/Native.
struct FileByteStore: AtomicByteStore {
    let url: URL
    private var engine: IosAtomicFileStore { IosAtomicFileStore(path: url.path) }
    func exists() -> Bool { (try? engine.exists().value) ?? true }
    func hasPending() -> Bool { (try? engine.hasPending().value) ?? true }
    func read() throws -> Data {
        let bytes = try engine.read()
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return Data((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) })
    }
    func writeAtomic(_ data: Data) throws {
        guard data.count <= 16 * 1024 * 1024 else { throw FileByteStoreError.tooLarge }
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, value) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        try engine.writeAtomic(bytes: bytes)
    }
    func delete() { try? engine.delete() }
}
