"""Shared encryption choice/consent ownership; does not execute encryption."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedEncryptionSelectionFlowTest(unittest.TestCase):
    def test_activity_only_attaches_and_dispatches_native_effects(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        body = source.split('private fun showSharedEncryption()', 1)[1].split('/** Enrollment lives', 1)[0]
        for marker in ('AndroidEncryptionSelection.flow', 'EncryptionSelectionComposeView(', 'ownsHost = isOwned',
                       'EncryptionSelectionAction.AUTHENTICATE_PASSWORD', 'EncryptionSelectionAction.DEVICE_KEY'):
            self.assertIn(marker, body)
        for forbidden in ('SingleChoiceSelectionComposeView', 'DeleteConfirmationComposeView', 'initialSelected',
                          'settings_values_encryption', 'DatabaseHelper.isPortableVault', 'settings!!.getAuthCredentials()'):
            self.assertNotIn(forbidden, body)
        self.assertNotIn('private fun confirmSharedEncryptionChange', source)

    def test_common_owns_prerequisites_stages_and_lifetime(self):
        flow = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/EncryptionSelectionFlow.kt').read_text()
        for marker in ('EncryptionSelectionStage.CONFIRM', 'port.portableVault()', 'port.passwordAuthentication()',
                       'port.hasPassword()', 'current != original', 'if (!eligible(method)) return null',
                       'port.generation() == generation', 'finally { submitting = false }'):
            self.assertIn(marker, flow)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEncryptionSelectionFlow.kt').read_text()
        for marker in ('ConfirmationSurface.SingleChoice(', 'ConfirmationSurface.Message(', 'onDispose { flow.close() }',
                       'complete(flow.confirm())', 'error = flow.error.ifEmpty'):
            self.assertIn(marker, renderer)

    def test_adapter_never_returns_passwords_or_chooses_workflow(self):
        adapter = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidEncryptionSelection.kt').read_text()
        self.assertIn('override fun hasPassword() = settings.getAuthCredentials().isNotEmpty()', adapter)
        for forbidden in ('ComposeView', 'startEncryptionChangeTask', 'onConfirm', 'closeHost'):
            self.assertNotIn(forbidden, adapter)
