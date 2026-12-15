"""Guards for the 2026-10-26 bugfix pass.

These pin call sites the desktop harness cannot instantiate (dialog preferences, the
first-run wizard's saved state, and the entry-card menu). The behavioural checks live in Checks.kt.
"""
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


def read(rel):
    return (APP / rel).read_text(encoding="utf-8")


class BackupPasswordDialogTest(unittest.TestCase):
    def test_shared_dialog_reports_failed_writes_without_replacing_existing_password(self):
        adapter = read("Utilities/AndroidPreferencesPort.kt").split("fun Settings.applySeparateBackupPassword", 1)[1].split("fun Settings.applySpecialFeatures", 1)[0]
        self.assertIn("KeyStoreHelper.loadOrGenerateAsymmetricKeyPair", adapter)
        self.assertIn("?: return false", adapter)
        self.assertIn("finally { plain.fill(0) }", adapter)
        self.assertIn(".commit()", adapter)
        form = read("Activities/SettingsActivity.kt").split("private fun showSharedSeparateBackupPassword()", 1)[1].split("private fun showSharedBackupPasswordSource", 1)[0]
        self.assertIn("AndroidBackupPasswordSettings.flow", form)
        self.assertIn("isOwned() && canGoBack && overviewSessionReady()", form)
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupPasswordFlow.kt").read_text()
        self.assertIn("error = text(BackupPasswordText.SAVE_FAILED)", flow)
        self.assertIn("port.authorized() && !closed && port.generation() == generation", flow)



class IntroRotationTest(unittest.TestCase):
    # The pager and its fragments are retired: the activity persists the outcome itself and mounts
    # one shared Compose wizard, so there is no restored slide whose state could drift.

    def test_the_activity_persists_the_setup_outcome_without_credentials(self):
        text = read("Activities/IntroScreenActivity.kt")
        saved = text.split("override fun onSaveInstanceState", 1)[1].split("@Suppress(\"DEPRECATION\")", 1)[0]
        self.assertIn("outState.putBoolean(STATE_SETUP_FINISHED, setupFinished)", saved)
        self.assertIn("outState.putLong(STATE_SETUP_GENERATION, setupGeneration)", saved)
        self.assertNotIn("password", saved)
        self.assertNotIn("encryptionKey", saved)
        self.assertIn("passwordEnrollment.cancel()", text.split("override fun onStop()", 1)[1].split("super.onStop()", 1)[0])
        created = text.split("override fun onCreate(savedInstanceState: Bundle?) {", 1)[1]
        created = created.split("override fun onResume", 1)[0]
        self.assertIn("savedInstanceState?.getBoolean(STATE_SETUP_FINISHED, false) == true", created)
        self.assertIn("savedInstanceState.getLong(STATE_SETUP_GENERATION, setupGeneration)", created)

    def test_the_activity_mounts_one_shared_wizard_and_hands_its_state_to_setup(self):
        text = read("Activities/IntroScreenActivity.kt")
        self.assertNotIn("addSlide", text)
        self.assertNotIn("ViewPager", text)
        self.assertNotIn("FragmentSlide", text)
        created = text.split("override fun onCreate(savedInstanceState: Bundle?) {", 1)[1]
        created = created.split("override fun onResume", 1)[0]
        self.assertIn("SetupWizardComposeView(", created)
        self.assertIn("setContentView(wizard)", created)
        setup = text.split("internal fun createInitialVaultFromSetup", 1)[1].split("internal fun chooseFirstRunBackup", 1)[0]
        self.assertNotIn("Fragment", setup)
        self.assertIn("wizard.passwordSnapshot()", setup)
        self.assertIn("wizard.clearCredentials()", setup)
        # The clear happens before setup owns the password, never after.
        self.assertLess(setup.index("wizard.clearCredentials()"), setup.index("saveSettings("))


class ScreenshotAndCardRefreshTest(unittest.TestCase):
    def test_screenshot_policy_covers_the_shared_activity_base_and_the_wizard(self):
        base = read("Activities/BaseActivity.kt")
        intro = read("Activities/IntroScreenActivity.kt")
        settings = read("Activities/SettingsActivity.kt")
        self.assertIn("Tools.applyScreenshotPolicy(getWindow(), settings?.getScreenshotsEnabled() == true)", base)
        self.assertIn("Tools.applyScreenshotPolicy(getWindow(), Settings(this).getScreenshotsEnabled())", intro)
        self.assertIn("settings_key_enable_screenshot", settings)
        # Both screenshot switches decide the same window flag, so either one re-applies the policy.
        self.assertIn("settings_key_hide_in_app_switcher", settings)
        self.assertIn("applyScreenshotPolicyForForeground()", settings)

    def test_individual_timeouts_rebind_cards_and_keep_one_timeout_draw_loop(self):
        # The renderer half went with `EntryViewHolder` in P6, and the native progress bar with the
        # hidden main shell. The shared screen draws the timeout from the frame it is published, so
        # the guard pins that single loop instead of a second, native one.
        main = read_main_activity()
        listener = main.split("override fun onSharedPreferenceChanged", 1)[1].split("adapter?.clearFilter()", 1)[0]
        self.assertIn("settings_key_show_individual_timeouts", listener)
        self.assertNotIn("timeoutAnimator", main)
        self.assertIn("adapter?.updateTimeBasedTokens()\n        publishComposeVault()",
                      main.split("fun MainActivity.renderTokenTick()", 1)[1])
        bar = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt").read_text()
        self.assertIn("fun SharedVaultGlobalProgressBar", bar)
        controller = read("View/AndroidVaultController.kt")
        self.assertIn("settings.isShowIndividualTimeoutsEnabled()", controller)

    def test_pin_menu_uses_the_entry_not_the_stale_row(self):
        text = read("View/AndroidVaultController.kt")
        # The retired popup menu was replaced by AndroidCardCommand.ENTER_PIN riding the frame's
        # generation-checked target; the PIN arm must resolve the live row, never a stale index.
        pin_arm = text.split("AndroidCardCommand.ENTER_PIN -> {", 1)[1].split("AndroidCardCommand.DELETE", 1)[0]
        self.assertIn("establishPIN(position)", pin_arm)
        self.assertNotIn("establishPIN(pos)", pin_arm)
        dispatch = text.split("private fun dispatchFrameCommand(", 1)[1]
        self.assertIn("presentation.indexOf(entry)", dispatch)
        strokes = text.split("private fun sendKeystrokes", 1)[1].split("private fun showQRCode", 1)[0]
        self.assertIn("toast_no_keystroke_receiver", strokes)
        self.assertIn("updateLastUsedAndFrequency(pos, getRealIndex(pos))", strokes)

    def test_cancelled_encryption_auth_is_not_reported_as_failure(self):
        text = read("Activities/SettingsActivity.kt")
        auth = text.split("override fun onActivityResult", 1)[1].split("INTENT_SETTINGS_BACKUP_LOCATION", 1)[0]
        self.assertIn("EncryptionAuthenticationResult.CANCELED", auth)
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/EncryptionAuthenticationFlow.kt").read_text()
        self.assertIn("fun consume(result: EncryptionAuthenticationResult, hasData: Boolean, currentGeneration: Long,", flow)
        self.assertIn("result == EncryptionAuthenticationResult.CANCELED)", flow)


if __name__ == "__main__":
    unittest.main()
