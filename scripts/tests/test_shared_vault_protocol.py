"""Chunk 3 source/fixture guards, not a substitute for native build/device gates."""
from pathlib import Path
import json
import subprocess
import sys
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]

def source(path):
    return (ROOT / path).read_text()

class SharedVaultProtocolTest(unittest.TestCase):
    def test_protocol_corpus_is_reproducible_and_covers_all_read_routes_and_bounds(self):
        subprocess.run([sys.executable, str(ROOT / 'scripts/fixtures/generate-vault-protocol.py'), '--check'], check=True)
        corpus = json.loads(source('desktop/src/test/resources/golden/portable-vault-protocol.json'))
        self.assertGreater(len(corpus['headers']), 50)
        self.assertEqual({'VAULT_COPY', 'PORTABLE', 'ANDOTP_PBKDF2', 'SSHBOSS'}, {row['route'] for row in corpus['routes'] if row['route']})
        self.assertFalse([row for row in corpus['routes'] if 'variant' in row], 'an encoding choice survives in the corpus')
        # The retired legacy OfflineOTP export: a PBKDF2 `OOTP` file is no longer an OfflineOTP backup,
        # it is an andOTP 0.6.3+ backup, and that is the only route that still reads it.
        by_name = {row['name']: row for row in corpus['routes']}
        self.assertEqual('ANDOTP_PBKDF2', by_name['pbkdf2-auto']['route'])
        self.assertIsNone(by_name['pbkdf2-offlineotp']['route'])
        self.assertIsNone(by_name['argon-offlineotp']['route'])
        self.assertEqual('PORTABLE', by_name['argon-vault-copy']['route'])
        self.assertEqual('PORTABLE', by_name['argon-auto']['route'])
        self.assertEqual({'SIZE', 'VERSION', 'PARAMETERS'}, {row['error'] for row in corpus['headers'] if row['error']})
        self.assertTrue(any(row['name'] == 'vault-pbkdf2-ceiling' for row in corpus['headers']))
        self.assertTrue(any(row['name'] == 'backup-pbkdf2-ceiling' for row in corpus['headers']))

    def test_jvm_framing_and_dispatch_are_shared_not_reimplemented(self):
        base = 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/'
        vault = source(base + 'VaultContainer.kt'); backup = source(base + 'EncryptedBackupHeader.kt')
        codec = source(base + 'EncryptedBackupCodec.kt')
        for marker in ['protocol.vaultHeader', 'protocol.makeVaultHeader', 'protocol.isVault']:
            self.assertIn(marker, vault)
        self.assertNotIn('ByteBuffer', vault); self.assertNotIn('checkedHeader', vault)
        self.assertIn('VaultProtocol().backupHeader', backup); self.assertIn('VaultProtocol().makeBackupHeader', backup)
        self.assertNotIn('ByteBuffer', backup)
        # Routing and decryption are the shared reader's; the JVM codec only opens the door and
        # validates the entry document, so Android and the iPhone cannot drift apart here again.
        self.assertIn('com.fairuniversal.offlineotp.domain.BackupDocumentOpen(', codec)
        self.assertNotIn('CryptoPrimitives.decrypt(', codec)
        self.assertNotIn('VaultContainer.open(password', codec)
        shared_open = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt')
        self.assertIn('protocol.select(bytes, bytes.size, format)', shared_open)
        self.assertIn('passwords.open(password, bytes)', shared_open)
        self.assertIn('containers.openContainer(password, bytes)', shared_open)
        self.assertNotIn('ANDOTP_PRE063', codec)
        self.assertNotIn('BackupRoute.PLAIN', codec)
        self.assertIn('PortableArgon2id', source(base + 'Argon2id.kt'))
        self.assertIn('KdfPolicy.validArgon', source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableArgon2id.kt'))

    def test_first_run_restore_uses_the_shared_reader_and_says_why_it_failed(self):
        shared_open = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt')
        # One attempt per file: no retry loop that would turn one wrong password into several.
        self.assertEqual(1, shared_open.count('passwords.open(password, bytes)'))
        self.assertEqual(1, shared_open.count('containers.openContainer(password, bytes)'))
        self.assertNotIn('for (format in', shared_open)
        task = source('app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/FirstRunBackupRestoreTask.kt')
        # The Android first run asks the shared reader directly; the JVM codec is not in this path.
        self.assertIn('shared.open(secret, data, format ?: "auto")', task)
        self.assertNotIn('EncryptedBackupCodec', task)
        self.assertIn('BackupDocumentOpen(VaultCryptoEngine(JvmVaultCryptoPrimitives))', task)
        for reason in ['PASSWORD', 'FILE', 'FORMAT', 'DAMAGED']:
            self.assertIn('Reason.' + reason, task + source('app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt'))
        activity = source('app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt')
        # A failure that is not the password's must not be reported as a bad password.
        self.assertIn('FirstRunBackupRestoreTask.Reason.PASSWORD', activity)
        self.assertIn('R.string.intro_restore_failed', activity)

    def test_apple_production_never_silently_uses_the_standalone_oracle(self):
        store = source('ios/App/Sources/VaultStore.swift')
        self.assertIn('self.protocolPolicy = SharedVaultProtocolAdapter()', store)
        self.assertIn('settings: settings, protocolPolicy: protocolPolicy, persistence: SharedPersistenceAdapter())', store)
        self.assertEqual(4, len(re.findall(r'documents: (?:self\.)?entryDocuments,', store)))
        self.assertEqual(4, store.count('sshBossOpen: SharedSshBoss.openDocument'))
        self.assertIn('IosSessionAutomaticBackup()', source('ios/App/Sources/ComposeVaultHost.swift'))
        self.assertIn('VaultBackupEncryption(VaultCryptoEngine(AppleVaultCryptoPrimitives()))', source('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSessionAutomaticBackup.kt'))
        adapter = source('ios/App/Sources/SharedVaultProtocolAdapter.swift')
        self.assertNotIn('NativeVaultProtocolAdapter', adapter)
        self.assertIn('source.prefix(40)', adapter); self.assertIn('source.prefix(30)', adapter)
        for marker in ['policy.vaultHeader', 'policy.backupHeader', 'policy.makeVaultHeader', 'policy.makeBackupHeader', 'policy.select']:
            self.assertIn(marker, adapter)
        vault = source('ios/Sources/OfflineOTPKit/PasswordVault.swift')
        for line in vault.splitlines():
            if any('VaultContainer.' + name + '(' in line for name in ['header']):
                self.assertIn('protocolPolicy: protocolPolicy', line)
            if any('VaultContainer.' + name + '(' in line for name in ['open', 'openWithKey', 'seal']):
                self.assertIn('crypto: crypto', line)

    def test_no_native_protocol_implementation_or_default_remains(self):
        kit = ROOT / 'ios/Sources/OfflineOTPKit'
        for file in kit.glob('*.swift'):
            text = file.read_text()
            for deleted in ['NativeVaultProtocolAdapter', 'func nativeCheckedHeader(', 'func nativeHeader(', 'func nativeParse(']:
                self.assertNotIn(deleted, text, str(file))
            self.assertNotIn('VaultProtocolAdapter =', text, str(file))
        corpus_test = source('ios/App/Tests/SharedVaultProtocolAdapterTests.swift')
        self.assertIn('testSharedPolicyMatchesTheIndependentHeaderCorpus', corpus_test)
        self.assertNotIn('NativeVaultProtocolAdapter', corpus_test)
        adapter = source('ios/App/Sources/SharedVaultProtocolAdapter.swift')
        for error in ['.truncated', '.unsupportedVersion', '.unsupportedIterations', '.invalidParameters']:
            self.assertIn('throw EncryptedBackupError' + error, adapter)

    def test_swift_version_errors_use_unambiguous_common_projection(self):
        for file in ['ios/App/Sources/SharedVaultProtocolAdapter.swift', 'ios/App/Sources/SharedVaultCrypto.swift']:
            adapter = source(file)
            self.assertIn('if result.unsupportedVersion { throw EncryptedBackupError.unsupportedVersion }', adapter)
            self.assertNotRegex(adapter, r'case\s+\.version\b')
            self.assertNotIn('.version()', adapter)
        protocol = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt')
        backup = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupPasswordOpen.kt')
        self.assertIn('val unsupportedVersion: Boolean get() = failure == ProtocolFailure.VERSION', protocol)
        self.assertIn('val unsupportedVersion: Boolean get() = failure == BackupPasswordOpenFailure.VERSION', backup)

    def test_shared_policy_has_no_crypto_or_secret_api_and_redacts_descriptors(self):
        policy = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt')
        for forbidden in ['import java.', 'import platform.', 'SecretKey', 'fun derive', 'fun encrypt', 'fun decrypt', 'password:']:
            self.assertNotIn(forbidden, policy)
        self.assertIn('ProtocolHeader(redacted)', policy)
        self.assertIn('memoryKiB.toLong() * iterations', policy)
        self.assertIn('MAX_BACKUP_PBKDF2 = 1_000_000', policy)
        self.assertIn('MAX_VAULT_PBKDF2 = 20_000_000', policy)

    def test_native_bridge_and_android_regressions_are_bundled(self):
        project = source('ios/project.yml')
        self.assertIn('../desktop/src/test/resources/golden/portable-vault-protocol.json', project)
        self.assertIn('SharedVaultProtocolAdapter()', source('ios/App/Tests/SharedVaultProtocolAdapterTests.swift'))
        android = source('app/src/androidTest/kotlin/com/fairuniversal/offlineotp/BackupRestoreDeviceTest.kt')
        self.assertIn('portableVaultProtocolCorpusAndCryptoProvidersAgreeOnAndroid', android)
        self.assertIn('golden/portable-vault-protocol.json', android)
        self.assertIn('golden/vault-container.json', android)
