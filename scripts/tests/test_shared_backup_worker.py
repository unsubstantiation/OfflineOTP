"""Production-routing checks only; behavior/ownership are exercised by common and adapter tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'
IOS = ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain'


class SharedBackupWorkerTest(unittest.TestCase):
    def test_platforms_route_to_common_writer_and_worker_without_swift_crypto(self):
        core = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EncryptedBackupCodec.kt').read_text()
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

    def test_android_task_modes_use_shared_worker_and_verified_automatic_destination(self):
        tasks = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks'
        generic = (tasks / 'GenericBackupTask.kt').read_text()
        encrypted = (tasks / 'EncryptedBackupTask.kt').read_text()
        login = (tasks / 'LoginEncryptedBackupTask.kt').read_text()
        self.assertIn('AutomaticBackupWorker().execute(', generic)
        self.assertIn('if (isAutomatic()) return VerifiedAutomaticBackupDestination(document)', generic)
        self.assertIn('StorageAccessHelper.loadFile(applicationContext, uri)', generic)
        self.assertIn('override fun active() = canWrite()', generic)
        self.assertIn('return writePayload { EncryptedBackupCodec.seal(', encrypted)
        self.assertIn('override fun doBackup(): Boolean = writePayload {', encrypted)
        self.assertIn('return writePayload { lease.key.encrypt(plaintext) }', login)
        self.assertIn('override fun isAutomatic(): Boolean = automatic', login)
        self.assertNotIn('StorageAccessHelper.saveFile(', encrypted + login)
        pruner = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AutomaticBackupPruner.kt').read_text()
        self.assertIn('if (!permitted.getAsBoolean()) break', pruner)

    def test_apple_dispatch_uses_the_posix_qos_declaration(self):
        # The QoS enum comes from pthread headers in posix; libdispatch is in darwin.
        # A source guard is not a replacement for compileIosMainKotlinMetadata/native CI.
        dispatch = (IOS / 'IosAutomaticBackupDispatch.kt').read_text()
        self.assertIn('import platform.posix.QOS_CLASS_UTILITY', dispatch)
        self.assertNotIn('import platform.darwin.QOS_CLASS_UTILITY', dispatch)
        self.assertIn('import platform.darwin.dispatch_queue_attr_make_with_qos_class', dispatch)
        self.assertIn('dispatch_queue_attr_make_with_qos_class(null, QOS_CLASS_UTILITY, 0)', dispatch)

    def test_android_launchers_delegate_claim_and_completion_orchestration(self):
        common = (DOMAIN / 'PendingAutomaticBackup.kt').read_text()
        self.assertIn('class PendingBackupLauncher(', common)
        self.assertIn('if (success) port.complete()', common)
        self.assertIn('finally { port.release() }', common)
        for relative in ['Utilities/EntryPersistence.kt', 'Tasks/EncryptedBackupWorker.kt']:
            adapter = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp' / relative).read_text()
            self.assertIn('PendingBackupLauncher(', adapter)
            self.assertIn('PendingBackupLaunchPort', adapter)
            self.assertIn('override fun claim() = PendingAutomaticBackup.claim(context, marker.token)', adapter)
            self.assertNotIn('if (success) PendingAutomaticBackup.complete(', adapter)
            self.assertNotIn('if (result.success) PendingAutomaticBackup.complete(', adapter)

    def test_android_task_lifetime_bookkeeping_is_common(self):
        root = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
        for relative in ['Utilities/EntryPersistence.kt', 'Tasks/LoginEncryptedBackupTask.kt']:
            text = (root / relative).read_text()
            self.assertIn('BackupTaskCompletion(backupTaskMutex(), onFinished)', text)
            self.assertIn('completion.started()', text)
            self.assertIn('completion.cancelled()', text)
            self.assertIn('completion.finish(false)', text)
            self.assertNotIn('AtomicBoolean', text)

    def test_provider_integration_probe_is_test_only_and_in_selected_device_class(self):
        tests = ROOT / 'app/src/androidTest'
        manifest = (tests / 'AndroidManifest.xml').read_text()
        provider = (tests / 'java/com/fairuniversal/offlineotp/BackupProbeProvider.java').read_text()
        device = (tests / 'kotlin/com/fairuniversal/offlineotp/AutomaticBackupDeviceTest.kt').read_text()
        self.assertIn('BackupProbeProvider', manifest)
        self.assertIn('getCacheDir()', provider)
        self.assertNotIn('BackupProbeProvider', (ROOT / 'app/src/main/AndroidManifest.xml').read_text())
        self.assertIn('automaticProviderReadbackFailuresAndCancellationCannotReportSuccess', device)
        self.assertIn('GenericBackupTask(isolated, uri)', device)
        self.assertIn('tests.getSharedPreferences("provider-probe-" + name, mode)', device)
        self.assertIn('payload.all { it == 0.toByte() }', device)
        for mode in ['deny-read', 'corrupt-read', 'cancel', 'manual']:
            self.assertIn('"' + mode + '"', device)
        workflow = (ROOT / '.github/workflows/android.yml').read_text()
        self.assertIn('com.fairuniversal.offlineotp.AutomaticBackupDeviceTest', workflow)

    def test_android_retention_protects_verified_copy_and_revalidates_before_delete(self):
        root = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
        pruner = (root / 'Utilities/AutomaticBackupPruner.kt').read_text()
        task = (root / 'Tasks/GenericBackupTask.kt').read_text()
        self.assertIn('protectedUri = uri', task)
        self.assertIn('if (file.getUri() == protectedUri) continue', pruner)
        self.assertIn('file.isDirectory() || file.getName() != name', pruner)
        self.assertIn('if (files.size > 100_000) return NONE', pruner)
        deletion = pruner.split('for (name in doomed)', 1)[1]
        self.assertLess(deletion.index('if (!permitted.getAsBoolean()) break'), deletion.index('file.delete()'))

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
