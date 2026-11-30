"""Structural guards for common email-export selection ownership (not native build evidence)."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedEmailExportTest(unittest.TestCase):
    def test_native_host_uses_common_selection_and_completion_gate(self):
        host = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn('return controller.emailExportSurface()', host)
        self.assertIn('controller.openEmailExport(operation:', host)
        start = host.index('    private func submitEmailExport()')
        end = host.index('    private func previewRestore()', start)
        submission = host[start:end]
        self.assertIn('controller.beginEmailExport(', submission)
        self.assertIn('controller.completeEmailExport(', submission)
        self.assertLess(submission.index('guard completion.accepted'), submission.index('onExport('))
        self.assertIn('Int64(store.persistedRevision) == request.revision', submission)
        self.assertNotIn('draft[', submission)
        for operation in ('fairEmailExport', 'thunderbirdExport'):
            start = host.index(f'        case "{operation}":', host.index('    private func surfaceAction('))
            self.assertIn('openEmailExport(operation:', host[start:host.index('return nil', start)])
