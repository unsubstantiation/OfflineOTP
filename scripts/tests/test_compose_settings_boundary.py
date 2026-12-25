"""Guard removal of the deprecated hidden settings UI, not a native acceptance test."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class ComposeSettingsBoundaryTest(unittest.TestCase):
    def test_settings_has_no_platform_preferences_or_fragment(self):
        activity = (APP / 'Activities/SettingsActivity.kt').read_text()
        for obsolete in ('android.preference.', 'SettingsFragment', 'getFragmentManager(',
                         'findPreference(', 'setOnPreferenceChangeListener(', 'OpenPgpKeyPreference'):
            self.assertNotIn(obsolete, activity)
        self.assertIn('VaultPageComposeView(this, VaultPageBody.SETTINGS, ::dispatchSettingsOverviewAction)',
                      activity)
        changed = activity.split('override fun onSharedPreferenceChanged', 1)[1].split('override fun requiresVaultSession', 1)[0]
        self.assertIn('applyScreenshotPolicyForForeground()', changed)
        self.assertIn('publishSettingsOverview()', changed)

    def test_security_and_provider_actions_still_use_guarded_compose_routes(self):
        activity = (APP / 'Activities/SettingsActivity.kt').read_text()
        # Every prompt re-checks ownership and the live session before acting; the shared disable
        # flow threads the same predicate through every port call.
        for prompt in ('showSharedCardDisplay()', 'showSharedAutoLock()', 'showSharedBiometricSelection()',
                       'showSharedSearchFields()', 'confirmPreferencesExport()', 'confirmPreferencesImport('):
            with self.subTest(prompt=prompt):
                body = activity.split('fun ' + prompt, 1)[1].split('\n    }\n', 1)[0]
                self.assertIn('if (!overviewSessionReady()', body)
                self.assertRegex(body, r'(isOwned|ownsHost)\(\) && overviewSessionReady\(\)')
        # The shared settings dialogs are one prompt now: `showSettingsFlow` builds the dialog
        # over the Android storage face and threads the same ownership predicate through it.
        body = activity.split('fun showSettingsFlow(', 1)[1].split('\n    }\n', 1)[0]
        self.assertIn('AndroidSettingsFlows.of(', body)
        self.assertIn('flows.dialogFor(key)', body)
        self.assertRegex(body, r'ownsHost\(\) && overviewSessionReady\(\)')
        disable = (APP / 'ui/AndroidBiometricDisable.kt').read_text()
        self.assertIn('override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch)', disable)
        self.assertIn('if (!authorized()) return@synchronized false', disable)

    def test_notification_permission_no_longer_needs_a_platform_fragment(self):
        helper = (APP / 'Utilities/NotificationHelper.kt').read_text()
        self.assertIn('fun requestNotificationPermission(activity: android.app.Activity)', helper)
        self.assertIn('activity.requestPermissions(', helper)
        self.assertNotIn('android.app.Fragment', helper)
        self.assertIn('ContextCompat.checkSelfPermission(activity, POST_NOTIFICATIONS_PERMISSION)', helper)
