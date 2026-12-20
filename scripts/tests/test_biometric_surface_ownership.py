"""Biometric credential confirmation is a shared settings request, never a native form."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class BiometricSurfaceOwnershipTest(unittest.TestCase):
    def test_only_settings_owner_assembles_the_leaf(self):
        for tree in ('ui-foundation/src', 'desktop-compose/src'):
            for path in (ROOT / tree).rglob('*.kt'):
                if path.name in ('BiometricEnableDialog.kt', 'SettingsSurface.kt') or any(part.endswith('Test') for part in path.parts):
                    continue
                self.assertNotIn('BiometricEnableDialog(', path.read_text(), str(path))
        owner = (COMMON / 'SettingsSurface.kt').read_text()
        self.assertEqual(1, owner.count('BiometricEnableDialog('))
        self.assertIn('onConfirm = surface::confirm, onDismiss = surface::dismiss', owner)
        self.assertIn('active && !busy && password.isNotEmpty()', owner)
        self.assertIn('password.length <= PortableInputBounds.MAX_TEXT_CHARS', owner)

    def test_portable_busy_state_and_identity_are_not_lost(self):
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        route = portable[portable.index('"biometricEnable" ->'):portable.index('"prefsExportConfirm" ->')]
        self.assertIn('SettingsSurfaceContent(SettingsSurface.Biometric(', route)
        self.assertIn('inputKey = dialogKey', route)
        self.assertIn('busy = dialog.busy', route)
        self.assertIn('surfaceActions.change("password", password)', route)
        self.assertIn('onAction("confirm")', route)
        leaf = (COMMON / 'BiometricEnableDialog.kt').read_text()
        self.assertIn('remember(inputKey) { mutableStateOf("") }', leaf)
        self.assertIn('remember(inputKey) { mutableStateOf(initialError) }', leaf)
        self.assertIn('if (!busy && password.isNotEmpty() && password.length <= PortableInputBounds.MAX_TEXT_CHARS)', leaf)
        self.assertIn('password = ""\n                error = onConfirm(submitted)', leaf)
        self.assertNotIn('rememberSaveable', leaf)
        self.assertIn('fun dismiss() { password = ""; onDismiss() }', leaf)

    def test_android_keeps_native_busy_and_closed_guards(self):
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        start = android.index('class BiometricEnableComposeView(')
        end = android.index('class DeleteConfirmationComposeView(', start)
        route = android[start:end]
        self.assertIn('SettingsSurfaceContent(SettingsSurface.Biometric(', route)
        self.assertIn('inputKey = this', route)
        self.assertIn('if (dismissals > 0 || busy) return null', route)
        self.assertIn('onConfirm = ::submitPassword', route)
        self.assertIn('operationError = operationError', route)
