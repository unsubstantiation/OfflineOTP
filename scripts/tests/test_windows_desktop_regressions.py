"""Keep Windows desktop failures covered without OS-dependent skips or rewritten vectors."""
from pathlib import Path
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[2]


class WindowsDesktopRegressionTest(unittest.TestCase):
    def test_golden_resources_are_never_checkout_normalized(self):
        golden = ROOT / 'desktop/src/test/resources/golden'
        for path in golden.iterdir():
            if path.is_file():
                result = subprocess.run(
                    ['git', 'check-attr', 'text', '--', str(path.relative_to(ROOT))],
                    cwd=ROOT, check=True, capture_output=True, text=True)
                self.assertTrue(result.stdout.strip().endswith(': text: unset'), str(path))

    def test_rollback_tests_use_real_portable_io_failure_not_chmod(self):
        folder = ROOT / 'desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control'
        for name in ('DesktopEntryCopyTest', 'DesktopEntryMoveTest',
                     'DesktopAutoLockSettingsTest', 'EntryEditorAndBackupTest'):
            text = (folder / (name + '.kt')).read_text()
            self.assertNotIn('setWritable(', text)
            self.assertIn('BlockedVaultDirectory.block(', text)
            self.assertIn('BlockedVaultDirectory.restore(', text)
