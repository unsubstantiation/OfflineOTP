"""Active-crypto ownership guards. These are not Apple compile/link/runtime evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'
APP = ROOT / 'ios/App/Sources'
KIT = ROOT / 'ios/Sources/OfflineOTPKit'


class SharedActiveCryptoTest(unittest.TestCase):
    def test_swift_algorithm_implementations_are_deleted_without_provider_fallback(self):
        self.assertFalse((KIT / 'Argon2id.swift').exists())
        for folder in (KIT, APP):
            for path in folder.glob('*.swift'):
                text = path.read_text()
                for retired in ('import CryptoKit', 'import CommonCrypto', 'CCKeyDerivationPBKDF', 'HMAC<', 'SHA256.hash(', 'AES.GCM.', 'Blake2b'):
                    self.assertNotIn(retired, text, str(path))
        token = (KIT / 'TokenCalculator.swift').read_text()
        for retired in ('func hotp(', 'func totp(', 'func steam(', 'func motp(', 'func truncate('):
            self.assertNotIn(retired, token)
        self.assertNotIn('func code(unixTime:', (KIT / 'Entry.swift').read_text())
        facade = (KIT / 'VaultCrypto.swift').read_text()
        self.assertIn('public init(provider: VaultCryptoProvider)', facade)
        self.assertNotIn('static var', facade)
        self.assertIn('try provider.argon2id(', facade)
        adapter = (APP / 'SharedVaultCrypto.swift').read_text()
        self.assertIn('private let engine = IosVaultCrypto()', adapter)
        self.assertIn('defer { buffers.forEach(clear) }', adapter)
        self.assertIn('defer { value.destroy() }', adapter)
        self.assertIn('defer { clear(bytes) }', adapter)
        self.assertNotIn('NativeVaultCrypto', adapter)

    def test_vault_backup_and_key_wrappers_all_require_explicit_shared_crypto(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertIn('PasswordVault(crypto: SharedVaultCrypto.make(),', store)
        self.assertEqual(4, store.count('SharedBackupDocumentOpen.open'))
        import re
        self.assertEqual(4, len(re.findall(
            r'SharedBackupDocumentOpen\.open(?:Selected)?\(password: (?:backupPassword|password), data: data',
            store)), 'every backup open must go through the shared reader bridge')
        self.assertEqual(2, len(re.findall(
            r'openSelected\(password: (?:backupPassword|password), data: data, format: \$0, documents: (?:self\.)?entryDocuments',
            store)), 'explicit selections must still pass the entry documents for the decode')
        for file, call in [('VaultStore.swift', 'IosAutomaticBackupCredentials().saveConfiguration('),
                           ('HardwareFidoReader.swift', 'SharedHardwareUnlockEnvelope.seal(credentialID:'),
                           ('ComposeVaultHost.swift', 'IosSessionAutomaticBackup()')]:
            self.assertIn(call, (APP / file).read_text())
        # Every remaining `crypto: VaultCrypto` handle is a forwarding facade over Kotlin. The
        # envelope was the one that still *implemented* its format in Swift; it is a byte bridge now.
        for file in ('PasswordVault.swift', 'EncryptedBackup.swift', 'VaultContainer.swift'):
            self.assertIn('crypto: VaultCrypto', (KIT / file).read_text())
        self.assertFalse((KIT / 'HardwareUnlockEnvelope.swift').exists())
        bridge = (APP / 'SharedHardwareUnlockEnvelope.swift').read_text()
        self.assertIn('IosHardwareUnlockEnvelope()', bridge)
        self.assertNotIn('0x4f', bridge)
        self.assertNotIn('"OfflineOTP hardware unlock key v1"', bridge)

    def test_maintained_apple_provider_and_shared_policy_have_cleanup_and_vectors(self):
        provider = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosVaultCrypto.kt').read_text()
        for marker in ('CryptographyProvider.Openssl3', 'secretDerivation(SHA1', 'get(AES.GCM)', 'SecRandomCopyBytes', '@Throws(Exception::class)'):
            self.assertIn(marker, provider)
        shared = (DOMAIN / 'VaultCryptoEngine.kt').read_text()
        for marker in ('PortableArgon2id().derive(', 'finally { bytes.fill(0) }', 'finally { derived.fill(0) }',
                       'finally { ciphertext.fill(0) }', 'nonce.fill(0); ciphertext.fill(0)', 'VaultCredentials(redacted)'):
            self.assertIn(marker, shared)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleVaultCryptoTest.kt').exists())
        tests = (ROOT / 'shared-domain/src/desktopTest/kotlin/com/fairuniversal/offlineotp/domain/VaultCryptoEngineTest.kt').read_text()
        for fixture in ('secrets.dat', 'argon2id-secrets.dat', 'vault-container.json', 'automatic-backup-credentials.json', 'hardware-unlock-envelope.json'):
            self.assertIn(fixture, tests)
        self.assertIn('token-vectors.json', (ROOT / 'shared-domain/src/desktopTest/kotlin/com/fairuniversal/offlineotp/domain/OtpCryptoCorpusTest.kt').read_text())
