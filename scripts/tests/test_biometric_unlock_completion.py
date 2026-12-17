"""Findings from the reported "crash right after the biometric unlock"; not evidence of native behaviour.

The report arrived as a signed Play build, with no logcat and no adb, so the failure could only be
read out of the source. What the source showed is that the successful biometric path finished the
unlock activity from inside the biometric provider's own success callback, and that a fatal trace on
a release build left nothing behind to report. These guards hold both halves in place.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class BiometricUnlockCompletionTest(unittest.TestCase):
    def setUp(self):
        self.activity = (APP / 'Activities/AuthenticateActivity.kt').read_text()
        self.delivery = self.activity.split(
            'private fun deliverBiometricKey(', 1)[1].split(
            'private fun finishWithResult(success: Boolean, encryptionKey: ByteArray?, expected: Long)', 1)[0]

    def delivery_calls(self):
        # The declaration is one match; every other match is a caller.
        return self.activity.count('deliverBiometricKey(') - 1

    def test_success_leaves_the_provider_callback_before_finishing_the_activity(self):
        unlock = self.activity.split('fun triggerBiometricUnlock', 1)[1].split('override fun ', 1)[0]
        self.assertIn('deliverBiometricKey(vaultKey, expected)', unlock)
        # The callback may not finish the activity itself: the provider is still dismissing.
        self.assertNotIn('finishWithResult(', unlock)
        # Delivery is the only caller, and it runs on the main looper rather than inline.
        self.assertEqual(1, self.delivery_calls())
        self.assertIn('if (!Handler(Looper.getMainLooper()).post(deliver)) deliver.run()', self.delivery)
        self.assertIn('if (!isFinishing() && !isDestroyed())', self.delivery)

    def test_a_result_that_cannot_be_delivered_stays_on_the_unlock_page(self):
        # No exception may leave this path: the person has authenticated and must not land outside
        # the app because the result could not be handed over. A failed handoff is a failed attempt,
        # so the page stays (the shared retry rule) instead of cancelling the unlock activity — which
        # the frame would have read as a terminal authentication failure and closed the app.
        self.assertIn('catch (error: Throwable)', self.delivery)
        self.assertIn('CrashGuard.record(getApplicationContext(), error, "biometric unlock delivery")',
                      self.delivery)
        self.assertIn('sharedAuthentication?.showFeedback(getString(R.string.settings_toast_encryption_auth_failed))',
                      self.delivery)
        self.assertNotIn('finishWithResult(false', self.delivery)
        self.assertNotIn('Toast', self.delivery)
        # The handed-over key is wiped on every branch, delivered or not.
        self.assertIn('finally {', self.delivery)
        self.assertIn('vaultKey.fill(0)', self.delivery)
        self.assertEqual(1, self.delivery.count('vaultKey.fill(0)'))

    def test_the_unlock_activity_hands_the_key_over_once(self):
        # A second delivery would offer a wiped key and fail closed on a successful unlock. Only the
        # successful handoff finishes the activity: the failure branch keeps the page and the person
        # on it, because one failed attempt never ends the app.
        self.assertEqual(1, self.delivery.count('finishWithResult('))
        self.assertIn('VaultSession.offerDerivedKey(encryptionKey, expected)',
                      self.activity.split('private fun finishWithResult(success: Boolean, encryptionKey: ByteArray?, expected: Long)', 1)[1])

    def test_only_the_biometric_path_is_deferred(self):
        # Password, hardware and cancellation still finish inline; deferring them would let a
        # result arrive after the activity that owns it is gone.
        password = self.activity.split('override fun onTaskResult', 1)[1].split('override fun ', 1)[0]
        self.assertIn('finishWithResult(', password)
        self.assertNotIn('deliverBiometricKey(', password)


class FatalTraceTest(unittest.TestCase):
    def setUp(self):
        self.guard = (APP / 'Utilities/CrashGuard.kt').read_text()

    def test_every_screen_installs_the_handler_before_anything_else_can_fail(self):
        themed = (APP / 'Activities/ThemedActivity.kt').read_text()
        create = themed.split('override fun onCreate(savedInstanceState: Bundle?)', 1)[1]
        self.assertLess(create.index('CrashGuard.install(this)'), create.index('Settings(this)'))
        self.assertLess(create.index('CrashGuard.install(this)'), create.index('super.onCreate('))
        self.assertIn('import com.fairuniversal.offlineotp.Utilities.CrashGuard', themed)

    def test_the_handler_keeps_the_system_crash_path(self):
        self.assertIn('Thread.getDefaultUncaughtExceptionHandler()', self.guard)
        self.assertIn('previous.uncaughtException(thread, error)', self.guard)
        self.assertIn('if (previous != null)', self.guard)
        # Installing twice must not chain the handler to itself.
        self.assertIn('if (installed) return', self.guard)

    def test_the_report_is_bounded_private_and_carries_only_the_throwable(self):
        self.assertIn('private const val MAX_CHARS = 10_000', self.guard)
        self.assertIn('return "$source\\n$trace".take(MAX_CHARS)', self.guard)
        self.assertIn('File(context.getFilesDir(), DIRECTORY)', self.guard)
        self.assertIn('private const val DIRECTORY = "crash"', self.guard)
        # Nothing of the vault is written into a report that leaves the app on the clipboard.
        code = '\n'.join(line for line in self.guard.splitlines()
                          if not line.strip().startswith(('//', '*', '/*')))
        for never in ('VaultSession', 'encryptionKey', 'DatabaseHelper', 'Settings(', 'EntryModel'):
            self.assertNotIn(never, code)

    def test_nothing_here_can_raise_a_second_failure(self):
        self.assertIn('fun record(context: Context, error: Throwable, source: String, clipboard: Boolean = false): String',
                      self.guard)
        body = self.guard.split('fun record(', 1)[1].split('/** The stored form', 1)[0]
        self.assertGreaterEqual(body.count('catch (_: Throwable)'), 2)
        self.assertNotIn('throw ', body)
        # The storage, clipboard and log failures are each contained where they happen.
        for contained in ('catch (_: Throwable) {\n            // Storage is best effort',
                          'catch (_: Throwable) {\n                // A dying process may be refused'):
            self.assertIn(contained, body)

    def test_the_clipboard_is_written_only_when_the_process_is_dying(self):
        self.assertIn('record(app, error, "uncaught", clipboard = true)', self.guard)
        self.assertIn('if (clipboard) {', self.guard)
        # A handled error keeps the app running and leaves the person's clipboard alone.
        self.assertIn('clipboard: Boolean = false', self.guard)

    def test_the_sandbox_compiles_and_exercises_the_guard(self):
        harness = (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text()
        self.assertIn('"$KOTLIN_APP/Utilities/CrashGuard.kt"', harness)
        checks = (ROOT / 'scripts/kotlin-sandbox/Checks.kt').read_text()
        self.assertIn('check("a fatal trace is kept under the app\'s own crash directory and never raises")', checks)
        self.assertIn('check("a crash report is bounded and carries no vault content of its own")', checks)


if __name__ == '__main__':
    unittest.main()
