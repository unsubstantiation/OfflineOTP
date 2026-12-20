"""Source-level enrollment wiring guards; these do not establish native biometric behavior."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock'


class PasswordBiometricEnrollmentTest(unittest.TestCase):
    def test_checkbox_follows_password_and_is_opt_in_on_both_android_hosts(self):
        unlock = (COMMON / 'SharedUnlockScreen.kt').read_text()
        self.assertLess(unlock.index('label = strings.passwordLabel'), unlock.index('credentialOptions?.invoke()'))
        setup = (COMMON / 'SharedSetupCredentialsScreen.kt').read_text()
        self.assertLess(setup.index('value = confirmation'), setup.index('credentialOptions?.invoke()'))
        host = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        for begin, end in [('class AuthenticationComposeView', 'class ConfirmedSecretPreferenceComposeView'),
                           ('class SetupWizardComposeView', 'class HardwareOathDeleteComposeView')]:
            adapter = host.split(begin, 1)[1].split(end, 1)[0]
            self.assertIn('enableBiometrics by mutableStateOf(false)', adapter)
            self.assertIn('credentialOptions = { if (canEnroll)', adapter)
            self.assertIn('BiometricEnrollmentOption(', adapter)
            self.assertNotIn('rememberSaveable', adapter)
        option = (COMMON / 'BiometricEnrollmentOption.kt').read_text()
        self.assertIn('role = Role.Checkbox', option)
        self.assertIn('onCheckedChange = null', option)
        self.assertNotIn('BiometricKeyStore', option)

    def test_setup_enrolls_only_after_commit_and_finishes_after_optional_enrollment(self):
        intro = (APP / 'Activities/IntroScreenActivity.kt').read_text()
        finish = intro.split('internal fun finishSetup()', 1)[1].split('private fun completeSetup()', 1)[0]
        for marker in ('!setupFinished || passwordEnrollment.pending', 'wizardView?.enableBiometrics == true',
                       'key != null', 'VaultSession.isCurrent(setupGeneration)',
                       'passwordEnrollment.start(key.copyOf(), setupGeneration)', 'if (accepted != null) completeSetup()'):
            self.assertIn(marker, finish)
        self.assertIn('BiometricKeyStore.availability(this).isAvailable', intro)

    def test_lifecycle_cancels_and_wipes_without_retaining_passwords(self):
        for name in ('AuthenticateActivity', 'IntroScreenActivity'):
            activity = (APP / f'Activities/{name}.kt').read_text()
            for hook in ('override fun onStop()', 'override fun onDestroy()'):
                self.assertIn('passwordEnrollment.cancel()', activity.split(hook, 1)[1].split('\n    }', 1)[0])
        owner = (APP / 'Utilities/PasswordBiometricEnrollment.kt').read_text()
        self.assertIn('key = null\n        completion = null', owner)
        self.assertIn('finally { owned.fill(0) }', owner)
        self.assertIn('if (key !== verifiedKey) return@persisted', owner)
        self.assertIn('if (!current()) { cancel(); return@persisted }', owner)
        self.assertNotIn('plainPassword', owner)

    def test_enrollment_feedback_uses_shared_vault_notice_with_session_guards(self):
        owner = (APP / 'Utilities/PasswordBiometricEnrollment.kt').read_text()
        self.assertNotIn('Toast.makeText', owner)
        self.assertIn('fun readNotice(result: Intent?): Int? = when', owner)
        self.assertIn('else -> null', owner)
        main = (APP / 'Activities/MainActivity.kt').read_text()
        notice = main.split('private fun acceptBiometricFeedback', 1)[1].split('internal fun deliverBackupFeedback', 1)[0]
        for marker in ('VaultSession.isCurrent(generation)', 'PasswordBiometricEnrollment.readNotice(result)',
                       'composeVaultGeneration != pending.first', 'adapter?.encryptionKey !== key',
                       'pendingBiometricNotice = null', 'showVaultFeedback(pending.second, pending.first)'):
            self.assertIn(marker, notice)
        self.assertIn('acceptBiometricFeedback(intent, authenticationGeneration)', main)
        self.assertIn('acceptBiometricFeedback(intent, introGeneration)', main)


if __name__ == '__main__':
    unittest.main()
