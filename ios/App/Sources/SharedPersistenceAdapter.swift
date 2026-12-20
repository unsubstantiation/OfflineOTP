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

/// Synchronous publication capability; Kotlin decides failure/quarantine, not this bridge.
private final class SettingsPublicationBridge: NSObject, VaultSettingsPublication {
    private let action: () throws -> Void
    init(_ action: @escaping () throws -> Void) { self.action = action; super.init() }
    func publish() throws { try action() }
}

private final class CredentialPublicationBridge: NSObject, VaultCredentialPublication {
    private let settings: KeyValueSettings
    init(_ settings: KeyValueSettings) { self.settings = settings; super.init() }
    func publish(strings: [String: String], integers: [String: KotlinInt]) throws {
        try settings.publish(strings: strings, integers: integers.mapValues { Int($0.intValue) })
    }
}

struct SharedPersistenceAdapter: PersistenceAdapter {
    private let engine = IosVaultPersistence()
    private func credentialSettings(_ settings: KeyValueSettings) -> ([String: String], [String: KotlinLong]) {
        var strings: [String: String] = [:]
        var integers: [String: KotlinLong] = [:]
        for key in [VaultSettingsKeys.authSalt, VaultSettingsKeys.authCredentials, VaultSettingsKeys.authKdf] { strings[key] = settings.string(key) }
        for key in [VaultSettingsKeys.authMemoryKiB, VaultSettingsKeys.authIterations, VaultSettingsKeys.authParallelism] {
            integers[key] = settings.integer(key).map { KotlinLong(longLong: Int64($0)) }
        }
        return (strings, integers)
    }
    private func opened(_ result: VaultPasswordOperationResult) throws -> VaultPasswordOpened {
        defer { result.destroy() }
        try checked(result)
        guard let key = result.keyBytes(), let document = result.document else { throw VaultOpenError.corrupt }
        defer { for index in 0..<key.size { key.set(index: index, value: 0) } }
        return VaultPasswordOpened(key: (0..<Int(key.size)).map { UInt8(bitPattern: key.get(index: Int32($0))) }, plaintext: Data(document.utf8))
    }
    func openPassword(password: String, vault: AtomicByteStore, settings: KeyValueSettings) throws -> VaultPasswordOpened {
        let (strings, integers) = credentialSettings(settings)
        return try opened(engine.openPassword(password: password, vault: PersistenceStoreBridge(vault), strings: strings, integers: integers))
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
    func create(password: String, document: String, vault: AtomicByteStore, backup: AtomicByteStore, settings: KeyValueSettings) throws {
        let result = engine.create(password: password, document: document, vault: PersistenceStoreBridge(vault),
            backup: PersistenceStoreBridge(backup), publication: CredentialPublicationBridge(settings))
        defer { result.destroy() }
        try checked(result)
    }
    func convertToContainer(password: String, vault: AtomicByteStore, backup: AtomicByteStore, settings: KeyValueSettings) throws {
        let (strings, integers) = credentialSettings(settings)
        let result = engine.convertToContainer(password: password, vault: PersistenceStoreBridge(vault),
            backup: PersistenceStoreBridge(backup), strings: strings, integers: integers)
        defer { result.destroy() }
        try checked(result)
    }
    func rekey(currentPassword: String, newPassword: String, vault: AtomicByteStore, backup: AtomicByteStore, settings: KeyValueSettings) throws -> VaultPasswordOpened {
        let (strings, integers) = credentialSettings(settings)
        return try opened(engine.rekey(currentPassword: currentPassword, newPassword: newPassword,
            vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup), strings: strings,
            integers: integers, publication: CredentialPublicationBridge(settings)))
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
    func commit(vault: AtomicByteStore, backup: AtomicByteStore, candidate: Data, key: [UInt8], document: String,
                expectedCurrent: Data?, previousKey: [UInt8]?, keepBackup: Bool, initialize: Bool,
                publication: (() throws -> Void)?) throws {
        let result = try using([Array(candidate), key, expectedCurrent.map(Array.init) ?? [], previousKey ?? []]) {
            engine.commit(vault: PersistenceStoreBridge(vault), backup: PersistenceStoreBridge(backup), candidate: $0[0], key: $0[1], document: document,
                expectedCurrent: expectedCurrent == nil ? nil : $0[2], previousKey: previousKey == nil ? nil : $0[3], keepBackup: keepBackup, initialize: initialize,
                publication: publication.map { SettingsPublicationBridge($0) })
        }
        guard result.saved else {
            if engine.recoveryRequired { throw PersistenceWriteFailure.recoveryRequired }
            if result.failure == .alreadyExists { throw PersistenceWriteFailure.alreadyExists }
            throw PersistenceWriteFailure.ioFailure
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
