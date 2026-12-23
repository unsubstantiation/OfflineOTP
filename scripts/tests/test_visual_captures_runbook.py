"""Pin the C9 capture procedure so the plan's verification step stays executable."""
import unittest
from pathlib import Path

RUNBOOK = Path(__file__).resolve().parents[2] / 'docs' / 'visual-captures.md'
SCREENS = ('locked.png', 'empty-vault.png', 'populated-vault.png',
           'settings.png', 'backups.png', 'editor.png')


class VisualCapturesRunbookTest(unittest.TestCase):
    def test_runbook_names_every_c9_screen_and_the_comparator(self):
        text = RUNBOOK.read_text(encoding='utf-8')
        for screen in SCREENS:
            self.assertIn(screen, text)
        self.assertIn('scripts/compare_ui.py', text)
        self.assertIn('captures/android', text)
        self.assertIn('captures/desktop', text)
        self.assertIn('captures/ios', text)

    def test_runbook_records_the_capture_contract(self):
        text = RUNBOOK.read_text(encoding='utf-8')
        self.assertIn('synthetic', text.lower())   # synthetic vaults only
        self.assertIn('1080×1920', text)           # identical viewport per screen
        self.assertIn('30-second', text)           # one TOTP window per screen set
        self.assertIn('gitignore', text)           # captures are local evidence


if __name__ == '__main__':
    unittest.main()
