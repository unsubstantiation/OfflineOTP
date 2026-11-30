"""Source ownership guard; shared settings behavior is covered by Kotlin tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedAutomaticBackupSettingsTest(unittest.TestCase):
    def test_settings_are_rendered_and_admitted_by_common_controller(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('controller.automaticBackupSurface(state:', host)
        for retired in ('row("automaticInfo"', 'let passwordInput = draft.removeValue', 'let minutes = Int(draft["automaticMinutes"]'):
            self.assertNotIn(retired, host)
        submission = host.split('    private func submitAutomaticBackup(', 1)[1].split('    @objc private func restoreAutomaticBackups()', 1)[0]
        for required in ('controller.beginAutomaticBackup(', 'request.takePassword()', 'request.authority == Int64(store.generation)',
                         'controller.completeAutomaticBackup(', 'guard completion.accepted'):
            self.assertIn(required, submission)
        self.assertNotIn('draft[', submission)
        self.assertIn('controller.automaticBackupActionAllowed(action: "chooseFolder"', host)
        self.assertIn('controller.automaticBackupActionAllowed(action: "run"', host)
