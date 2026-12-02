import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary port conversion only. Kotlin owns the complete operation, not just phase checks.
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

/// Synchronous publication capability; Kotlin decides failure/quarantine, not this bridge.
private final class SettingsPublicationBridge: NSObject, VaultSettingsPublication {
    private let action: () throws -> Void
    init(_ action: @escaping () throws -> Void) { self.action = action; super.init() }
    func publish() throws { try action() }
}

struct SharedPersistenceAdapter: PersistenceAdapter {
    private let engine = IosVaultPersistence()
    private func using<T>(_ arrays: [[UInt8]], _ block: ([KotlinByteArray]) throws -> T) throws -> T {
        guard arrays.allSatisfy({ $0.count <= 16 * 1024 * 1024 }) else { throw VaultWriteError.invalidInput }
        let buffers = arrays.map { input in
            let bytes = KotlinByteArray(size: Int32(input.count))
            for (index, value) in input.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
            return bytes
        }
        defer { for bytes in buffers { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } } }
        return try block(buffers)
    }
    func canInitialize(vault: AtomicByteStore, backup: AtomicByteStore) -> Bool {
        engine.canInitialize(vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup))
    }
    func commit(vault: AtomicByteStore, backup: AtomicByteStore, candidate: Data, key: [UInt8], document: String,
                expectedCurrent: Data?, previousKey: [UInt8]?, keepBackup: Bool, initialize: Bool,
                publication: (() throws -> Void)?) throws {
        let result = try using([Array(candidate), key, expectedCurrent.map(Array.init) ?? [], previousKey ?? []]) {
            engine.commit(vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup), candidate: $0[0], key: $0[1], document: document,
                expectedCurrent: expectedCurrent == nil ? nil : $0[2], previousKey: previousKey == nil ? nil : $0[3], keepBackup: keepBackup, initialize: initialize,
                publication: publication.map { SettingsPublicationBridge($0) })
        }
        guard result.saved else {
            if engine.recoveryRequired { throw VaultWriteError.recoveryRequired }
            if result.failure == .alreadyExists { throw VaultWriteError.alreadyExists }
            throw VaultWriteError.ioFailure
        }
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
