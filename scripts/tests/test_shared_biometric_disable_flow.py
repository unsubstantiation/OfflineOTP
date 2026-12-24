"""Ownership guards, not device-level proof of biometric key deletion."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedBiometricDisableFlowTest(unittest.TestCase):
    def test_settings_only_attaches_common_confirmation(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        body = activity.split('private fun showSharedBiometricSelection()', 1)[1].split('private fun showSharedSeparateBackupPassword()', 1)[0]
        for marker in ('AndroidBiometricDisable.flow(this)', 'if (!flow.available) return', 'BiometricDisableComposeView(', 'ownsHost = isOwned'):
            self.assertIn(marker, body)
        for forbidden in ('DeleteConfirmationComposeView', 'onConfirm =', 'BiometricKeyStore.clear', 'BiometricKeyStore.save', 'R.string.biometric_disable'):
            self.assertNotIn(forbidden, body)

    def test_common_owns_retry_confirmation_and_completion(self):
        flow = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BiometricDisableFlow.kt').read_text()
        for marker in ('if (!available || closed || submitting)', 'port.authorized() && !closed', 'port.generation() == generation',
                       'port.disable()', 'error = text(BiometricDisableText.FAILED)', 'finally { submitting = false }'):
            self.assertIn(marker, flow)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedBiometricDisableFlow.kt').read_text()
        for marker in ('ConfirmationSurface.Message(', 'busy = flow.submitting', 'error = flow.error.ifEmpty',
                       'if (saved) onDisabled', 'onDispose { flow.close() }'):
            self.assertIn(marker, renderer)

    def test_adapter_is_disable_only_and_checks_native_state(self):
        adapter = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBiometricDisable.kt').read_text()
        for marker in ('synchronized(VaultSession.MutationLock)', 'if (!authorized())', 'BiometricKeyStore.clear(context)',
                       '!BiometricKeyStore.isEnabled(context) && !BiometricKeyStore.hasStoredKey(context)'):
            self.assertIn(marker, adapter)
        for forbidden in ('BiometricKeyStore.save(', 'setEnabled(context, true)', 'ComposeView', 'closeHost'):
            self.assertNotIn(forbidden, adapter)
