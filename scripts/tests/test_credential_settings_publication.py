"""Production credential publication wiring; not Apple ABI/build evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class CredentialSettingsPublicationTest(unittest.TestCase):
    def test_required_batch_publication_has_no_default_fallback(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordVault.swift').read_text()
        protocol, rest = source.split('extension KeyValueSettings', 1)
        self.assertIn('func publish(strings: [String: String], integers: [String: Int]) throws', protocol)
        self.assertNotIn('func publish(', rest.split('public enum VaultSettingsKeys', 1)[0])
        self.assertNotIn('CredentialSettings', source)
        self.assertNotIn('candidateSettings', source)
        self.assertNotIn('private func provisionCredentials(', source)

    def test_native_batch_calls_verified_kotlin_merge_and_propagates_errors(self):
        source = (ROOT / 'ios/App/Sources/SharedPropertyListSettings.swift').read_text()
        batch = source.split('func publish(strings:', 1)[1].split('func mergeAtomic', 1)[0]
        self.assertEqual(1, batch.count('try engine.merge(changes: changes)'))
        self.assertNotIn('try?', batch)
        bridge = (ROOT / 'ios/App/Sources/SharedPersistenceAdapter.swift').read_text()
        self.assertIn('publication: publication.map { SettingsPublicationBridge($0) }', bridge)
        self.assertIn('if engine.recoveryRequired { throw VaultWriteError.recoveryRequired }', bridge)
        self.assertIn('func publish() throws { try action() }', bridge)
        common = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt').read_text()
        publication = common.split('fun publishSettings(', 1)[1].split('fun canInitialize(', 1)[0]
        self.assertIn('promoted.saved && publication != null', common)
        self.assertIn('private fun publishSettings(', common)
        self.assertIn('recoveryRequired = true', publication)
        self.assertIn('publication.publish()', publication)

    def test_password_open_deletes_native_routing_and_credential_decisions(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordVault.swift').read_text()
        self.assertNotIn('private func deriveSessionKey(', source)
        opened = source.split('public func open(password:', 1)[1].split('/// Unlocks with', 1)[0]
        self.assertIn('persistence.openPassword(password: password, vault: vaultFile, settings: settings)', opened)
        for deleted in ['isContainer', 'deriveKey', 'base64URLDecode', 'authenticateSettings', 'decrypt(key:']:
            self.assertNotIn(deleted, opened)
        operations = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt').read_text()
        self.assertIn('val authenticated = opener.open(password, ciphertext, strings, parameters)', operations)
        bridge = (ROOT / 'ios/App/Sources/SharedPersistenceAdapter.swift').read_text()
        self.assertIn('engine.openPassword(password: password, vault: PersistenceStoreBridge(vault)', bridge)
        self.assertNotIn('vaultFile.read()', opened)

    def test_credential_operations_are_common_owned_not_native_phase_callbacks(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordVault.swift').read_text()
        rekey = source.split('public func changePassword(', 1)[1].split('/// A full backup', 1)[0]
        self.assertIn('persistence.rekey(', rekey)
        for deleted in ['open(password:', 'writeEncrypted', 'provisionCredentials', 'publication:']:
            self.assertNotIn(deleted, rekey)
        common = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt').read_text()
        for marker in ['provisioning.provision(password)', 'persistence.commit(', 'keepBackup = prior != null']:
            self.assertIn(marker, common)
        bridge = (ROOT / 'ios/App/Sources/SharedPersistenceAdapter.swift').read_text()
        self.assertIn('engine.create(', bridge)
        self.assertIn('engine.rekey(', bridge)
        self.assertIn('try settings.publish(strings: strings, integers:', bridge)

    def test_container_password_open_keeps_derived_key_inside_common(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/VaultContainer.swift').read_text()
        self.assertNotIn('func deriveKey(', source)
        opened = source.split('public static func open(', 1)[1].split('public static func openWithKey(', 1)[0]
        self.assertIn('crypto.openContainerPassword(password: password, bytes: data)', opened)
        for deleted in ['deriveKey', 'header(', 'openWithKey', 'var key']:
            self.assertNotIn(deleted, opened)
        bridge = (ROOT / 'ios/App/Sources/SharedVaultCrypto.swift').read_text()
        self.assertNotIn('func deriveContainerKey(', bridge)
        self.assertIn('engine.openContainerPassword(password: password, bytes: buffers[0])', bridge)
        self.assertIn('defer { result.destroy() }', bridge)

    def test_header_from_settings_deletes_native_metadata_policy(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/VaultContainer.swift').read_text()
        header = source.split('public static func fromSettings(', 1)[1].split('public static func open(', 1)[0]
        self.assertIn('crypto.headerFromSettings(strings: strings, integers: integers)', header)
        for deleted in ['base64URLDecode', 'trimmingCharacters', '??', 'makeVaultHeader', 'kdf ==']:
            self.assertNotIn(deleted, header)
        bridge = (ROOT / 'ios/App/Sources/SharedVaultCrypto.swift').read_text()
        self.assertIn('try engine.headerFromSettings(strings: strings, integers: numbers)', bridge)
        native = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosVaultCrypto.kt').read_text()
        self.assertIn('VaultPasswordSettings().descriptor(strings, integers)', native)

    def test_container_crypto_deletes_native_framing_and_uses_common_results(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/VaultContainer.swift').read_text()
        operations = source.split('public static func openWithKey(', 1)[1].split('private static func intAt(', 1)[0]
        self.assertIn('crypto.openContainer(data, key: key)', operations)
        self.assertIn('crypto.sealContainer(plaintext, key: key, header: header.bytes)', operations)
        for deleted in ['dropFirst', 'key.count', 'randomBytes', 'authenticating:', 'descriptor.bytes +']:
            self.assertNotIn(deleted, operations)
        native = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosVaultCrypto.kt').read_text()
        self.assertIn('VaultContainerCrypto(engine)', native)
        self.assertIn('containers.open(bytes, key)', native)
        self.assertIn('containers.seal(plaintext, key, header)', native)

    def test_backup_password_open_deletes_native_kdf_and_key_lifetime(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/EncryptedBackup.swift').read_text()
        opened = source.split('public static func open(crypto:', 1)[1].split('public static func openSelected(', 1)[0]
        self.assertIn('crypto.openBackupPassword(password: password, bytes: data)', opened)
        for deleted in ['switch header.kdf', 'var key:', 'crypto.argon2id(', 'crypto.pbkdf2(', 'crypto.open(header.encrypted']:
            self.assertNotIn(deleted, opened)
        native = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosVaultCrypto.kt').read_text()
        self.assertIn('BackupPasswordOpen(engine)', native)
        self.assertIn('backupOpen.open(password, bytes)', native)

    def test_fresh_backup_writer_delegates_without_native_entropy_or_parameters(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/EncryptedBackup.swift').read_text()
        writer = source.split('public static func sealWithFreshParameters(', 1)[1].split('/// Decrypts', 1)[0]
        self.assertIn('crypto.sealFreshBackup(password: password, document: plain)', writer)
        for deleted in ['randomBytes', 'argon2MemoryKiB', 'sealArgon2id(', 'protocolPolicy:']:
            self.assertNotIn(deleted, writer)
        native = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosVaultCrypto.kt').read_text()
        self.assertIn('EncryptedBackupWriter(VaultBackupEncryption(engine))', native)
        self.assertIn('backupWriter.sealResult(password, document)', native)

    def test_test_only_native_deterministic_backup_writers_are_deleted(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/EncryptedBackup.swift').read_text()
        for deleted in ['func sealArgon2id(', 'func seal(crypto:', 'appendBigEndianInt32', 'crypto.argon2id(', 'crypto.pbkdf2(']:
            self.assertNotIn(deleted, source)
        kotlin = (ROOT / 'shared-domain/src/desktopTest/kotlin/com/fairuniversal/offlineotp/domain/VaultCryptoEngineTest.kt').read_text()
        self.assertIn('deterministicBackupGoldenBytesAreVerifiedInKotlinWithoutNativeWriterApis', kotlin)

    def test_the_retired_pre063_opener_is_deleted_from_every_layer(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/EncryptedBackup.swift').read_text()
        self.assertNotIn('openPre063', source)
        self.assertNotIn('crypto.sha256(', source)
        self.assertNotIn('var key', source)
        kit = (ROOT / 'ios/Sources/OfflineOTPKit/VaultCrypto.swift').read_text()
        self.assertNotIn('openPre063Backup', kit)
        self.assertNotIn('openPre063Backup', (ROOT / 'ios/App/Sources/SharedVaultCrypto.swift').read_text())
        native = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosVaultCrypto.kt').read_text()
        self.assertNotIn('openPre063', native)
        opener = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupPasswordOpen.kt').read_text()
        self.assertNotIn('openPre063', opener)
        self.assertNotIn('MessageDigest', opener)

    def test_save_candidate_construction_is_not_native(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordVault.swift').read_text()
        self.assertNotIn('func writeEncrypted(', source)
        self.assertIn('persistence.save(document: document, key: key, vault: vaultFile, backup: backupFile)', source)
        self.assertNotIn('struct VaultPasswordProvision', (ROOT / 'ios/Sources/OfflineOTPKit/VaultCrypto.swift').read_text())

    def test_key_open_and_snapshot_use_common_operation_owners(self):
        source = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordVault.swift').read_text()
        self.assertNotIn('private func decrypt(', source)
        opened = source.split('public func openWithKey(', 1)[1].split('/// Serializes', 1)[0]
        self.assertIn('persistence.openWithKey(key: key, vault: vaultFile)', opened)
        snapshot = source.split('public func snapshot(', 1)[1].split('/// Never performed', 1)[0]
        self.assertIn('persistence.snapshot(key: key, vault: vaultFile)', snapshot)
        self.assertNotIn('vaultFile.read()', snapshot)
        common = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt').read_text()
        self.assertIn('VaultOpenExecutor().open(', common)
        self.assertIn('VaultSnapshotExecutor().snapshot(', common)
        self.assertIn('finally { opened.destroy() }', common)
