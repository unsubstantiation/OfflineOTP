"""Hardware transports retain native material; common owners admit and retire GUI commands."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
CONTROL = ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control'


class SharedHardwareCommandLifecycleTest(unittest.TestCase):
    def test_oath_lifetime_is_consumed_on_all_three_hosts(self):
        desktop = (CONTROL / 'DesktopHardwareOath.kt').read_text()
        apple = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt').read_text()
        for host in (desktop, apple, android):
            self.assertIn('HardwareOathCommandFlow(', host)
            self.assertIn('HardwareCommandAuthority', host)
        for marker in ('request.flow.begin(', 'request.flow.complete(', 'request.flow.close(', 'request.flow.retireAccounts'):
            self.assertIn(marker, desktop)
        self.assertNotIn('request.busy =', desktop)
        self.assertNotIn('request.message =', desktop)
        self.assertLess(desktop.index('if (request.flow.retireAccounts)'), desktop.index('worker.execute'))
        run = apple.split('private func runHardware(', 1)[1].split('private func close()', 1)[0]
        for marker in ('flow.begin(port: authority,', 'flow.complete(ticket: ticket, port: authority,',
                       'if flow.retireAccounts { hardwareAccounts = [] }', 'self.hardwareOathCommand === flow',
                       'counterConsent: consent', '[weak self]'):
            self.assertIn(marker, run)
        self.assertLess(run.index('if flow.retireAccounts'), run.index('hardwareReader.start('))
        for marker in ('command?.begin(', 'command?.complete(', 'command?.retireAccounts',
                       'completion?.clearAccounts', 'oathOperation = HardwareOathOperation.DELETE',
                       'oathOperation = HardwareOathOperation.RENAME', 'counterBased = hotp, counterConsent = hotp'):
            self.assertIn(marker, android)

    def test_common_ticket_owner_reserves_before_native_authority_and_reports_uncertainty(self):
        owner = (PORTABLE / 'HardwareOathCommandFlow.kt').read_text()
        begin = owner.split('fun begin(', 1)[1].split('fun complete(', 1)[0]
        self.assertLess(begin.index('checking = true'), begin.index('live(port)'))
        for marker in ('ticket != serial', 'HardwareCommandAdmission.current(port, generation)',
                       'HardwareOathOperationPolicy.admitted(', 'HardwareOperationPresentation.interruption('):
            self.assertIn(marker, owner)
        self.assertNotIn('import java.', owner)

    def test_enrollment_completion_is_reserved_before_native_envelope_persistence(self):
        desktop = (CONTROL / 'DesktopHardwareEnrollment.kt').read_text()
        apple = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt').read_text()
        for host in (desktop, apple, android):
            for marker in ('HardwareEnrollmentFlow(', 'flow.reserve(', 'flow.start(', 'flow.beginCompletion(', 'flow.complete('):
                self.assertIn(marker, host)
        native = android.split('private fun enroll(', 1)[1].split('private fun confirmRemoval(', 1)[0]
        self.assertLess(native.index('flow.beginCompletion('), native.index('HardwareUnlockStore.save('))
        self.assertIn('onCanceled = { flow.close() }', native)
        swift = apple.split('case "hardwareEnrollNFC", "hardwareEnrollUSB":', 1)[1].split('case "hardwareRemoveConfirm":', 1)[0]
        self.assertLess(swift.index('flow.reserve('), swift.index('store.hardwareEnrollmentKey()'))
        self.assertLess(swift.index('flow.beginCompletion('), swift.index('installHardwareUnlockEnvelope('))
        self.assertIn('self.hardwareEnrollment === flow', swift)
        self.assertIn('ownedKey.resetBytes', swift)
        self.assertIn('flow.complete(ticket: ticket, port: authority, success: saved)', swift)
        self.assertIn('flow.complete(ticket, authority, saved)', native)
        self.assertIn('flow.complete(ticket, completionAuthority, result is HardwareKeyManager.Result.Ok)', desktop)
        self.assertLess(desktop.index('flow.complete(ticket, completionAuthority,'),
                        desktop.index('work = null', desktop.index('flow.complete(ticket, completionAuthority,')))
        common = (PORTABLE / 'HardwareEnrollmentFlow.kt').read_text()
        complete = common.split('fun complete(ticket:', 1)[1].split('fun fail(', 1)[0]
        self.assertIn('port: HardwareCommandAuthority', complete)
        self.assertIn('HardwareCommandAdmission.current(port, completionGeneration) && !closed', complete)
        self.assertLess(complete.index('checking = true'), complete.index('HardwareCommandAdmission.current'))
        self.assertNotIn('status = Status.', desktop)
        foundation = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt').read_text()
        self.assertIn('typealias HardwareEnrollmentPhase = com.fairuniversal.offlineotp.ui.portable.HardwareEnrollmentStage', foundation)

    def test_seed_copy_admission_and_phases_are_common_across_hosts(self):
        desktop = (CONTROL / 'DesktopHardwareCopy.kt').read_text()
        apple = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt').read_text()
        for host in (desktop, apple, android):
            self.assertIn('HardwareSeedCopyFlow(', host)
        seed_flow = (PORTABLE / 'HardwareSeedCopyFlow.kt').read_text()
        self.assertIn('HardwareCommandAdmission.current(port, generation)', seed_flow)
        for marker in ('request.flow.select(', 'request.flow.beginWrite(', 'request.flow.start(', 'request.flow.complete(', 'request.flow.close('):
            self.assertIn(marker, desktop)
        self.assertNotRegex(desktop, r'request\.status\s*=(?!=)', 'DesktopHardwareCopy assigns the shared phase')
        self.assertNotRegex(desktop, r'request\.selected\s*=(?!=)', 'DesktopHardwareCopy assigns the shared selection')
        for marker in ('flow.select(', 'flow.beginWrite(', 'flow.start(', 'flow.complete('):
            self.assertIn(marker, android)
        self.assertIn('if (!transferred) flow.close(', android)
        self.assertIn('oathOperation = null', android)
        self.assertIn('self.hardwareSeedCopy === flow', apple)
        self.assertIn('store.entries[index].compact() == hardwareCopyFields', apple)
        self.assertIn('consent: draft["hardwareSeedConsent"] == "true"', apple)
        foundation = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt').read_text()
        self.assertIn('typealias HardwareCopyPhase = com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyStage', foundation)
        self.assertIn('HardwareSeedCopyPresentation.message(', foundation)
        self.assertIn('HardwareSeedCopyPresentation.message(', android)
        self.assertIn('flow.completionMessage(nativeError: error, words:', apple)
        self.assertNotIn('self.hardwareMessage = error ??', apple)

    def test_android_startup_catch_does_not_reclassify_consumed_callback_exceptions(self):
        native = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt').read_text()
        operation = native.split('private fun <T> runOperation(', 1)[1].split('private fun listAccounts(', 1)[0]
        self.assertLess(operation.index('completionEntered = true'), operation.index('finished(result, success)'))
        catch = operation.split('catch (error: Exception)', 1)[1]
        self.assertLess(catch.index('if (completionEntered) throw error'), catch.index('finished(null, false)'))

    def test_android_executor_rejection_releases_inputs_and_reports_completion(self):
        native = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/HardwareKeyDiscovery.kt').read_text()
        self.assertIn('CompletionDeliveryQueue(JvmOperationLock())', native)
        self.assertIn('val ticket = deliveries.offer(deliver = {', native)
        self.assertIn('discard = { op.abort(); op.releaseOnce(); discardValue() }', native)
        self.assertIn('if (ticket == null)', native)
        self.assertIn('main.post { deliveries.deliver(ticket) }', native)
        self.assertIn('while (deliveries.drainOne())', native)
        self.assertIn('try { deliveries.close() } finally { worker.shutdownNow() }', native)
        self.assertIn('op.releaseOnce()\n                    deliver(null, false)', native)
        self.assertIn('if (op.active.compareAndSet(true, false))', native)


if __name__ == '__main__':
    unittest.main()
