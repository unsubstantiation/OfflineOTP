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
        self.assertIn('VaultPageComposeView(this, VaultPageBody.SETTINGS_ANDROID, ::dispatchSettingsOverviewAction)',
                      activity)
        changed = activity.split('override fun onSharedPreferenceChanged', 1)[1].split('override fun requiresVaultSession', 1)[0]
        self.assertIn('applyScreenshotPolicyForForeground()', changed)
        self.assertIn('cancelUniqueWork(EncryptedBackupBroadcastReceiver.UNIQUE_WORK_NAME)', changed)
        self.assertIn('publishSettingsOverview()', changed)
        self.assertIn('setAndroidBackupServiceEnabled(false)', changed)

    def test_security_and_provider_actions_still_use_guarded_compose_routes(self):
        activity = (APP / 'Activities/SettingsActivity.kt').read_text()
        for route in ('"authentication" -> showSharedAuthentication()',
                      '"encryption" -> showSharedEncryption()',
                      '"resetKeyStore" -> showSharedKeyStoreReset()'):
            self.assertIn(route, activity)
        self.assertIn('credentialsTask?.let { it.setOutcomeCallback(null); it.cancel() }', activity)
        # Every guarded prompt re-checks its ownership predicate before acting; the biometric
        # enrollment dialog that captured `owned()` for `BiometricKeyStore.save(permitted = ...)` is
        # gone with enrollment moving next to the unlock/setup password. The shared disable flow
        # still threads an ownership predicate through every port call.
        for guard in ('ownsHost() && canGoBack && overviewSessionReady()',):
            self.assertIn(guard, activity)
        disable = (APP / 'ui/AndroidBiometricDisable.kt').read_text()
        self.assertIn('override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch)', disable)
        self.assertIn('if (!authorized()) return@synchronized false', disable)

    def test_notification_permission_no_longer_needs_a_platform_fragment(self):
        helper = (APP / 'Utilities/NotificationHelper.kt').read_text()
        self.assertIn('fun requestNotificationPermission(activity: android.app.Activity)', helper)
        self.assertIn('activity.requestPermissions(', helper)
        self.assertNotIn('android.app.Fragment', helper)
        self.assertIn('ContextCompat.checkSelfPermission(activity, POST_NOTIFICATIONS_PERMISSION)', helper)
