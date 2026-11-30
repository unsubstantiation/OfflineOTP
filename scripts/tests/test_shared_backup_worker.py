"""Production-routing checks only; behavior/ownership are exercised by common and adapter tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'
IOS = ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain'


class SharedBackupWorkerTest(unittest.TestCase):
    def test_platforms_route_to_common_writer_and_worker_without_swift_crypto(self):
        core = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EncryptedBackupCodec.kt').read_text()
        self.assertIn('EncryptedBackupWriter(object : BackupEncryption', core)
        apple = (IOS / 'IosSessionAutomaticBackup.kt').read_text()
        self.assertIn('VaultBackupEncryption(VaultCryptoEngine(AppleVaultCryptoPrimitives()))', apple)
        self.assertIn('AutomaticBackupSession(', apple)
        self.assertIn('IosCoordinatedAutomaticBackup().write(', apple)
        for retired in ['SessionAutomaticBackup.swift', 'SharedAutomaticBackup.swift']:
            self.assertFalse((ROOT / 'ios/App/Sources' / retired).exists())
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('IosSessionAutomaticBackup()', host)
        self.assertIn('IosAutomaticBackupDispatch()', apple)
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopAutomaticBackup.kt').read_text()
        for owner in ['AutomaticBackupSession(', 'session.configure(', 'executor.write(']:
            self.assertIn(owner, desktop)
        for retired in ['AutomaticBackupSchedule()', 'InterchangeWorkflow(', 'var cancelled', 'var busy =', 'var enabled =', 'AutomaticBackupRuntime(', 'AutomaticBackupHandoff(', 'AutomaticBackupWorker(', 'private class Work', 'private class Input']:
            self.assertNotIn(retired, desktop)

    def test_worker_admission_and_cleanup_are_common(self):
        worker = (DOMAIN / 'AutomaticBackupWorker.kt').read_text()
        self.assertLess(worker.index('if (admission.active())'), worker.index('val bytes = payload.materialize()'))
        self.assertIn('destination.write(bytes, admission) && admission.active()', worker)
        self.assertIn('encrypted?.fill(0)', worker)
        self.assertIn('payload.dispose()', worker)
        self.assertIn('document = null', worker)
        self.assertIn("password?.fill('\\u0000')", worker)
        self.assertIn('vaultBytes?.copyOf()', worker)
        self.assertIn('consumed = true', worker)
