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
        self.assertFalse((ROOT / IOS / 'AutomaticBackupCredentialStore.swift').exists())
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosAutomaticBackupCredentials.kt')
        self.assertIn('AutomaticBackupConfigurationCodec().create(', native)
        self.assertIn('remembered.load(', native)
        self.assertIn('remembered.save(', native)
        self.assertNotIn('struct AutomaticBackupConfiguration:', read(IOS + 'VaultStore.swift'))
        shared = read(DOMAIN + 'AutomaticBackupConfigurationCodec.kt')
        self.assertIn('EntryJsonText.parse(text)', shared)
        self.assertIn('root.fields.keys.all', shared)
        self.assertNotIn('"signingKey"', shared)
        self.assertIn('"requiresSigning"', shared)
        self.assertIn('root["recipientKeys"] == null && !signing', shared)

    def test_native_controllers_delegate_timer_decisions_and_scoped_retention(self):
        for path in [DESKTOP + 'control/DesktopAutomaticBackup.kt']:
            text = read(path)
            for required in ['AutomaticBackupSession(', 'session.configure(', 'session.vaultChanged()',
                             'session.runNow()', 'session.disable()', 'workerPermitted(generation: Long)']:
                self.assertIn(required, text)
        native = read(DOMAIN + 'AutomaticBackupSession.kt')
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
        self.assertLess(receiver.index('override fun unlocked() = com.fairuniversal.offlineotp.Utilities.VaultSession.getKey() != null'), receiver.index('enqueueUniqueWork('))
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
        common = read(DOMAIN + 'AutomaticBackupSession.kt')
        for required in ['private val handoff = AutomaticBackupHandoff()', 'mutex.lock()', 'mutex.unlock()',
                         'locked { handoff.cancel(); payload.also { payload = null } }',
                         'locked { handoff.finish() }', 'locked { handoff.active() }',
                         'work === task && task.finish()', 'AutomaticBackupWorker().execute(', 'target.releaseReference()']:
            self.assertIn(required, common)
        self.assertNotIn('InterchangeWorkflow', common)
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSessionAutomaticBackup.kt')
        for required in ['private val native = NSLock()', 'native.lock()', 'native.unlock()',
                         'override fun retainForWorker()', 'override fun releaseReference()', 'if (last) lease.close()']:
            self.assertIn(required, native)

    def test_native_ownership_crypto_and_failure_visibility_are_retained(self):
        desktop = read(DESKTOP + 'control/DesktopAutomaticBackup.kt')
        for required in ['executor.write(', "password.fill('\\u0000')", 'state.generation == generation', 'reportRestoreFailure()']:
            self.assertIn(required, desktop)
        common_session = read(DOMAIN + 'AutomaticBackupSession.kt')
        for required in ['AutomaticBackupWorker().execute(', 'reportRestoreFailure()']:
            self.assertIn(required, common_session)
        self.assertIn('CryptoPrimitives.encryptWithAad', read(CORE + 'AutomaticBackupCredentialCodec.kt'))
        self.assertIn('crypto.seal', read(DOMAIN + 'AutomaticBackupCredentials.kt'))
        self.assertFalse((ROOT / 'ios/Sources/OfflineOTPKit/AutomaticBackupCredentialCodec.swift').exists())
        self.assertIn('separatePasswordRecordsRequireTheUnlockedVaultKey', read('app/src/androidTest/kotlin/com/fairuniversal/offlineotp/AutomaticBackupDeviceTest.kt'))

    def test_apple_service_execution_is_kotlin_not_a_swift_phase_wrapper(self):
        for retired in ['SessionAutomaticBackup.swift', 'SharedAutomaticBackup.swift']:
            self.assertFalse((ROOT / IOS / retired).exists())
        adapter = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSessionAutomaticBackup.kt')
        for required in ['AutomaticBackupSession(', 'IosCoordinatedAutomaticBackup().write(', 'IosAutomaticBackupServices().prepareDirectory(']:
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
        swift = read(IOS + 'VaultStore.swift')
        for marker in ['IosAutomaticBackupCredentials().loadConfiguration(', 'IosAutomaticBackupCredentials().saveConfiguration(',
                       'IosAutomaticBackupCredentials().forget(', 'value: 0', 'self.generation == expectedGeneration']:
            self.assertIn(marker, swift)
        self.assertFalse((ROOT / IOS / 'AutomaticBackupCredentialStore.swift').exists())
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

    def test_typed_remembered_configuration_owns_location_and_mutation_admission(self):
        owner = read(DOMAIN + 'RememberedAutomaticBackup.kt')
        self.assertLess(owner.index('credentials.load('), owner.index('location.validate(configuration)'))
        self.assertIn('override fun writeAtomic(bytes: ByteArray) { check(admission.active()); store.writeAtomic(bytes) }', owner)
        self.assertIn('check(admission.active())', owner)
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosAutomaticBackupCredentials.kt')
        self.assertIn('IosBackupLocation().bookmark(folder)', native)
        self.assertIn('finally { bookmark?.fill(0) }', native)
        self.assertIn('IosBackupLocation().destination(configuration.folder, bookmark)', native)
        host = read(IOS + 'ComposeVaultHost.swift')
        session = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSessionAutomaticBackup.kt')
        self.assertIn('IosAutomaticBackupCredentials().createConfiguration(', session)
        self.assertIn('IosAutomaticBackupCredentials().destination(configuration: config)', host)
        self.assertIn('return admission.active() && self.acceptsNativeResult(request)', host)
        self.assertIn('permitted: self.acceptsNativeResult(request)', host)
        store = read(IOS + 'VaultStore.swift')
        self.assertIn('KotlinBoolean(bool: admitted() && self.isUnlocked && self.generation == expectedGeneration)', store)
        self.assertNotIn('JSONEncoder', store.split('    var hasAutomaticBackupConfiguration:', 1)[1])

    def test_bookmark_and_scope_execution_is_native_and_retains_capability_url(self):
        location = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBackupLocation.kt')
        for marker in ['bookmarkDataWithOptions(', 'URLByResolvingBookmarkData(', 'NSURLBookmarkResolutionWithoutUI',
                       '!stale.value', 'SecurityScopeRelease(', 'release.takeStop()', 'private val url: NSURL',
                       'startAccessingSecurityScopedResource()', 'stopAccessingSecurityScopedResource()',
                       'if (bookmark == null) return NSURL.fileURLWithPath', 'lock.lock()', '@Throws(Exception::class)']:
            self.assertIn(marker, location)
        for file in ['VaultStore.swift', 'ComposeVaultHost.swift']:
            swift = read(IOS + file)
            for retired in ['startAccessingSecurityScopedResource', 'stopAccessingSecurityScopedResource',
                            'resolvingBookmarkData:', 'bookmarkData(options:']:
                self.assertNotIn(retired, swift)
        self.assertFalse((ROOT / IOS / 'SharedBackupLocation.swift').exists())
        session = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosSessionAutomaticBackup.kt')
        self.assertIn('IosBackupLocation().lease(directory)', session)
        self.assertIn('if (last) lease.close()', session)
        self.assertIn('override fun retainForWorker()', session)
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
        self.assertIn("testBinary.linkerOpts '-sectcreate', '__TEXT', '__info_plist', testInfo.absolutePath", simulator)
        self.assertIn('configureEach { testBinary ->', simulator)
        self.assertIn('testBinary.linkTaskProvider.configure { linkTask -> linkTask.inputs.file(testInfo) }', simulator)
        self.assertNotIn("\n            linkerOpts ", simulator)
        self.assertNotIn('configure { inputs.file(testInfo) }', simulator)
        tests = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt')
        self.assertIn('NSBundle.mainBundle.bundleIdentifier', tests)
        self.assertIn(identity, tests)
        # One test still touches the real service, and it is the one that needs the identity;
        # the rest are scripted and run anywhere.
        self.assertEqual(1, tests.count('        requireTestBundleIdentity()'))
        self.assertIn('@Test fun realFoundationCoordinationWritesOrFailsClosedWithoutWriting()', tests)

    def test_coordination_fixtures_use_simulator_home_not_host_tmpdir(self):
        source = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt')
        self.assertEqual(1, source.count('val root = simulatorFixture()'))
        fixture = source.split('private fun simulatorFixture()', 1)[1].split('/** Failure-only', 1)[0]
        self.assertIn('environment["CFFIXED_USER_HOME"]', fixture)
        self.assertIn('.URLByResolvingSymlinksInPath?.path', fixture)
        self.assertIn('$canonicalHome/Library/Caches/offlineotp-coordination-', fixture)
        self.assertNotIn('NSTemporaryDirectory()', fixture)
        self.assertIn('fileExistsAtPath(canonicalHome)', fixture)
        self.assertIn('kotlinx.cinterop.BetaInteropApi::class', source)
        self.assertEqual(1, source.count('finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }'))

    def test_apple_coordination_failure_probes_cannot_bypass_release_assertion(self):
        """The environment test may assert either outcome, but not nothing.

        The spawned test binary cannot be served by the coordination service, so demanding success
        there kept this suite red for weeks (see docs/shared-ui-completion-baseline.md). Both branches
        still assert: coordination that ran must save and read back, coordination that was refused must
        fail closed and write nothing. The *required* success proof moved to the app-hosted XCTest, and
        that file is asserted here so deleting it fails this guard rather than quietly dropping coverage.
        """
        source = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt')
        self.assertIn('if (coordinated) {', source)
        self.assertIn('assertTrue(saved, "A coordinated write must be saved")', source)
        self.assertIn('assertTrue(directory.regularNames().isEmpty(), "A refused coordination must not write")', source)
        self.assertIn('assertFalse(service.write(url, Admission(), bytes, 2, "aes"), "Refused coordination must fail closed")', source)
        xctest = read('ios/App/Tests/SharedCoordinatedBackupTests.swift')
        self.assertIn('XCTAssertTrue(service.write(directory: root, admission: Admission(true),', xctest)
        self.assertIn('XCTAssertTrue(service.prune(directory: root, admission: Admission(true), keep: 1, fileExtension: "aes"),', xctest)
        self.assertIn('XCTAssertFalse(service.write(directory: root, admission: Admission(false),', xctest)
        self.assertIn('import OfflineOTPPresentation', xctest)
        self.assertIn('val directoryProbe = probe(directory)', source)
        self.assertIn('val canonicalProbe = probe(canonical)', source)
        self.assertIn('probe(NSURL.fileURLWithPath(probePath))', source)
        self.assertIn('tempUnderSimulatorHome=$homeMatchesTemp', source)
        self.assertIn('diagnostic-probe-failed', source)
        self.assertNotIn('localizedDescription', source)
        self.assertNotIn('println(', source)
        self.assertNotIn('NSLog(', source)
        self.assertIn('if (created) NSFileManager.defaultManager.removeItemAtPath(probePath, null)', source)

    def test_provider_coordination_is_native_and_errors_cannot_report_success(self):
        for file in ['ComposeVaultHost.swift']:
            swift = read(IOS + file)
            self.assertNotIn('NSFileCoordinator', swift)
            self.assertNotIn('coordinationError', swift)
        native = read('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBackupCoordinator.kt')
        for marker in ['NSFileCoordinator(filePresenter = null)', 'coordinateWritingItemAtURL(',
                       'options = 0uL', 'failure == null && !accessorFailed',
                       'val coordinatedUrl = checkNotNull(coordinated)', 'val path = checkNotNull(coordinatedUrl.path)', 'NSDate()', 'NSUUID()']:
            self.assertIn(marker, native)
        # The Foundation call sits behind a seam so the state machine is testable where the service
        # cannot run; production must keep using the Foundation implementation and nothing else.
        self.assertIn('internal fun interface FileCoordination {', native)
        self.assertIn('internal class FoundationFileCoordination : FileCoordination {', native)
        self.assertIn('private val coordination: FileCoordination = FoundationFileCoordination()', native)
        for diagnostic in ['NSCocoaErrorDomain', 'NSPOSIXErrorDomain', 'errorCode = error.code',
                           'IosBackupCoordinationStage.INVALID_URL', 'IosBackupCoordinationStage.MISSING_ACCESSOR',
                           'accessorInvocations == 1']:
            self.assertIn(diagnostic, native)
        self.assertNotIn('localizedDescription', native)
        self.assertNotIn('NSFileCoordinatorWritingForMerging', native)
        self.assertIn('error.userInfo[NSUnderlyingErrorKey] as? NSError', native)
        self.assertIn('underlyingErrorCode = underlying?.code', native)
        self.assertNotIn('userInfo.toString()', native)
        self.assertNotIn('userInfo.entries', native)
        test = read('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt')
        self.assertIn('stage=${nativeCoordinator.stage}', test)
        self.assertIn('errorCode=${nativeCoordinator.errorCode}', test)
        self.assertIn('assertNull(coordinator.underlyingErrorCode)', test)
        self.assertIn('fun accessorExceptionFailsClosedAndCoordinatorCanBeReused()', test)
        self.assertIn('fun nonFileUrlIsRejectedWithoutInvokingAccessor()', test)
        common = read(DOMAIN + 'BackupCoordination.kt')
        self.assertIn('invocations == 1', common)
        self.assertIn('finally { accepting = false }', common)
        self.assertIn('coordinated && invocations == 1 && completed && admission.active()', common)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt').exists())
