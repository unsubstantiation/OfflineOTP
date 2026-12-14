"""Plaintext disclosure/preparation is common; native writes and share sheets remain capabilities."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
CONTROL = ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control'
FOUNDATION = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class SharedPlaintextExportFlowTest(unittest.TestCase):
    def test_desktop_controls_delegate_selection_preparation_and_completion(self):
        base = (CONTROL / 'PlaintextExport.kt').read_text()
        self.assertIn('internal val flow = com.fairuniversal.offlineotp.ui.portable.PlaintextExportFlow(initialStatus)', base)
        for operation in ('bind(', 'current(', 'choose(', 'prepare(', 'beginWrite(', 'complete(', 'close()'):
            self.assertIn('request.flow.' + operation, base)
        self.assertNotIn('request.status =', base)
        for name in ('DesktopArchiveExport', 'DesktopPasswordExport', 'DesktopEmailExport', 'DesktopThunderbirdExport', 'DesktopPreferencesExport'):
            source = (CONTROL / (name + '.kt')).read_text()
            self.assertIn('preparePayload(request, active)', source)
            self.assertNotIn('request.status =', source)
        spine = (CONTROL / 'ExportWriteSession.kt').read_text()
        self.assertIn('PlaintextExportOutcome', spine)
        self.assertIn('finally { wipe(payload) }', spine)

    def test_common_flow_reserves_before_serializer_and_wipes_rejected_payloads(self):
        owner = (CONTRACT / 'PlaintextExportFlow.kt').read_text()
        self.assertLess(owner.index('preparing = true'), owner.index('create()'))
        self.assertIn('finally { if (!accepted) bytes.fill(0) }', owner)
        self.assertIn('generation == epoch', owner)
        self.assertIn('reserved = true', owner)
        self.assertIn('PlaintextExportOutcome.SAVED -> PlaintextExportPhase.SAVED', owner)
        self.assertNotIn('import java.', owner)
        self.assertNotIn('import android.', owner)

    def test_apple_email_selection_transfers_to_common_consent_before_serializing(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        body = host.split('private func submitEmailExport()', 1)[1].split('private func previewRestore()', 1)[0]
        self.assertIn('controller.confirmEmailExportSelection(', body)
        self.assertIn('openPlaintextExport(kind: consent.kind', body)
        self.assertLess(body.index('openPlaintextExport('), body.index('store.exportFairEmailBackup('))
        self.assertNotIn('onExport(', body)
        self.assertNotIn('completeEmailExport(', body)
        owner = (CONTRACT / 'PortableVaultController.kt').read_text()
        admission = owner.split('fun confirmEmailExportSelection(', 1)[1].split('fun completeEmailExport(', 1)[0]
        for marker in ('acceptCompletion(', 'currentRevision != request.revision', 'PlaintextExportConsent(', 'close()'):
            self.assertIn(marker, admission)

    def test_apple_archive_and_password_exports_require_shared_disclosure_before_materializing(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for command in ('archiveExportSelect', 'exportPasswordCsv', 'pwGroup'):
            self.assertIn('command == "' + command + '"', host)
        selection = host.split('if command == "archiveExportSelect"', 1)[1].split('if command == "passwordImportMode"', 1)[0]
        self.assertEqual(3, selection.count('openPlaintextExport(kind:'))
        self.assertNotIn('onExport(', selection)
        self.assertIn('PlaintextExportPresentation.companion.defaultConsentSurface(consent: plaintextExportConsent)', host)
        self.assertIn('let completion = consent.execute(port: port)', host)
        self.assertIn('store.persistedRevision == revision', host)
        self.assertIn('plaintextExportConsent === consent', host)
        self.assertIn('release: { payload = nil }', host)
        owner = (CONTRACT / 'PlaintextExportConsent.kt').read_text()
        self.assertIn('port.revision() == revision', owner)
        self.assertIn('port.handoff()', owner)
        self.assertIn('port.release()', owner)
        self.assertNotIn('PlaintextExportOutcome.SAVED', owner)
        navigation = (CONTRACT / 'PortableSurfaceNavigation.kt').read_text()
        self.assertIn('clearPlaintextExport = key == VaultSurfaceKeys.PLAINTEXT_EXPORT_CONFIRM && leaving', navigation)
        self.assertIn('if cleanup.clearPlaintextExport', host)


if __name__ == '__main__':
    unittest.main()
