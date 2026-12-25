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
        self.assertIn('SettingsOverviewProjection.groups(snapshot, locale, words)', publish)
        self.assertIn('AndroidVaultSettingsSnapshot.of(this, s, entryCount, vaultFolderPath())', publish)
        self.assertIn('if (!overviewSessionReady()) return', publish)
        self.assertIn('busy = overviewPickerPending', publish)
        # The host supplies the shared catalogue's words in its locale (plus the platform-plural
        # auto-lock label); it maps no word of its own.
        self.assertIn('PortablePageChrome.of(locale)', publish)
        for forbidden in ('PortableToolItem(', 'PortableToolGroup(', '.sections.map', 'else ->'):
            self.assertNotIn(forbidden, publish)
        common = (COMMON / 'SettingsOverviewProjection.kt').read_text()
        self.assertIn('sharedPageGroups(VaultPageBody.SETTINGS, items)', common)
        for rule in (
                     'words.appearanceDetail(state.themeMode)',):
            self.assertIn(rule, common)
        dispatch = source.split('private fun dispatchSettingsOverviewAction', 1)[1].split('private fun showSharedCardDisplay', 1)[0]
        self.assertIn('!overviewSessionReady() || overviewPickerPending || settingsConfirmationPrompt != null', dispatch)
        self.assertNotIn('biometricPrompt', source)
        self.assertIn('if (showSettingsFlow(key)) return', dispatch)
        self.assertIn('flows.dialogFor(key)', source)
        self.assertNotIn('Build.VERSION.SDK_INT', dispatch)

    def test_backup_host_only_labels_common_rows_and_revalidates_native_dispatch(self):
        source = (APP / 'BackupActivity.kt').read_text()
        publish = source.split('private fun publishBackupOverview()', 1)[1].split('private fun dispatchBackupOverviewAction', 1)[0]
        self.assertIn('ready = ready,', publish)
        self.assertIn('exportEnabled = backupEnabled,', publish)
        self.assertIn('restoreEnabled = restoreEnabled,', publish)
        self.assertIn('BackupOverviewProjection.groups(', publish)
        # The page's words are the shared catalogue's row labels now (DV-08/C4): one label
        # source for the page and the tools-menu shortcuts, timestamp state included.
        self.assertIn('appendDateTime = (settings ?: Settings(this)).getIsAppendingDateTimeToBackups()', publish)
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
        self.assertIn('enabled = state.ready && key !in state.unavailable', common)
        self.assertIn('"backupExport" -> state.exportEnabled', common)
        self.assertIn('"backupImport" -> state.restoreEnabled', common)
        self.assertIn('sharedPageGroups(VaultPageBody.BACKUPS, items)', common)

    def test_both_common_owners_are_platform_free_and_have_executable_matrices(self):
        for owner in ('SettingsOverviewProjection', 'BackupOverviewProjection'):
            source = (COMMON / (owner + '.kt')).read_text()
            for forbidden in ('import android.', 'import java.', 'androidx.compose', 'System.currentTimeMillis', 'R.string.'):
                self.assertNotIn(forbidden, source)
        tests = (ROOT / 'ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/OverviewProjectionTest.kt').read_text()
        for test in ('expandedSettingsUsesCatalogueOrderSectionsAndLocalizedWords',
                     'everySettingsRowIsDrawnAndEnablementIsTheSnapshotsFact',
                     'expandedBackupUsesCatalogueOrderAndAllFourSections',
                     'expandedBackupReadinessAndEncryptedCapabilitiesCannotBeBypassed'):
            self.assertIn('fun ' + test, tests)
