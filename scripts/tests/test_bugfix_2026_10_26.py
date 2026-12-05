"""Guards for the 2026-10-26 bugfix pass.

These pin call sites the desktop harness cannot instantiate (dialog preferences, the
material-intro pager, and the entry-card menu). The behavioural checks live in Checks.kt.
"""
import unittest
from pathlib import Path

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
        form = read("Activities/SettingsActivity.kt").split("private fun showSharedSeparateBackupPassword", 1)[1].split("private fun showSharedBackupPasswordSource", 1)[0]
        self.assertIn("if (!settings!!.applySeparateBackupPassword(this, value))", form)
        self.assertIn("showSettingsFeedback(R.string.settings_save_failed)", form)
        self.assertIn("owned && matches && canGoBack && overviewSessionReady() && VaultSession.isCurrent(generation)", form)


class IntroRotationTest(unittest.TestCase):
    def test_finish_slide_persists_its_own_completed_state(self):
        text = read("Activities/IntroScreenActivity.kt")
        finished = text.split("open class IntroFinishedFragment", 1)[1].split("open class AndroidSyncFragment", 1)[0]
        self.assertIn("STATE_SETUP_COMPLETED", finished)
        self.assertIn("outState.putBoolean(STATE_SETUP_COMPLETED, canGoForward || completedSetupRestored)", finished)
        self.assertIn("savedInstanceState?.getBoolean(STATE_SETUP_COMPLETED, false)", finished)

    def test_slides_are_fresh_instances_and_then_adopted_from_the_pager(self):
        text = read("Activities/IntroScreenActivity.kt")
        created = text.split("override fun onCreate(savedInstanceState: Bundle?) {", 1)[1]
        created = created.split("override fun onSaveInstanceState", 1)[0]
        self.assertNotIn("filterIsInstance", created,
                         "already-added fragments must not be passed to SlideAdapter")
        self.assertIn("val encryption = EncryptionFragment()", created)
        self.assertIn("adoptDisplayedFragment(f)", created)
        self.assertIn("adoptDisplayedFragments()", created)
        setup = text.split("internal fun createInitialVaultFromSetup", 1)[1].split("internal fun chooseFirstRunBackup", 1)[0]
        self.assertIn("authentication.clearCredentialInputs()", setup)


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

    def test_individual_timeouts_rebind_cards_and_cancel_the_pending_animation(self):
        # The renderer half of this guard went with `EntryViewHolder` in P6; the settings listener and the
        # activity's timeout animator it also pinned are production code and stay pinned.
        main = read("Activities/MainActivity.kt")
        listener = main.split("override fun onSharedPreferenceChanged", 1)[1].split("adapter?.clearFilter()", 1)[0]
        self.assertIn("settings_key_show_individual_timeouts", listener)
        self.assertIn("timeoutAnimator?.cancel()", main)
        controller = read("View/AndroidVaultController.kt")
        self.assertIn("settings.isShowIndividualTimeoutsEnabled()", controller)

    def test_pin_menu_uses_the_entry_not_the_stale_row(self):
        text = read("View/AndroidVaultController.kt")
        menu = text.split("menu_popup_establishPin", 1)[1].split("menu_popup_remove", 1)[0]
        self.assertIn("presentation.indexOf(popupEntry)", menu)
        self.assertNotIn("establishPIN(pos)", menu)
        strokes = text.split("private fun sendKeystrokes", 1)[1].split("private fun showQRCode", 1)[0]
        self.assertIn("toast_no_keystroke_receiver", strokes)
        self.assertIn("updateLastUsedAndFrequency(pos, getRealIndex(pos))", strokes)

    def test_cancelled_encryption_auth_is_not_reported_as_failure(self):
        text = read("Activities/SettingsActivity.kt")
        auth = text.split("override fun onActivityResult", 1)[1].split("INTENT_SETTINGS_BACKUP_LOCATION", 1)[0]
        self.assertIn("resultCode != RESULT_CANCELED && !isFinishing()", auth)


if __name__ == "__main__":
    unittest.main()
