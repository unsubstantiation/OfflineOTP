"""Session automatic backups use one form; directory, scheduling and key authority stay native."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


class AutomaticBackupConvergenceTest(unittest.TestCase):
    def test_desktop_and_portable_share_the_only_leaf_assembly_owner(self):
        callers = []
        for module in ('ui', 'ui-foundation', 'desktop-compose'):
            for path in (ROOT / module / 'src').rglob('*.kt'):
                if 'Test' not in path.name and 'AutomaticBackupDialog(' in path.read_text():
                    callers.append(path.name)
        self.assertEqual(['AutomaticBackupDialog.kt', 'AutomaticBackupSurface.kt'], sorted(callers))
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('AutomaticBackupSurfaceContent(', desktop)
        self.assertIn('AutomaticBackupSurface(', desktop)
        portable = (UI / 'SharedPortableSurface.kt').read_text().split('"automaticBackup" ->', 1)[1].split('"hardwareRemove" ->', 1)[0]
        self.assertIn('AutomaticBackupSurfaceContent(AutomaticBackupSurface(', portable)
        self.assertIn('val presentation = dialog.automaticBackup', portable)
        self.assertNotIn('PortableSurfaceDialog(', portable)
        self.assertIn('onChooseFolder = { onAction("automaticChooseFolder") }', portable)
        self.assertIn('onEnable = { _, password, confirmation, minutes, keep ->', portable)
        self.assertIn('onEnableSnapshots = { _, minutes, keep ->', portable)
        self.assertIn('finally {', portable)
        for field in ('automaticPassword', 'automaticConfirmation'):
            self.assertIn('surfaceActions.change("' + field + '", "")', portable)

    def test_typed_service_metadata_and_words_survive_common_projection(self):
        contract = (CONTRACT / 'PortableAutomaticBackupSettings.kt').read_text()
        self.assertIn('automaticBackup = PortableAutomaticBackupPresentation(state, text)', contract)
        self.assertIn('PortableAutomaticBackupPresentation(redacted)', contract)
        self.assertIn('val automaticBackup: PortableAutomaticBackupPresentation? = null', (CONTRACT / 'PortablePresentation.kt').read_text())
        self.assertIn('it.strings = surfaceStrings.automaticBackup', (CONTRACT / 'PortableVaultController.kt').read_text())
        self.assertTrue((ROOT / 'ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/AutomaticBackupPresentationTest.kt').is_file())
        leaf = (UI / 'AutomaticBackupDialog.kt').read_text()
        self.assertIn('if (onChooseFolder == null)', leaf)
        self.assertIn('enabled = disableEnabled', leaf)
        self.assertGreaterEqual(leaf.count('finally { clear() }'), 2)
        self.assertIn('PasswordVisualTransformation()', leaf)
        self.assertNotIn('rememberSaveable', leaf)

    def test_native_effects_retain_directory_and_configuration_authority(self):
        native = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submission = native.split('private func submitAutomaticBackup(', 1)[1].split('@objc private func restoreAutomaticBackups()', 1)[0]
        for guard in ('controller.beginAutomaticBackup(', 'request.takePassword()', 'request.authority == Int64(store.generation)',
                      'active && foreground && store.isUnlocked', 'controller.completeAutomaticBackup('):
            self.assertIn(guard, submission)
        self.assertIn('automaticFolder ?? URL(fileURLWithPath: store.folderPath', submission)
        self.assertNotIn('draft[', submission)
        surface = (UI / 'AutomaticBackupSurface.kt').read_text()
        for guard in ('configurationAccepted', 'configuring', 'PortableAutomaticBackupPolicy.valid', 'onEnableSnapshots?.invoke',
                      'folder.length <= 4096', '!submitting && (enabled || remembered)', 'if (active) { active = false; onDismiss() }'):
            self.assertIn(guard, surface)
        for forbidden in ('java.io.', 'Foundation', 'VaultStore', 'SecretKey', 'rememberSaveable'):
            self.assertNotIn(forbidden, surface)
