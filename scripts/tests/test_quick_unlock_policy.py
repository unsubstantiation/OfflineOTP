"""A failed quick unlock is an attempt, not a verdict — and the rule that says so is shared.

The report had two halves and one cause. The phone's unlock page kept its page after a refused
fingerprint, but its *frame* read the page's later cancellation as a dead end ("Authentication
failed. Closing OfflineOTP."), and a cancelled optional enrollment threw away a password that had
already opened the vault — while the desktop, which never closed, said a hardware key had failed
when the OS prompt had merely been cancelled, and offered no way to turn the platform method on from
the lock page at all. Each host had its own `when` over its own enum; the three disagreed.

`QuickUnlockPolicy` in `:ui-contract` is the one rule. These guards hold it, the frame's half of it
(`UnlockRetryPolicy.frameFate`), and the three hosts' use of it. Nothing here can run a sensor, so
this file reads the sources: the decision lives in exactly one class, and every host asks it.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
POLICY = CONTRACT / 'QuickUnlockPolicy.kt'
RETRY = CONTRACT / 'UnlockRetryPolicy.kt'
STRINGS = CONTRACT / 'VaultFailureStrings.kt'
ANDROID = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
DESKTOP = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'
FOUNDATION = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock'
IOS = ROOT / 'ios/App/Sources'


def without_comments(text):
    text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
    return '\n'.join(line.split('//', 1)[0] for line in text.splitlines())


def source(path):
    return without_comments(path.read_text(encoding='utf-8'))


class TheSharedQuickUnlockRuleTest(unittest.TestCase):
    def setUp(self):
        self.policy = source(POLICY)

    def test_the_rule_is_one_class_in_the_shared_contract(self):
        found = [p for p in ROOT.rglob('*.kt')
                 if 'class QuickUnlockPolicy(' in p.read_text(encoding='utf-8')
                 and 'scripts/kotlin-sandbox' not in str(p)]
        self.assertEqual([POLICY], found, 'the quick-unlock rule was copied into more than one module')
        for host in (ANDROID, DESKTOP, IOS):
            asking = [p for p in host.rglob('*') if p.suffix in ('.kt', '.swift')
                      and 'QuickUnlockPolicy' in p.read_text(encoding='utf-8')]
            self.assertTrue(asking, f'{host} never asks the shared quick-unlock rule')

    def test_a_failed_quick_unlock_asks_the_retry_rule_and_never_ends_the_page(self):
        fate = self.policy.split('fun fate(failure: QuickUnlockFailure)', 1)[1].split('fun retryable', 1)[0]
        self.assertIn('retries.fate(kind(failure))', fate)
        kind = self.policy.split('fun kind(failure: QuickUnlockFailure)', 1)[1].split('fun message', 1)[0]
        self.assertNotIn('UnlockFailureKind.CREDENTIALS_MISSING', kind)
        self.assertNotIn('UnlockFailureKind.VAULT_UNREADABLE', kind)
        # One arm, every outcome: nothing a sensor says can end the page.
        self.assertEqual(1, kind.count('UnlockFailureKind.BIOMETRIC_FAILED'))
        for outcome in ('UNAVAILABLE', 'NOT_ENROLLED', 'CANCELLED', 'LOCKED_OUT', 'FAILED', 'MISSING'):
            self.assertIn(f'QuickUnlockFailure.{outcome}', kind, outcome)

    def test_the_offer_is_a_table_not_a_host_decision(self):
        rule = self.policy.split('class QuickUnlockPolicy(', 1)[1]
        offer = rule.split('fun offer(failure: QuickUnlockFailure)', 1)[1].split('fun kind', 1)[0]
        keep, rest = offer.split('-> QuickUnlockOffer.KEEP', 1)
        withdraw = rest.split('-> QuickUnlockOffer.WITHDRAW', 1)[0]
        for kept in ('CANCELLED', 'LOCKED_OUT', 'FAILED'):
            self.assertIn(f'QuickUnlockFailure.{kept}', keep, f'{kept} must keep the button')
        for withdrawn in ('UNAVAILABLE', 'NOT_ENROLLED', 'MISSING'):
            self.assertIn(f'QuickUnlockFailure.{withdrawn}', withdraw, f'{withdrawn} must withdraw it')
        # The six outcomes are the whole table: no seventh way to answer.
        self.assertEqual(6, len(re.findall(r'QuickUnlockFailure\.\w+', offer)))

    def test_the_sentences_are_the_catalogue_s(self):
        strings = source(STRINGS)
        for member in ('quickUnlockUnavailable', 'quickUnlockNotEnrolled', 'quickUnlockCancelled',
                       'quickUnlockLockedOut', 'quickUnlockStale'):
            self.assertIn(f'val {member}: String = "', strings, member)
            self.assertIn(f'QuickUnlockFailure.', source(POLICY))
        self.assertIn('strings.quickUnlock(failure)', self.policy)
        message = strings.split('fun quickUnlock(failure: QuickUnlockFailure)', 1)[1]
        self.assertIn('QuickUnlockFailure.CANCELLED -> quickUnlockCancelled', message)
        self.assertIn('QuickUnlockFailure.FAILED, QuickUnlockFailure.MISSING -> quickUnlockStale', message)
        # A refused prompt is not a hardware key: no quick-unlock sentence names a FIDO PIN.
        for member in ('quickUnlockUnavailable', 'quickUnlockNotEnrolled', 'quickUnlockCancelled',
                       'quickUnlockLockedOut', 'quickUnlockStale'):
            self.assertNotIn('FIDO', re.search(r'val %s: String = "(.*?)"' % member, strings).group(1))

    def test_the_policy_carries_no_secret_and_no_host(self):
        for never in ('import android', 'import androidx', 'import java.', 'Foundation', 'UIKit'):
            self.assertNotIn(never, self.policy)
        self.assertIn('override fun toString() = "QuickUnlockPolicy(redacted)"', self.policy)

    def test_the_frame_takes_the_page_that_ended_without_a_key_back(self):
        retry = source(RETRY)
        fate = retry.split('fun frameFate(exit: UnlockPageExit)', 1)[1].split('fun message', 1)[0]
        reopened = fate.split('UnlockFrameFate.LEAVE_APP', 1)[0]
        self.assertIn('UnlockPageExit.UNFINISHED -> UnlockFrameFate.REOPEN_PAGE', fate)
        self.assertIn('UnlockPageExit.DELIBERATE -> UnlockFrameFate.LEAVE_APP', fate)
        self.assertIn('UnlockPageExit.DEAD_END -> UnlockFrameFate.SHOW_DEAD_END', fate)
        self.assertNotIn('LEAVE_APP', reopened)
        self.assertEqual(3, len(fate.split('->')) - 1, 'the frame fate table grew a fourth outcome')


class AndroidUsesTheRuleTest(unittest.TestCase):
    def test_the_biometric_error_is_mapped_onto_the_shared_outcome(self):
        store = source(ANDROID / 'Utilities/BiometricKeyStore.kt')
        mapping = store.split('val quickUnlock: QuickUnlockFailure', 1)[1].split('object BiometricWording', 1)[0]
        for case in ('UNAVAILABLE', 'NOT_ENROLLED', 'CANCELLED', 'LOCKED_OUT', 'FAILED', 'MISSING'):
            self.assertIn(f'{case} -> QuickUnlockFailure.{case}', mapping, case)

    def test_the_page_keeps_the_shortcut_by_the_rule_not_by_a_when(self):
        activity = source(ANDROID / 'Activities/AuthenticateActivity.kt')
        branch = activity.split('val outcome = error.quickUnlock', 1)[1].split('sharedAuthentication?.showFeedback', 1)[0]
        self.assertIn('val policy = QuickUnlockPolicy.shared', branch)
        self.assertIn('if (policy.offer(outcome) == QuickUnlockOffer.WITHDRAW)', branch)
        self.assertIn('if (outcome == QuickUnlockFailure.MISSING) BiometricKeyStore.clear(this)', branch)
        self.assertIn('biometricAllowed = false', branch)
        # No closing on this path: the page stays and the person types the password.
        self.assertNotIn('finishWithResult', branch)
        self.assertNotIn('finish()', branch)

    def test_the_optional_enrollment_cannot_cost_the_unlock(self):
        activity = source(ANDROID / 'Activities/AuthenticateActivity.kt')
        self.assertIn('keepVerifiedKey = true', activity)
        owner = source(ANDROID / 'Utilities/PasswordBiometricEnrollment.kt')
        self.assertIn('complete(keepVerifiedKey && key !== null && generation >= 0 && VaultSession.isCurrent(generation) &&',
                      owner)
        start = owner.split('fun start(verifiedKey: ByteArray', 1)[1].split('private fun complete', 1)[0]
        self.assertIn('this.generation = generation', start)

    def test_the_frame_writes_down_why_the_page_ended(self):
        activity = source(ANDROID / 'Activities/AuthenticateActivity.kt')
        self.assertIn('exitReason = UnlockPageExit.DEAD_END', activity)
        self.assertIn('exitReason = UnlockPageExit.DELIBERATE', activity)
        self.assertIn('Constants.EXTRA_AUTH_DELIBERATE_EXIT, exitReason == UnlockPageExit.DELIBERATE', activity)
        self.assertIn('Constants.EXTRA_AUTH_DEAD_END, exitReason == UnlockPageExit.DEAD_END', activity)
        frame = source(ANDROID / 'Activities/MainActivity.kt')
        branch = frame.split('} else if (requestCode == Constants.INTENT_MAIN_AUTHENTICATE) {', 1)[1] \
            .split('} else if (requestCode ==', 1)[0]
        self.assertIn('UnlockFrameFate.REOPEN_PAGE -> requireAuthentication = true', branch)


class DesktopUsesTheRuleTest(unittest.TestCase):
    def setUp(self):
        self.main = source(DESKTOP / 'ComposeMain.kt')
        self.unlock = self.main.split('private fun DesktopUnlockContent(', 1)[1].split('if (restoreOpen)', 1)[0]

    def test_a_refused_prompt_is_the_shipped_quick_unlock_sentence(self):
        self.assertIn('fun platformQuickUnlockFailure(', self.main)
        helper = self.main.split('private fun platformQuickUnlockFailure(', 1)[1].split('@Composable', 1)[0]
        self.assertIn('!recordFiled -> com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure.MISSING', helper)
        self.assertIn('HardwareKeyManager.Result.Canceled -> com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure.CANCELLED',
                      helper)
        self.assertIn('else -> com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure.FAILED', helper)
        # The platform path asks the shared rule for the words, and no longer calls every refusal a
        # hardware-key failure (which named a FIDO PIN the platform method does not have).
        self.assertIn('failure = quickUnlockPolicy.message(outcome)', self.unlock)
        self.assertIn('terminalFailure = !quickUnlockPolicy.retryable(outcome)', self.unlock)
        platform = self.unlock.split('val platformUnlock = remember(controller, platformProvider)', 1)[1]
        self.assertNotIn('UnlockFailureKind.HARDWARE_FAILED', platform,
                         'a refused platform prompt is still reported as a hardware key')

    def test_the_button_and_the_opt_in_follow_the_shared_offer(self):
        self.assertIn('val quickUnlockPolicy = com.fairuniversal.offlineotp.ui.portable.QuickUnlockPolicy.shared', self.unlock)
        self.assertIn('quickUnlockPolicy.offered(platformAvailable, platformEnrolled)', self.unlock)
        self.assertIn('quickUnlockPolicy.canEnroll(platformAvailable, platformEnrolled)', self.unlock)
        self.assertIn('if (quickUnlockPolicy.offer(outcome) == com.fairuniversal.offlineotp.ui.portable.QuickUnlockOffer.WITHDRAW)',
                      self.unlock)
        self.assertIn('platformOffered = false', self.unlock)

    def test_the_lock_page_carries_the_phones_opt_in(self):
        # The phones both offer "enable quick unlock" beside the field; this build showed nothing and
        # could only enroll from a settings page behind the vault.
        self.assertIn('.withCredentialOptions(', self.unlock)
        self.assertIn('com.fairuniversal.offlineotp.ui.unlock.BiometricEnrollmentOption(', self.unlock)
        self.assertIn('credentialOptions = options', source(FOUNDATION / 'StartupSurface.kt'))
        self.assertIn('credentialOptions = surface.credentialOptions', source(FOUNDATION / 'StartupSurface.kt'))
        # The opt-in is an intent: it travels to the enrollment that runs after the password, never
        # on the tap.
        self.assertIn('onLoaded(result, enrollQuickUnlock)', self.unlock)
        app = self.main.split('private fun ApplicationScope.ComposeVaultApp(', 1)[1]
        self.assertIn('var quickUnlockEnrollmentRequested by remember', app)
        self.assertIn('if (enrollQuickUnlock) quickUnlockEnrollmentRequested = true', app)
        self.assertIn('fun openPlatformEnrollment(', app)
        self.assertIn('LaunchedEffect(session, quickUnlockEnrollmentRequested)', app)


class IPhoneUsesTheRuleTest(unittest.TestCase):
    def test_the_error_is_mapped_onto_the_shared_outcome(self):
        wording = source(IOS / 'BiometricUnlock.swift')
        mapping = wording.split('public var quickUnlock: QuickUnlockFailure', 1)[1].split('public var message', 1)[0]
        for case in ('unavailable', 'notEnrolled', 'cancelled', 'lockedOut', 'failed', 'missing'):
            self.assertIn(f'case .{case}: return .{case}', mapping, case)

    def test_the_button_is_withdrawn_by_the_rule_and_nothing_closes(self):
        store = source(IOS / 'VaultStore.swift')
        biometrics = store.split('public func unlockWithBiometrics()', 1)[1].split('@discardableResult', 1)[0]
        self.assertIn('QuickUnlockPolicy.companion.shared.offer(failure: error.quickUnlock)', biometrics)
        self.assertIn('== .withdraw', biometrics)
        for never in ('exit(', 'fatalError(', 'isUnlocked = false', 'hasVault = false'):
            self.assertNotIn(never, biometrics, 'a failed prompt closed something it must not')


if __name__ == '__main__':
    unittest.main()
