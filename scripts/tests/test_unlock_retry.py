"""A failed unlock attempt is not a verdict: the page stays up and the retry rule is shared.

The report was plain — typing the wrong password, or failing the biometric prompt, closed the app.
The source showed two closings in series on the phone and none on the other two builds: the
authentication activity finished itself on a rejected password, and the frame read that cancellation
as a terminal failure ("Authentication failed. Closing OfflineOTP.") and removed the task. The
desktop and the iPhone already kept their page, so the three builds disagreed about the same event.

`UnlockRetryPolicy` in `:ui-contract` is the one place that decides. These guards hold the decision,
the three hosts' use of it, and the absence of the closings that were removed.

Kotlin and Swift cannot be compiled here, so this file reads the sources: the rule lives in exactly
one class, and each host asks it instead of deciding for itself.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
POLICY = CONTRACT / 'UnlockRetryPolicy.kt'
ANDROID = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
DESKTOP = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'
IOS = ROOT / 'ios/App/Sources'


def without_comments(text):
    """Kotlin/Swift source with `//`, `///` and block comments removed.

    The removed code is narrated above the code that replaced it, so a guard that searched raw text
    would find the deleted `finishWithResult` calls in a comment and fail on its own explanation.
    """
    text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
    return '\n'.join(line.split('//', 1)[0] for line in text.splitlines())


def source(path):
    return without_comments(path.read_text(encoding='utf-8'))


class TheSharedRuleTest(unittest.TestCase):
    def setUp(self):
        self.policy = source(POLICY)

    def test_the_rule_is_one_class_and_it_lives_in_the_shared_contract(self):
        found = [p for p in ROOT.rglob('*.kt')
                 if 'class UnlockRetryPolicy(' in p.read_text(encoding='utf-8')
                 and 'scripts/kotlin-sandbox' not in str(p)]
        self.assertEqual([POLICY], found, 'the retry rule was copied into more than one module')
        for host in (ANDROID, DESKTOP, IOS):
            named = [p for p in host.rglob('*') if p.suffix in ('.kt', '.swift')
                     and 'UnlockRetry' in p.read_text(encoding='utf-8')]
            self.assertTrue(named, f'{host} never asks the shared rule')

    def test_a_failed_attempt_keeps_the_page_and_only_a_dead_end_ends_it(self):
        fate = self.policy.split('fun fate(failure: UnlockFailureKind)', 1)[1].split('fun retryable', 1)[0]
        stay = fate.split('-> UnlockPageFate.STAY', 1)[0]
        for retryable in ('WRONG_PASSWORD', 'BIOMETRIC_FAILED', 'HARDWARE_FAILED', 'INTERNAL'):
            self.assertIn(f'UnlockFailureKind.{retryable}', stay,
                          f'{retryable} must leave the person able to try again')
        self.assertIn('UnlockFailureKind.CREDENTIALS_MISSING,\n'
                      '        UnlockFailureKind.VAULT_UNREADABLE -> UnlockPageFate.END', fate)
        # Nothing else may end the page: the two outcomes above are the whole `when`.
        self.assertEqual(3, len(fate.split('->')), 'the fate table grew a third outcome')

    def test_the_sentence_is_the_catalogue_sentence(self):
        # A retry message is a shared sentence, not a new string per host: the phone's translated
        # face is pinned to the same words by test_vault_sentences.py.
        self.assertIn('strings.controller.authenticationFailed', self.policy)
        self.assertIn('strings.unlock(VaultOpenFailureKind.HARDWARE)', self.policy)
        self.assertIn('private val strings: VaultFailureStrings = VaultFailureStrings()', self.policy)

    def test_the_policy_carries_no_secret_and_no_host(self):
        for never in ('import android', 'import androidx', 'import java.', 'import io.',
                      'Foundation', 'UIKit', 'password:'):
            self.assertNotIn(never, self.policy)
        self.assertIn('override fun toString() = "UnlockRetryPolicy(redacted)"', self.policy)


class AndroidKeepsTheUnlockPageTest(unittest.TestCase):
    def setUp(self):
        self.activity = source(ANDROID / 'Activities/AuthenticateActivity.kt')

    def test_a_rejected_password_does_not_finish_the_activity(self):
        rejected = self.activity.split('if (result is AuthenticationOutcome.Rejected)', 1)[1] \
            .split('val verified = result as AuthenticationOutcome.Verified', 1)[0]
        # The retryable branch asks the shared rule and stays; the two terminal branches are the
        # migration failure and an unreadable configuration, which are the only ends there are.
        self.assertIn('val failure = unlockFailure(result.error)', rejected)
        self.assertIn('if (unlockRetry.retryable(failure)) {', rejected)
        self.assertIn('stayForFailure(failure, R.string.settings_toast_biometric_wrong_password)', rejected)
        stay = rejected.split('if (unlockRetry.retryable(failure)) {', 1)[1].split('} else if', 1)[0]
        self.assertNotIn('finishWithResult', stay, 'a wrong password still closes the unlock page')

    def test_an_attempt_that_could_not_be_evaluated_also_stays(self):
        failure = self.activity.split('override fun onTaskFailure(error: TaskFailure)', 1)[1] \
            .split('override fun onTaskResult', 1)[0]
        self.assertIn('stayForFailure(UnlockFailureKind.INTERNAL', failure)
        self.assertNotIn('finishWithResult', failure)

    def test_staying_means_the_sentence_the_cleared_field_and_the_focus(self):
        stay = self.activity.split('private fun stayForFailure(', 1)[1] \
            .split('private fun showTerminalFailure(', 1)[0]
        self.assertIn('sharedAuthentication?.showFeedback(getString(messageId))', stay)
        self.assertIn('clearPasswordInput()', stay)
        self.assertIn('sharedAuthentication?.requestCredentialFocus()', stay)
        self.assertIn('publishAuthentication()', stay)
        # The rule decides, not the call site: the one place that closes is the non-retryable branch.
        self.assertIn('if (!unlockRetry.retryable(failure)) {', stay)
        self.assertEqual(1, stay.count('finishWithResult(false, null)'))

    def test_the_host_only_maps_its_own_enum_onto_the_shared_kinds(self):
        mapping = self.activity.split('private fun unlockFailure(error: AuthenticationError)', 1)[1] \
            .split('}', 1)[0]
        self.assertIn('AuthenticationError.DENIED -> UnlockFailureKind.WRONG_PASSWORD', mapping)
        self.assertIn('AuthenticationError.VAULT_UNREADABLE -> UnlockFailureKind.VAULT_UNREADABLE', mapping)
        self.assertIn('private val unlockRetry = UnlockRetryPolicy()', self.activity)

    def test_the_biometric_handoff_failure_keeps_the_page_too(self):
        delivery = self.activity.split('private fun deliverBiometricKey(', 1)[1] \
            .split('private fun finishWithResult(', 1)[0]
        self.assertNotIn('finishWithResult(false', delivery)
        self.assertIn('sharedAuthentication?.showFeedback(', delivery)

    def test_the_frame_still_only_ends_the_app_when_the_page_itself_ended(self):
        frame = source(ANDROID / 'Activities/MainActivity.kt')
        branch = frame.split('} else if (requestCode == Constants.INTENT_MAIN_AUTHENTICATE) {', 1)[1] \
            .split('} else if (requestCode ==', 1)[0]
        # The frame asks the shared rule too. A page that ended without a verdict — a platform
        # prompt that outlived it, a system finish, a result for no outstanding challenge — brings
        # the password page back instead of the terminal screen, which is the report this closes.
        self.assertIn('if (!accepted)', branch)
        self.assertIn('val exit = when {', branch)
        self.assertIn('else -> UnlockPageExit.UNFINISHED', branch)
        self.assertIn('when (UnlockRetryPolicy.shared.frameFate(exit)) {', branch)
        self.assertIn('UnlockFrameFate.REOPEN_PAGE -> requireAuthentication = true', branch)
        reopened, ended = branch.split('when (UnlockRetryPolicy.shared.frameFate(exit)) {', 1)[1] \
            .split('UnlockFrameFate.SHOW_DEAD_END', 1)
        self.assertNotIn('showTerminalAuthenticationFailure()', reopened,
                         'a page that merely went away still closed the app')
        self.assertIn('showTerminalAuthenticationFailure()', ended)

    def test_a_cancelled_optional_enrollment_keeps_the_verified_unlock(self):
        activity = source(ANDROID / 'Activities/AuthenticateActivity.kt')
        self.assertIn('PasswordBiometricEnrollment(\n        this, keepVerifiedKey = true)', activity)
        owner = source(ANDROID / 'Utilities/PasswordBiometricEnrollment.kt')
        cancel = owner.split('fun cancel() {', 1)[1].split('fun appendNotice', 1)[0]
        # A cancel that belongs to a live session hands the key back; a stale one wipes it.
        self.assertIn('complete(keepVerifiedKey && key !== null && generation >= 0 && VaultSession.isCurrent(generation) &&',
                      cancel)
        self.assertIn('!activity.isFinishing() && !activity.isDestroyed()', cancel)
        self.assertNotIn('complete(false)', cancel)
        # Back while the optional prompt is up is not "forget the password": it cancels the
        # enrollment, whose completion delivers the key, and does not finish a second time.
        back = activity.split('override fun onBackPressed()', 1)[1].split('override fun onStart()', 1)[0]
        self.assertIn('if (passwordEnrollment.pending) {\n            passwordEnrollment.cancel()\n            return', back)


class DesktopKeepsTheUnlockPageTest(unittest.TestCase):
    def setUp(self):
        self.main = source(DESKTOP / 'ComposeMain.kt')
        self.mappings = source(DESKTOP / 'DesktopPresentationMappings.kt')

    def test_the_desktop_asks_the_shared_rule_for_the_failure_sentence(self):
        self.assertIn('UnlockRetryPolicy.shared.message(failure.toUnlockFailure())', self.mappings)
        self.assertIn('VaultController.Failure.AUTHENTICATION_FAILED -> UnlockFailureKind.WRONG_PASSWORD',
                      self.mappings)
        self.assertIn('is VaultController.Session.Error -> {', self.main)
        self.assertIn('.retryable(result.failure.toUnlockFailure())', self.main)

    def test_only_a_terminal_failure_closes_the_form_and_the_window_never_closes(self):
        unlock = self.main.split('private fun DesktopUnlockContent(', 1)[1].split('/** Each locked', 1)[0]
        self.assertIn('hostCanSubmit = !terminalFailure', unlock)
        self.assertIn('terminalFailure = !com.fairuniversal.offlineotp.ui.portable.UnlockRetryPolicy.shared',
                      unlock)
        # Nothing in the locked window exits the application; the only close is the window button.
        self.assertNotIn('exitApplication()', unlock)
        self.assertNotIn('System.exit', unlock)


class IPhoneKeepsTheUnlockPageTest(unittest.TestCase):
    def setUp(self):
        self.store = source(IOS / 'VaultStore.swift')
        self.wording = source(IOS / 'BiometricUnlock.swift')

    def test_the_wrong_password_sentence_comes_from_the_shared_rule(self):
        self.assertIn('UnlockRetryPolicy.companion.shared.wrongPasswordMessage()', self.wording)
        self.assertIn('message = BiometricWording.wrongPassword', self.store)

    def test_a_failed_password_or_prompt_never_closes_anything(self):
        unlock = self.store.split('public func unlock(password: String', 1)[1] \
            .split('public func restoreNewVault', 1)[0]
        # The failure branches say a sentence; they do not reset the vault, tear down the scene or
        # leave the app. `hasVault = false` is the missing-vault branch, which is a terminal state.
        self.assertIn('message = BiometricWording.wrongPassword', unlock)
        for never in ('exit(', 'fatalError(', 'dismiss(animated', 'hasVault = false\n        } catch VaultOpenError.authenticationFailed'):
            self.assertNotIn(never, unlock)
        biometrics = self.store.split('public func unlockWithBiometrics()', 1)[1] \
            .split('@discardableResult', 1)[0]
        self.assertIn('self.message = error.message', biometrics)
        for never in ('exit(', 'fatalError(', 'isUnlocked = false', 'hasVault = false'):
            self.assertNotIn(never, biometrics, 'a failed prompt closed something it must not')

    def test_the_page_the_person_lands_on_is_still_the_unlock_page(self):
        root = source(IOS / 'AppRootViewController.swift')
        install = root.split('func install(unlocked:', 1)[1].split('private func ', 1)[0]
        # The vault is never reached by closing the app: the unlock page is swapped for the vault
        # controller and back, and a failure leaves the unlock controller in place.
        self.assertIn('next = UnlockComposeViewController(store: store)', install)
        self.assertIn('next = VaultComposeViewController(', install)
        self.assertNotIn('exit(', install)
        self.assertNotIn('fatalError(', install)


if __name__ == '__main__':
    unittest.main()
