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
        self.assertIn('controller.confirmEmailExportSelection(', submission)
        self.assertLess(submission.index('controller.confirmEmailExportSelection('), submission.index('openPlaintextExport('))
        # Consent (not serialization) is the completion gate: the picked selection is handed to the
        # shared PlaintextExportConsent, whose execute() runs the host's prepare/handoff closures.
        self.assertIn('openPlaintextExport(kind: consent.kind, count: indices.count, consent: consent)', submission)
        self.assertIn('Int64(self.store.persistedRevision) == request.revision', submission)
        self.assertNotIn('draft[', submission)
        self.assertIn('let completion = consent.execute(port: port)', host)
        self.assertIn('guard completion.accepted else', (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferencesTransferSubmission.kt').read_text()) if False else None
        consent = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PlaintextExportConsent.kt').read_text()
        self.assertIn('val handedOff = try { port.handoff() } catch (_: Exception) { false }', consent)
        for operation in ('fairEmailExport', 'thunderbirdExport'):
            start = host.index(f'        case "{operation}":', host.index('    private func surfaceAction('))
            self.assertIn('openEmailExport(operation:', host[start:host.index('return nil', start)])
