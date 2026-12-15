"""Unused engines are retired; SSHBoss, vault crypto and fail-closed backup policy remain."""
from pathlib import Path
import unittest
import yaml

ROOT = Path(__file__).resolve().parents[2]


class NoOpenPgpEnginesTest(unittest.TestCase):
    def test_engine_sources_bindings_and_generation_are_removed(self):
        for path in ('rust/Cargo.toml', 'rust/offlineotp-openpgp', 'rust/bindings',
                     'scripts/openpgp', 'ios/Sources/offlineotp_openpgp',
                     'ios/Sources/OfflineOTPKit/OpenPgp.swift',
                     'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/OpenPgpPort.kt',
                     'app/src/main/kotlin/com/fairuniversal/offlineotp/openpgp',
                     'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/openpgp',
                     'scripts/kotlin-sandbox/stubs/org/pgpainless',
                     'scripts/kotlin-sandbox/stubs/org/bouncycastle/openpgp'):
            self.assertFalse((ROOT / path).exists(), path)

    def test_active_builds_do_not_compile_stage_or_load_engine_outputs(self):
        for path in ('app/build.gradle', 'desktop/build.gradle', 'desktop-compose/build.gradle',
                     'ios/Package.swift', 'scripts/kotlin-sandbox/run.sh',
                     'scripts/kotlin-sandbox/compile-desktop.sh', 'scripts/packaging/verify-desktop-build.sh'):
            text = (ROOT / path).read_text()
            for forbidden in ('offlineotp_openpgp', 'rust/bindings', 'stageOpenPgpNative',
                              'jna.library.path', 'org.pgpainless', 'net.java.dev.jna:jna',
                              'OFFLINEOTP_OPENPGP_NATIVE', 'bcpg-jdk18on'):
                self.assertNotIn(forbidden, text, path)
        catalog = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt').read_text()
        for name in ('rPGP & Rust Crypto', 'Mozilla UniFFI'):
            self.assertNotIn(name, catalog)

    def test_production_sources_do_not_reference_retired_crypto_apis(self):
        forbidden = ('org.pgpainless', 'org.bouncycastle.openpgp', 'uniffi.offlineotp_openpgp',
                     'RustOpenPgpPort', 'OpenPgpSigningPort', 'RpgpOpenPgpPort')
        for base in ('app/src/main', 'core/src/main', 'desktop/src/main',
                     'desktop-compose/src/main', 'ios/Sources', 'ios/App/Sources'):
            for path in (ROOT / base).rglob('*'):
                if path.suffix in ('.kt', '.swift'):
                    text = path.read_text()
                    for symbol in forbidden:
                        self.assertNotIn(symbol, text, str(path.relative_to(ROOT)))

    def test_platform_workflows_keep_builds_without_retired_rust_jobs(self):
        for path in (ROOT / '.github/workflows').glob('*.yml'):
            workflow = yaml.safe_load(path.read_text())
            for job in workflow['jobs'].values():
                for step in job.get('steps', []):
                    text = str(step)
                    for forbidden in ('cargo ', 'scripts/openpgp/', 'rust-toolchain@', 'rust-cache@'):
                        self.assertNotIn(forbidden, text, str(path))
        ios = (ROOT / '.github/workflows/ios.yml').read_text()
        for required in ('build-ci-framework.sh device-release',
                         'xcodebuild -project', 'report-ipa-contents.py'):
            self.assertIn(required, ios)
        simulator = (ROOT / '.github/workflows/ios-simulator.yml').read_text()
        self.assertIn(':shared-domain:iosSimulatorArm64Test', simulator)
        self.assertIn('build-ci-framework.sh simulator-debug', simulator)
        android = (ROOT / '.github/workflows/android.yml').read_text()
        for required in ('connected', 'assemble'):
            self.assertIn(required, android)

    def test_sshboss_uses_independent_crypto_and_preserves_expanded_fields(self):
        swift = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt').read_text() + (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSshBossEngine.kt').read_text()
        kotlin_dir = ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities'
        kotlin = "".join((kotlin_dir / name).read_text() for name in
                         ("SshBossCredentials.kt", "SshBossVault.kt", "SshBossIni.kt",
                          "SshBoss1Codec.kt", "SshBossText.kt"))
        for text in (kotlin, swift):
            self.assertIn('SSHBVLT2', text)
            self.assertIn('sshboss1$', text)
            self.assertNotIn('OpenPgp', text)
        for required in ('Argon2id.deriveFromPassword', 'CryptoPrimitives.encryptWithAad',
                         'CryptoPrimitives.decryptWithAad'):
            self.assertIn(required, kotlin)
        for required in ('PortableArgon2id().deriveFromPassword', 'decryptWithIvBlocking', 'encryptWithIvBlocking'):
            self.assertIn(required, swift)
        fixtures = ((ROOT / 'core/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/SshBossCredentialsTest.kt').read_text()
                    + (ROOT / 'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/SshBossOwnershipTest.kt').read_text()
                    + (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshBossInterchangeCodec.kt').read_text())
        for field in ('sshboss_session_json', 'sshboss_ca_cert_b64', 'sshboss_tls_cert_b64',
                      'sshboss_tls_key_b64', 'sshboss_cached_hostkeys_b64', 'sshboss_transfer_preset_b64'):
            self.assertIn(field, fixtures)
        preferences = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt').read_text()
        self.assertNotIn('Setting("pref_openpgp_', preferences)
