import Foundation

/// Execution port only. Production Kotlin owns verification, backups, promotion and quarantine.
public protocol PersistenceAdapter {
    func openPassword(password: String, vault: AtomicByteStore) throws -> VaultPasswordOpened
    func openWithKey(key: [UInt8], vault: AtomicByteStore) throws -> String
    func snapshot(key: [UInt8], vault: AtomicByteStore) throws -> Data
    func save(document: String, key: [UInt8], vault: AtomicByteStore, backup: AtomicByteStore) throws
    func create(password: String, document: String, vault: AtomicByteStore, backup: AtomicByteStore) throws
    func rekey(currentPassword: String, newPassword: String, vault: AtomicByteStore, backup: AtomicByteStore) throws -> VaultPasswordOpened
    func canInitialize(vault: AtomicByteStore, backup: AtomicByteStore) -> Bool
    func backup(vault: AtomicByteStore, backup: AtomicByteStore, key: [UInt8]) -> Bool
    func restore(vault: AtomicByteStore, backup: AtomicByteStore, key: [UInt8]) -> Bool
}
