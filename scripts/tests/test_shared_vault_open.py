"""Production wiring guards; behavior is covered by common/JVM Kotlin tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedVaultOpenTest(unittest.TestCase):
    def test_password_and_derived_key_open_use_common_transaction(self):
        source = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        password_open = source.split('fun open(password:', 1)[1].split('private fun projectOpened', 1)[0]
        self.assertIn('operations.openPassword(', password_open)
        self.assertIn('operations.openWithKey(', password_open)
        self.assertNotIn('VaultOpenExecutor().open(', password_open)
        self.assertNotIn('openDocument', password_open)
        self.assertIn('finally { raw.fill(0) }', password_open)

    def test_android_live_read_uses_common_opaque_key_owner(self):
        native = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt').read_text()
        read = native.split('fun readVault(', 1)[1].split('fun saveVault(', 1)[0]
        self.assertIn('synchronized(DatabaseFileLock)', read)
        self.assertIn('recoverPendingDatabase(context)', read)
        self.assertIn('VaultOpenExecutor().openWithKey(', read)
        self.assertIn('JvmVaultKeyDecryption', read)
        for forbidden in ['key.encoded', 'VaultContainer.', 'CryptoPrimitives.decrypt', 'StandardCharsets.UTF_8', 'var plain:']:
            self.assertNotIn(forbidden, read)
        common = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultOpenExecutor.kt').read_text()
        self.assertIn('throwOnInvalidSequence = true', common)

    def test_native_credential_verification_policy_is_deleted(self):
        source = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        self.assertNotIn('credentialOwner.derive(', source)
        self.assertNotIn('credentialOwner.authenticate(', source)
        self.assertNotIn('deriveSessionKey(', source)
        self.assertNotIn('MessageDigest.isEqual', source)
        self.assertNotIn('val derived = when (kdf)', source)
        self.assertNotIn('generateArgon2idCredentials(', source)
        self.assertNotIn('generatePBKDF2Credentials(', source)
        common = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'
        for name in ('VaultOpenExecutor', 'VaultPasswordCredentials'):
            self.assertTrue((common / f'{name}.kt').is_file())
            sandbox = (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text()
            self.assertIn(f'/domain/{name}.kt', sandbox)

    def test_container_derivation_uses_common_validated_header_owner(self):
        source = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/VaultContainer.kt').read_text()
        derive = source.split('fun deriveKey(', 1)[1].split('fun open(password:', 1)[0]
        self.assertNotIn('generateArgon2idCredentials', derive)
        self.assertNotIn('generatePBKDF2Credentials', derive)
        self.assertIn('credentials.destroy()', derive)
        self.assertIn('key.fill(0)', derive)

    def test_create_and_rekey_delegate_ordering_and_cleanup_to_common_owner(self):
        source = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        create = source.split('fun create(password: String, initialEntries:', 1)[1].split('/**', 1)[0]
        rekey = source.split('fun changePassword(', 1)[1].split('/**', 1)[0]
        self.assertIn('operations.create(', create)
        self.assertIn('operations.rekey(', rekey)
        self.assertNotIn('writeEncrypted(', create)
        self.assertNotIn('writeEncrypted(', rekey)
        self.assertNotIn('PersistenceWorkflow', rekey)
        self.assertNotIn('CredentialTransaction', source)
        self.assertIn('result.destroy()', source)

    def test_commit_authenticates_before_it_promotes_and_keeps_the_prior_bytes(self):
        common = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt').read_text()
        self.assertLess(common.index('writeChecked(backup, prior)'), common.index('val promoted = promote('))

    def test_recovery_from_the_rollback_copy_is_authenticated(self):
        source = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        self.assertIn('fun restoreBackup(key: SecretKey): Boolean', source)
        self.assertIn('commonPersistence.restore(vaultStore, backupStore, raw)', source)
        owner = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt').read_text()
        restore = owner.split('fun restore(', 1)[1].split('private fun promote(', 1)[0]
        self.assertLess(restore.index('authenticate(bytes, key, null)'), restore.index('promote(vault, bytes)'))

    def test_full_copy_export_uses_common_authenticated_snapshot_owner(self):
        source = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        snapshot = source.split('fun snapshot(key: SecretKey)', 1)[1].split('/** Explicit, atomic migration', 1)[0]
        self.assertIn('operations.snapshot(', snapshot)
        self.assertIn('result.destroy()', snapshot)
        self.assertNotIn('return bytes', snapshot)
        owner = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultSnapshotExecutor.kt').read_text()
        self.assertLess(owner.index('vaultHeader(bytes, bytes.size)'), owner.index('port.authenticate(bytes)'))
        self.assertLess(owner.index('EntryDocumentCodec().decode(document)'), owner.index('transferred = true'))
        self.assertIn('if (!transferred) source?.fill(0)', owner)
