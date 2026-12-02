import Foundation

/// One replaceable, crash-safe byte file — the port of `AtomicByteStore` in `:core`.
public protocol AtomicByteStore {
    func exists() -> Bool
    func read() throws -> Data
    func hasPending() -> Bool
    func writeAtomic(_ data: Data) throws
    func delete()
}

extension AtomicByteStore {
    public func hasPending() -> Bool { false }
}

/// The small flat key/value surface a password vault needs — the port of `KeyValueSettings`.
public protocol KeyValueSettings: AnyObject {
    func string(_ key: String) -> String?
    func setString(_ key: String, _ value: String)
    func integer(_ key: String) -> Int?
    func setInteger(_ key: String, _ value: Int)

    /// Required whole-snapshot publication. Transaction-critical failures must propagate.
    func publish(strings: [String: String], integers: [String: Int]) throws

    /// Deletes a value.
    ///
    /// Settings import/reset needs to distinguish an absent value from a stored default.
    /// Password rekey publishes settings only after the self-contained vault is promoted.
    /// Defaulted to doing nothing so an adapter that cannot delete still compiles — a store that
    /// can, must.
    func remove(_ key: String)

    /// The keys this store holds. Defaulted so existing adapters keep compiling; a store that can
    /// enumerate itself should override it, because the preferences export uses it to tell an
    /// *absent* setting from one stored at its default.
    func keys() -> Set<String>
}

extension KeyValueSettings {
    public func remove(_ key: String) { }

    public func keys() -> Set<String> { [] }
}

/// Stable setting names, shared with `VaultSettingsKeys` in `:core`.
public enum VaultSettingsKeys {
    public static let authMethod = "auth_method"
    public static let encryption = "encryption"
    public static let authKdf = "auth_kdf"
    public static let authCredentials = "auth_credentials"
    public static let authSalt = "auth_salt"
    public static let authIterations = "auth_iterations"
    public static let authMemoryKiB = "auth_memory_kib"
    public static let authParallelism = "auth_parallelism"
}

/// A password-encrypted vault, byte-compatible with the Android app and the desktop client.
///
/// `secrets.dat` is a nonce-prefixed AES-256-GCM blob over the compact vault document, keyed by the
/// lower 32 bytes (256 bits) of the 64-byte Argon2id output (legacy PBKDF2 vaults use the lower 16
/// bytes of the 32-byte PBKDF2 output with AES-128-GCM); the settings hold the 16-byte salt, the KDF
/// parameters and the Base64 URL-safe verifier (the upper half). The verifier is only a fast
/// pre-check — the GCM tag is the real gate, which is why an unknown password is reported as an
/// authentication failure and nothing else is revealed.
///
/// Android KeyStore vaults are out of scope: they have no portable equivalent.
public final class PasswordVault {
    public let vaultFile: AtomicByteStore
    public let backupFile: AtomicByteStore
    public let settings: KeyValueSettings
    private let storageLock = NSRecursiveLock()
    private let crypto: VaultCrypto
    private let documents: EntryDocumentAdapter
    private let protocolPolicy: VaultProtocolAdapter
    private let persistence: PersistenceAdapter

    public init(crypto: VaultCrypto, documents: EntryDocumentAdapter, vaultFile: AtomicByteStore, backupFile: AtomicByteStore, settings: KeyValueSettings,
                protocolPolicy: VaultProtocolAdapter,
                persistence: PersistenceAdapter) {
        self.vaultFile = vaultFile
        self.backupFile = backupFile
        self.settings = settings
        self.crypto = crypto
        self.documents = documents
        self.protocolPolicy = protocolPolicy
        self.persistence = persistence
    }

    /// What an unlock returns: the entries and the session key. The key is never persisted here.
    public struct Unlocked {
        public let entries: [Entry]
        public let key: [UInt8]
    }

    public var isInitialized: Bool { vaultFile.exists() || backupFile.exists() || vaultFile.hasPending() || backupFile.hasPending() }

    /// A stable name for *this* vault, derived from its stored salt.
    ///
    /// Nothing secret: the salt sits next to the verifier in the settings file and is useless without
    /// the password. It is here so a device-held unlock key — a Keychain item the system releases only
    /// after Face ID — can be filed under the vault it belongs to, instead of one slot per app that
    /// would be handed to whichever vault happened to be opened next. A copy of the same vault has the
    /// same identifier and the same key; a different vault never shares one.
    public var vaultIdentifier: String? {
        storageLock.lock(); defer { storageLock.unlock() }
        if let bytes = try? vaultFile.read(), VaultContainer.isContainer(bytes) {
            guard let header = try? VaultContainer.header(bytes, protocolPolicy: protocolPolicy) else { return nil }
            return VaultCrypto.base64URLEncode(header.salt)
        }
        guard let saltText = settings.string(VaultSettingsKeys.authSalt),
              let salt = VaultCrypto.base64URLDecode(saltText), !salt.isEmpty else {
            return nil
        }
        return VaultCrypto.base64URLEncode(salt)
    }

