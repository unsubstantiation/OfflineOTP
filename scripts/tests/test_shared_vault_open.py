"""Production wiring guards; behavior is covered by common/JVM Kotlin tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedVaultOpenTest(unittest.TestCase):
    def test_password_and_derived_key_open_use_common_transaction(self):
        source = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        password_open = source.split('fun open(password:', 1)[1].split('private val credentialOwner', 1)[0]
        self.assertIn('return openDocument { bytes ->', password_open)
        self.assertIn('fun openWithKey(key: SecretKey): Open = openDocument { key }', password_open)
        self.assertEqual(1, password_open.count('VaultOpenExecutor().open('))
        self.assertNotIn('plain?.let', password_open)
        self.assertIn('VaultOpenException(VaultReadError.IO_FAILURE)', password_open)

    def test_native_credential_verification_policy_is_deleted(self):
        source = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        self.assertIn('credentialOwner.derive(', source)
        self.assertIn('credentialOwner.authenticate(', source)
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
        source = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/VaultContainer.kt').read_text()
        derive = source.split('fun deriveKey(', 1)[1].split('fun open(password:', 1)[0]
        self.assertIn('.deriveHeader(password, header.descriptor)', derive)
        self.assertNotIn('generateArgon2idCredentials', derive)
        self.assertNotIn('generatePBKDF2Credentials', derive)
        self.assertIn('credentials.destroy()', derive)
        self.assertIn('key.fill(0)', derive)

    def test_create_and_rekey_delegate_ordering_and_cleanup_to_common_owner(self):
        source = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt').read_text()
        create = source.split('fun create(password: String, initialEntries:', 1)[1].split('/**', 1)[0]
        rekey = source.split('fun changePassword(', 1)[1].split('/**', 1)[0]
        self.assertIn('PasswordVaultTransaction().create(', create)
        self.assertIn('PasswordVaultTransaction().rekey(', rekey)
        self.assertNotIn('writeEncrypted(', create)
        self.assertNotIn('writeEncrypted(', rekey)
        self.assertNotIn('PersistenceWorkflow', rekey)
        self.assertIn('override fun finish(transfer: Boolean)', source)
