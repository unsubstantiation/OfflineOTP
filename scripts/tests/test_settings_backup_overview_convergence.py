"""Expanded settings/backup pages project in common; host code is resource/effect adapters."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities'


class SettingsBackupOverviewConvergenceTest(unittest.TestCase):
    def test_settings_host_supplies_snapshot_and_exhaustive_words_not_rows_or_sections(self):
        source = (APP / 'SettingsActivity.kt').read_text()
        publish = source.split('private fun publishSettingsOverview()', 1)[1].split('private fun dispatchSettingsOverviewAction', 1)[0]
        self.assertIn('SettingsOverviewProjection.groups(state, locale)', publish)
        self.assertIn('if (!overviewSessionReady()) return', publish)
        self.assertIn('busy = !canGoBack || overviewPickerPending', publish)
        self.assertIn('getString(when (word)', publish)
        for forbidden in ('PortableToolItem(', 'PortableToolGroup(', '.sections.map', 'else ->'):
            self.assertNotIn(forbidden, publish)
        common = (COMMON / 'SettingsOverviewProjection.kt').read_text()
        self.assertIn('sharedPageGroups(VaultPageBody.SETTINGS, items)', common)
        for rule in ('state.authenticationRequired', 'state.passwordEncryption && state.passwordAuthentication',
                     'state.specialFeaturesEnabled', 'value = state.appearanceValue',
                     'enabled = state.passwordEncryption && state.passwordAuthentication && state.biometricEnabled'):
            self.assertIn(rule, common)
        dispatch = source.split('private fun dispatchSettingsOverviewAction', 1)[1].split('private fun showSharedCardDisplay', 1)[0]
        self.assertIn('!overviewSessionReady() || !canGoBack || overviewPickerPending', dispatch)
        self.assertIn('settingsConfirmationPrompt != null', dispatch)
        self.assertNotIn('biometricPrompt', source)
        self.assertIn('enabled = state.authenticationRequired', common)
        self.assertIn('ChoiceSettingsKind.fromRoute(key)', dispatch)
        self.assertNotIn('Build.VERSION.SDK_INT', dispatch)

    def test_backup_host_only_labels_common_rows_and_revalidates_native_dispatch(self):
        source = (APP / 'BackupActivity.kt').read_text()
        publish = source.split('private fun publishBackupOverview()', 1)[1].split('private fun dispatchBackupOverviewAction', 1)[0]
        self.assertIn('BackupOverviewSnapshot(ready, backupEnabled, restoreEnabled)', publish)
        self.assertIn('BackupOverviewProjection.groups(', publish)
        # The page's words are the shared catalogue's row labels now (DV-08/C4): one label
        # source for the page and the tools-menu shortcuts, timestamp state included.
        self.assertIn('surfaces.backupRowLabels((settings ?: Settings(this)).getIsAppendingDateTimeToBackups())', publish)
        self.assertIn('VaultWordingResolver.of(locale)', publish)
        self.assertNotIn('VaultTool.label', publish)
        self.assertNotIn('backup_button_backup', publish)
        for forbidden in ('PortableToolItem(', 'PortableToolGroup(', '.sections.map', 'val enabled ='):
            self.assertNotIn(forbidden, publish)
        dispatch = source.split('private fun dispatchBackupOverviewAction', 1)[1].split('private fun handOffToVaultScreen', 1)[0]
        for guard in ('!canOperate() || !allowExit || pendingPickerRequestCode != null',
                      'if (backupEnabled)', 'if (restoreEnabled)', 'else -> handOffToVaultScreen(key)'):
            self.assertIn(guard, dispatch)
        common = (COMMON / 'BackupOverviewProjection.kt').read_text()
        self.assertIn('"backupExport" -> state.ready && state.exportEnabled', common)
        self.assertIn('"backupImport" -> state.ready && state.restoreEnabled', common)
        self.assertIn('sharedPageGroups(body, items)', common)

    def test_both_common_owners_are_platform_free_and_have_executable_matrices(self):
        for owner in ('SettingsOverviewProjection', 'BackupOverviewProjection'):
            source = (COMMON / (owner + '.kt')).read_text()
            for forbidden in ('import android.', 'import java.', 'androidx.compose', 'System.currentTimeMillis', 'R.string.'):
                self.assertNotIn(forbidden, source)
        tests = (ROOT / 'ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/OverviewProjectionTest.kt').read_text()
        for test in ('expandedSettingsUsesCatalogueOrderSectionsAndExhaustiveLocalizedWords',
                     'everySettingsRowIsDrawnAndEnablementIsTheSnapshotsFact',
                     'expandedBackupUsesCatalogueOrderAndAllFourSections',
                     'expandedBackupReadinessAndEncryptedCapabilitiesCannotBeBypassed'):
            self.assertIn('fun ' + test, tests)
