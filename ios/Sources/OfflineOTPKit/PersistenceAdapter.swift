import Foundation

/// Execution port only. Production Kotlin owns verification, backups, promotion and quarantine.
public protocol PersistenceAdapter {
    func canInitialize(vault: AtomicByteStore, backup: AtomicByteStore) -> Bool
    func commit(vault: AtomicByteStore, backup: AtomicByteStore, candidate: Data, key: [UInt8], document: String,
                expectedCurrent: Data?, previousKey: [UInt8]?, keepBackup: Bool, initialize: Bool,
                publication: (() throws -> Void)?) throws
    func backup(vault: AtomicByteStore, backup: AtomicByteStore, key: [UInt8]) -> Bool
    func restore(vault: AtomicByteStore, backup: AtomicByteStore, key: [UInt8]) -> Bool
}