    /// Provisions fresh credentials and writes an empty encrypted vault.
    public func create(password: String) throws { try create(password: password, entries: []) }

    /// Creates a new vault containing a complete, already-decoded restore in one encrypted write.
    public func create(password: String, entries: [Entry]) throws {
        storageLock.lock(); defer { storageLock.unlock() }
        let document: String
        do { document = try documents.encode(entries) } catch { throw VaultWriteError.invalidInput }
        try persistence.create(password: password, document: document, vault: vaultFile, backup: backupFile, settings: settings)
    }

    /// Verifies the password against the stored verifier, then decrypts the vault.
    public func open(password: String) throws -> Unlocked {
        storageLock.lock(); defer { storageLock.unlock() }
        let opened = try persistence.openPassword(password: password, vault: vaultFile, settings: settings)
        var plaintext = opened.plaintext
        defer { plaintext.resetBytes(in: 0..<plaintext.count) }
        do {
            guard let text = String(data: plaintext, encoding: .utf8) else { throw VaultOpenError.corrupt }
            return Unlocked(entries: try documents.decode(text), key: opened.key)
        } catch { throw VaultOpenError.corrupt }
    }

    /// Unlocks with an already-derived key (the hardware-unlock counterpart): no password
    /// verification is possible, so the GCM tag alone decides.
    public func openWithKey(_ key: [UInt8]) throws -> Unlocked {
        storageLock.lock(); defer { storageLock.unlock() }
        let document = try persistence.openWithKey(key: key, vault: vaultFile)
        do { return Unlocked(entries: try documents.decode(document), key: key) }
        catch { throw VaultOpenError.corrupt }
    }

    /// Serializes, encrypts and promotes the whole vault atomically.
    public func save(key: [UInt8], entries: [Entry]) throws {
        storageLock.lock(); defer { storageLock.unlock() }
        let document: String
        do { document = try documents.encode(entries) } catch { throw VaultWriteError.invalidInput }
        try persistence.save(document: document, key: key, vault: vaultFile, backup: backupFile)
    }

    /// Authenticated rollback operations. No unauthenticated byte-copy restore.
    @discardableResult
    public func backup(key: [UInt8]) -> Bool {
        storageLock.lock(); defer { storageLock.unlock() }
        return persistence.backup(vault: vaultFile, backup: backupFile, key: key)
    }
    @discardableResult
    public func restoreBackup(key: [UInt8]) -> Bool {
        storageLock.lock(); defer { storageLock.unlock() }
        return persistence.restore(vault: vaultFile, backup: backupFile, key: key)
    }

    /// Verifies `currentPassword`, provisions fresh Argon2id credentials for `newPassword`,
    /// and promotes a verified self-contained vault before publishing compatibility settings.
    /// Ambiguous promotion never triggers an automatic overwrite with the rollback copy.
    public func changePassword(currentPassword: String, newPassword: String) throws -> Unlocked {
        storageLock.lock(); defer { storageLock.unlock() }
        let opened = try persistence.rekey(currentPassword: currentPassword, newPassword: newPassword,
            vault: vaultFile, backup: backupFile, settings: settings)
        var plaintext = opened.plaintext
        defer { plaintext.resetBytes(in: 0..<plaintext.count) }
        guard let document = String(data: plaintext, encoding: .utf8) else { throw VaultOpenError.corrupt }
        return Unlocked(entries: try documents.decode(document), key: opened.key)
    }

    /// A full backup of the exact authenticated file, not a re-encrypted entry export.
    public func snapshot(key: [UInt8]) throws -> Data {
        storageLock.lock(); defer { storageLock.unlock() }
        return try persistence.snapshot(key: key, vault: vaultFile)
    }

    /// Never performed by open/save. Keep original bytes in .bck before atomic promotion.
    public func migrateToContainer(password: String) throws {
        storageLock.lock(); defer { storageLock.unlock() }
        let opened = try open(password: password)
        let prior = try vaultFile.read()
        if VaultContainer.isContainer(prior) { return }
        let descriptor = try VaultContainer.fromSettings(settings, crypto: crypto)
        var plaintext = try crypto.open(prior, key: opened.key)
        defer { plaintext.resetBytes(in: 0..<plaintext.count) }
        let migrated = try VaultContainer.seal(crypto: crypto, key: opened.key, header: descriptor, plaintext: plaintext)
        guard let document = String(data: plaintext, encoding: .utf8) else { throw VaultWriteError.invalidInput }
        try persistence.commit(vault: vaultFile, backup: backupFile, candidate: migrated, key: opened.key,
            document: document, expectedCurrent: prior, previousKey: opened.key, keepBackup: true, initialize: false, publication: nil)
    }

}

public enum VaultOpenError: Error, Equatable {
    case missing
    case authenticationFailed
    case ioFailure
    case corrupt
}

public enum VaultWriteError: Error, Equatable {
    case alreadyExists
    case invalidInput
    case ioFailure
    case recoveryRequired
}

public enum FileByteStoreError: Error, Equatable {
    case tooLarge
    case verificationFailed
}
