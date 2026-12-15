"""Ownership contracts for authentication selection, not native credential-task execution."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedAuthenticationSelectionFlowTest(unittest.TestCase):
    def test_activity_only_attaches_and_dispatches_accepted_native_handoffs(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        body = source.split('private fun showSharedAuthentication()', 1)[1].split('private fun startSharedCredentialsChange(', 1)[0]
        for marker in ('AndroidAuthenticationSelection.flow', 'AuthenticationSelectionComposeView(', 'ownsHost = isOwned',
                       'AuthenticationSelectionAction.PASSWORD_ENTRY', 'AuthenticationSelectionAction.DISABLE', 'AuthenticationSelectionAction.DEVICE'):
            self.assertIn(marker, body)
        for forbidden in ('SingleChoiceSelectionComposeView', 'settings_entries_auth', 'modes[index]', 'isKeyguardSecure',
                          'settings_dialog_msg_auth_invalid_with_encryption', 'initialSelected ='):
            self.assertNotIn(forbidden, body)

    def test_common_owns_semantics_admission_and_error_presentation(self):
        flow = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/AuthenticationSelectionFlow.kt').read_text()
        for marker in ('enum class AuthenticationMethod { NONE, PASSWORD, DEVICE }', 'labels.keys == methods.toSet()',
                       'encryption != currentEncryption', 'method != AuthenticationMethod.PASSWORD', 'port.deviceSecure()',
                       'error = text(AuthenticationSelectionText.DEVICE_NOT_SECURE)', 'finally { submitting = false }'):
            self.assertIn(marker, flow)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedAuthenticationSelectionFlow.kt').read_text()
        for marker in ('ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(', 'busy = flow.submitting', 'error = flow.error.ifEmpty',
                       'if (action != null) onSelected(action)', 'onDispose { flow.close() }'):
            self.assertIn(marker, renderer)

    def test_adapter_exposes_only_native_catalog_and_capabilities(self):
        adapter = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidAuthenticationSelection.kt').read_text()
        for marker in ('VaultSession.isCurrent(epoch)', 'isKeyguardSecure()', 'AuthenticationMethod.valueOf(method.name)',
                       'labels.size != native.size'):
            self.assertIn(marker, adapter)
        for forbidden in ('onConfirm', 'ComposeView', 'ChangeCredentialsTask', 'closeHost', 'startSharedCredentialsChange'):
            self.assertNotIn(forbidden, adapter)
