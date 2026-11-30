"""Chunk-8 production delegation ratchet; source checks are not native execution evidence."""
from pathlib import Path
import plistlib
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/'
CORE = 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/'
APP = 'app/src/main/kotlin/com/fairuniversal/offlineotp/'
IOS = 'ios/App/Sources/'
DESKTOP = 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/'


def read(path):
    return (ROOT / path).read_text()


class SharedAutomaticBackupTest(unittest.TestCase):
    def test_swift_backup_policy_is_retired_and_form_defaults_are_shared(self):
        self.assertFalse((ROOT / 'ios/Sources/OfflineOTPKit/AutomaticBackupPolicy.swift').exists())
        host = read(IOS + 'ComposeVaultHost.swift')
        self.assertEqual(2, host.count('Int(BackupAutomationPolicy().defaultMinutes)'))
        self.assertEqual(2, host.count('Int(BackupAutomationPolicy().defaultRetention)'))
        self.assertNotIn('AutomaticBackupPolicy.', host)
        policy = read(DOMAIN + 'AutomaticBackupPolicy.kt')
        self.assertEqual(2, policy.count('BackupAutomationPolicy().changeDelayMillis'))

    def test_common_configuration_and_scheduling_do_not_access_native_services(self):
        for name in ['AutomaticBackupPolicy', 'AutomaticBackupConfigurationCodec']:
            text = read(DOMAIN + name + '.kt')
            for forbidden in ['import java.', 'import javax.', 'import android.', 'import platform.', 'org.json.',
                              'File(', 'SecretKey', 'Timer(', 'Thread', 'signingPassphrase']:
                self.assertNotIn(forbidden, text)
        text = read(DOMAIN + 'AutomaticBackupPolicy.kt')
        schedule = text.split('class AutomaticBackupSchedule', 1)[1].split('class BackupRetentionCandidate', 1)[0]
        for forbidden in ['ByteArray', 'password', 'signingKey', 'document:']:
            self.assertNotIn(forbidden, schedule)
        self.assertIn('ticket != this.ticket', schedule)
        self.assertIn('this.generation == generation', schedule)

    def test_configuration_validation_is_shared_before_native_adoption(self):
        jvm = read(CORE + 'AutomaticBackupCredentialCodec.kt')
        self.assertIn('configuration.canonical(text)', jvm)
        self.assertNotIn('fun integer(', jvm)
        swift = read(IOS + 'AutomaticBackupCredentialStore.swift')
        self.assertIn('AutomaticBackupConfigurationCodec().decode(text: document)', swift)
        self.assertIn('AutomaticBackupConfigurationCodec().create(folder:', swift)
        for retired in ['Codable', 'JSONEncoder', 'JSONDecoder', 'let version:', 'let mode:']:
            self.assertNotIn(retired, swift)
        self.assertIn('engine.save(directory:', swift)
        self.assertIn('engine.load(directory:', swift)
        shared = read(DOMAIN + 'AutomaticBackupConfigurationCodec.kt')
        self.assertIn('EntryJsonText.parse(text)', shared)
        self.assertIn('root.fields.keys.all', shared)
        self.assertNotIn('"signingKey"', shared)
        self.assertIn('"requiresSigning"', shared)
        self.assertIn('root["recipientKeys"] == null && !signing', shared)

    def test_native_controllers_delegate_timer_decisions_and_scoped_retention(self):
        for path in [DESKTOP + 'control/DesktopAutomaticBackup.kt']:
            text = read(path)
            for required in ['AutomaticBackupSchedule()', 'automation.enable(', 'automation.changed(',
                             'automation.begin(', 'automation.complete(', 'automation.disable()',
                             'InterchangeWorkflow(']:
                self.assertIn(required, text)
        native = read(IOS + 'SessionAutomaticBackup.swift')
        for required in ('AutomaticBackupRuntime()', 'runtime.enable(', 'runtime.changed(', 'runtime.begin(',
                         'runtime.complete(', 'runtime.disable()', 'AutomaticBackupHandoff('):
            self.assertIn(required, native)
        for retired in ('private(set) var enabled', 'private(set) var busy', 'self.message =', 'self.automation.complete'):
            self.assertNotIn(retired, native)
        runtime = read(DOMAIN + 'AutomaticBackupRuntime.kt')
        self.assertIn('ticket != activeTicket', runtime)
        self.assertIn('generation != this.generation', runtime)
        self.assertIn('AutomaticBackupSchedule()', runtime)
        self.assertIn('AutomaticBackupRetention().managedPlan(', read(DOMAIN + 'AutomaticBackupExecutor.kt'))
        self.assertIn('AutomaticBackupRetention().providerPlan(', read(CORE + 'BackupRetention.kt'))
        self.assertIn('file.isDirectory()', read(APP + 'Utilities/AutomaticBackupPruner.kt'))
        self.assertIn('canDropReverted(', read(APP + 'Utilities/PendingAutomaticBackup.kt'))

    def test_android_workers_cannot_bootstrap_a_locked_vault(self):
        worker = read(APP + 'Tasks/EncryptedBackupWorker.kt')
        self.assertNotIn('KeyStoreHelper.loadEncryptionKeyFromKeyStore', worker)
        self.assertIn('val encryptionKey: SecretKey? = VaultSession.getKey()', worker)
        self.assertIn('VaultSession.isCurrent(generation) && VaultSession.getKey() != null', worker)
        receiver = read(APP + 'Receivers/EncryptedBackupBroadcastReceiver.kt')
        self.assertLess(receiver.index('VaultSession.getKey() == null'), receiver.index('enqueueUniqueWork('))
        settings = read(APP + 'Utilities/Settings.kt')
        block = settings.split('open fun setBackupPassword(value:', 1)[1].split('open fun tryAcquireBroadcastBackupSlot()', 1)[0]
        self.assertIn('AutomaticBackupCredentialCodec.seal(key, plain)', block)
        self.assertIn('vault-abp1:', block)
        self.assertIn('VaultSession.getKey() !== key', block)
        self.assertNotIn('loadOrGenerateAsymmetricKeyPair', block)
        reader = settings.split('open fun getBackupPasswordEnc()', 1)[1].split('open fun setBackupPassword(', 1)[0]
        self.assertIn('AutomaticBackupCredentialCodec.open(vaultKey, encrypted)', reader)
        self.assertIn('val vaultKey = VaultSession.getKey() ?: return ""', reader)
        self.assertIn('return admitted(', reader)

    def test_detached_handoff_uses_common_authority_under_native_lock(self):
        native = read(IOS + 'SessionAutomaticBackup.swift')
        work = native.split('    private final class Work {', 1)[1].split('    private static let worker', 1)[0]
        self.assertIn('private let delivery = AutomaticBackupHandoff()', work)
        self.assertNotIn('cancelled', work)
        self.assertNotIn('InterchangeWorkflow', work)
        for required in ['guard delivery.take()', 'delivery.cancel(); input = nil',
                         'return delivery.active()', 'return delivery.finish()']:
            self.assertIn(required, work)
        self.assertEqual(work.count('lock.lock()'), 4)
        self.assertEqual(work.count('lock.unlock()'), 4)
        self.assertIn('self.work === task, task.finish()', native)
        self.assertIn('active: { task.active() }', native)
        self.assertIn('let value = input; input = nil; return value', work)
        self.assertIn('withExtendedLifetime(input.scope)', native)

    def test_native_ownership_crypto_and_failure_visibility_are_retained(self):
        desktop = read(DESKTOP + 'control/DesktopAutomaticBackup.kt')
        for required in ['ExclusiveExportFile.writeNew', 'input.close()', 'bytes?.fill(0)', 'task.current(state.generation', 'reportRestoreFailure()']:
            self.assertIn(required, desktop)
        swift = read(IOS + 'SessionAutomaticBackup.swift')
        for required in ['SharedAutomaticBackup.write(', 'encrypted.resetBytes', 'reportRestoreFailure()']:
            self.assertIn(required, swift)
        self.assertIn('CryptoPrimitives.encryptWithAad', read(CORE + 'AutomaticBackupCredentialCodec.kt'))
        self.assertIn('crypto.seal', read(DOMAIN + 'AutomaticBackupCredentials.kt'))
        self.assertFalse((ROOT / 'ios/Sources/OfflineOTPKit/AutomaticBackupCredentialCodec.swift').exists())
        self.assertIn('separatePasswordRecordsRequireTheUnlockedVaultKey', read('app/src/androidTest/kotlin/com/fairuniversal/offlineotp/AutomaticBackupDeviceTest.kt'))

    def test_apple_service_execution_is_kotlin_not_a_swift_phase_wrapper(self):
        swift = read(IOS + 'SessionAutomaticBackup.swift')
        for retired in ['encrypted.write(', 'FileManager.default.removeItem(', 'AutomaticBackupRetention().managedPlan(', 'FileManager.default.setAttributes(']:
            self.assertNotIn(retired, swift)
        adapter = read(IOS + 'SharedAutomaticBackup.swift')
        for required in ['IosCoordinatedAutomaticBackup().write(', 'IosCoordinatedAutomaticBackup().prune(', 'IosAutomaticBackupServices()', 'value: 0']:
            self.assertIn(required, adapter)
        common = read(DOMAIN + 'AutomaticBackupExecutor.kt')
        self.assertLess(common.index('directory.writeNew('), common.index('directory.read('))
        self.assertLess(common.index('directory.read('), common.index('return pruneInternal('))
        for required in ['readback.contentEquals(encrypted)', 'readback.fill(0)', 'name != protectedName', 'admission.active()']:
            self.assertIn(required, common)
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosManagedBackupDirectory.kt')
        for required in ['O_EXCL', 'O_NOFOLLOW', 'NSFileProtectionComplete', 'fsync(', 'S_IFREG', 'S_IFDIR', 'chmod(']:
            self.assertIn(required, native)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleAutomaticBackupTest.kt').exists())

    def test_saved_credentials_execute_in_common_service_and_native_storage(self):
        swift = read(IOS + 'AutomaticBackupCredentialStore.swift')
        for retired in ['AutomaticBackupCredentialCodec.', 'BoundedFileReader.read(', 'FileByteStore(url:',
                        'FileManager.default.removeItem(', 'crypto.seal']:
            self.assertNotIn(retired, swift)
        for marker in ['IosAutomaticBackupCredentials()', 'engine.save(', 'engine.load(', 'engine.forget(', 'value: 0']:
            self.assertIn(marker, swift)
        common = read(DOMAIN + 'AutomaticBackupCredentials.kt')
        for marker in ['OfflineOTP automatic backup credentials v1', '0x41, 0x42, 0x50, 1',
                       'verified.contentEquals(plain)', 'readback.contentEquals(encrypted)',
                       'plaintext.decodeToString(throwOnInvalidSequence = true)', 'store.hasPending()',
                       'derived.fill(0)', 'plaintext?.fill(0)']:
            self.assertIn(marker, common)
        self.assertLess(common.index('verified.contentEquals(plain)'), common.index('store.writeAtomic('))
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosAutomaticBackupCredentials.kt')
        for marker in ['automatic-backup.credentials', 'lstat(', 'S_IFREG', 'MAX_RECORD_BYTES', 'file.writeAtomic(', '@Throws(Exception::class)']:
            self.assertIn(marker, native)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleAutomaticBackupCredentialsTest.kt').exists())

    def test_bookmark_and_scope_execution_is_native_and_retains_capability_url(self):
        location = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBackupLocation.kt')
        for marker in ['bookmarkDataWithOptions(', 'URLByResolvingBookmarkData(', 'NSURLBookmarkResolutionWithoutUI',
                       '!stale.value', 'SecurityScopeRelease(', 'release.takeStop()', 'private val url: NSURL',
                       'startAccessingSecurityScopedResource()', 'stopAccessingSecurityScopedResource()',
                       'if (bookmark == null) return NSURL.fileURLWithPath', 'lock.lock()', '@Throws(Exception::class)']:
            self.assertIn(marker, location)
        for file in ['AutomaticBackupCredentialStore.swift', 'SessionAutomaticBackup.swift', 'SharedBackupLocation.swift']:
            swift = read(IOS + file)
            for retired in ['startAccessingSecurityScopedResource', 'stopAccessingSecurityScopedResource',
                            'resolvingBookmarkData:', 'bookmarkData(options:']:
                self.assertNotIn(retired, swift)
        session = read(IOS + 'SessionAutomaticBackup.swift')
        self.assertIn('IosBackupLocation().lease(url: url)', session)
        self.assertIn('deinit { lease.close() }', session)
        self.assertIn('withExtendedLifetime(input.scope)', session)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupLocationTest.kt').exists())

    def test_native_bookmark_test_explicitly_returns_unit(self):
        source = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupLocationTest.kt')
        # assertFails returns Throwable; memScoped must not infer that as the test return type.
        self.assertIn('fun resolvingARealBookmarkAndInvalidBookmarkNeverSilentlyFallsBack(): Unit = memScoped {', source)
        self.assertIn('finally { bytes.fill(0) }', source)

    def test_foundation_test_binary_has_explicit_bundle_identity(self):
        info = ROOT / 'shared-domain/src/iosTest/resources/TestExecutableInfo.plist'
        identity = plistlib.loads(info.read_bytes())['CFBundleIdentifier']
        self.assertEqual('com.fairuniversal.offlineotp.domain.tests', identity)
        gradle = read('shared-domain/build.gradle')
        simulator = gradle.split("    targets.named('iosSimulatorArm64') {", 1)[1].split('    sourceSets {', 1)[0]
        self.assertIn('binaries.withType(org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable)', simulator)
        self.assertIn("linkerOpts '-sectcreate', '__TEXT', '__info_plist', testInfo.absolutePath", simulator)
        self.assertIn('linkTaskProvider.configure { inputs.file(testInfo) }', simulator)
        tests = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt')
        self.assertIn('NSBundle.mainBundle.bundleIdentifier', tests)
        self.assertIn(identity, tests)
        self.assertEqual(2, tests.count('        requireTestBundleIdentity()'))

    def test_provider_coordination_is_native_and_errors_cannot_report_success(self):
        for file in ['SessionAutomaticBackup.swift', 'SharedAutomaticBackup.swift']:
            swift = read(IOS + file)
            self.assertNotIn('NSFileCoordinator', swift)
            self.assertNotIn('coordinationError', swift)
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBackupCoordinator.kt')
        for marker in ['NSFileCoordinator(filePresenter = null)', 'coordinateWritingItemAtURL(',
                       'options = 0uL', 'error.value == null && !accessorFailed',
                       'val coordinatedUrl = checkNotNull(coordinated)', 'val path = checkNotNull(coordinatedUrl.path)', 'NSDate()', 'NSUUID()']:
            self.assertIn(marker, native)
        for diagnostic in ['NSCocoaErrorDomain', 'NSPOSIXErrorDomain', 'errorCode = failure.code',
                           'IosBackupCoordinationStage.INVALID_URL', 'IosBackupCoordinationStage.MISSING_ACCESSOR',
                           'accessorInvocations == 1']:
            self.assertIn(diagnostic, native)
        self.assertNotIn('localizedDescription', native)
        self.assertNotIn('NSFileCoordinatorWritingForMerging', native)
        self.assertIn('failure.userInfo[NSUnderlyingErrorKey] as? NSError', native)
        self.assertIn('underlyingErrorCode = underlying?.code', native)
        self.assertNotIn('userInfo.toString()', native)
        self.assertNotIn('userInfo.entries', native)
        test = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt')
        self.assertIn('nativeStage=${nativeCoordinator.stage}', test)
        self.assertIn('errorCode=${nativeCoordinator.errorCode}', test)
        self.assertIn('underlyingCode=${nativeCoordinator.underlyingErrorCode}', test)
        self.assertIn('fun accessorExceptionFailsClosedAndCoordinatorCanBeReused()', test)
        self.assertIn('fun nonFileUrlIsRejectedWithoutInvokingAccessor()', test)
        common = read(DOMAIN + 'BackupCoordination.kt')
        self.assertIn('invocations == 1', common)
        self.assertIn('finally { accepting = false }', common)
        self.assertIn('coordinated && invocations == 1 && completed && admission.active()', common)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt').exists())
