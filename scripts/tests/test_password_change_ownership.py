"""One password-change assembly owner, preserving in-session and lock-first lifecycles."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class PasswordChangeOwnershipTest(unittest.TestCase):
    def test_only_the_shared_owner_assembles_the_form(self):
        for tree in ('ui-foundation/src', 'desktop-compose/src'):
            for path in (ROOT / tree).rglob('*.kt'):
                if path.name in ('PasswordChangeDialog.kt', 'PasswordChangeSurface.kt'):
                    continue
                if any(part.endswith('Test') for part in path.parts):
                    continue
                self.assertNotIn('PasswordChangeDialog(', path.read_text(), str(path))
        owner = (COMMON / 'PasswordChangeSurface.kt').read_text()
        self.assertEqual(1, owner.count('PasswordChangeDialog('))
        self.assertIn('onSubmit = form::submit, onDismiss = form::dismiss', owner)
        self.assertIn('fun dismiss() { if (!busy) onDismiss() }', owner)
        for forbidden in ('data class ', 'rememberSaveable', 'val current:', 'val next:', 'import java.', 'import android.'):
            self.assertNotIn(forbidden, owner)

    def test_all_hosts_enter_shared_requests_and_keep_modes(self):
        desktop_dir = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'
        desktop = '\n'.join(p.read_text() for p in sorted(desktop_dir.glob('*.kt')))
        self.assertIn('PasswordChangeSurfaceContent(PasswordChangeSurface.Workflow(', desktop)
        for phase in ('INPUT', 'INVALID_INPUT', 'WORKING', 'CHANGED', 'FAILED'):
            self.assertIn('DesktopPasswordChange.Status.' + phase + ' -> PasswordChangePhase.' + phase, desktop)
        self.assertIn('if (storageAvailable()) rekey.submit(owner, current, next, confirmation)', desktop)
        self.assertNotIn('Password change did not report success. The vault remains locked.', desktop)
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        route = portable[portable.index('"passwordChange" ->'):portable.index('"biometricEnable" ->')]
        self.assertIn('PasswordChangeSurfaceContent(PasswordChangeSurface.Form(', route)
        self.assertIn('requiresUnlock = false', route)
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        self.assertIn('PasswordChangeSurfaceContent(PasswordChangeSurface.Form(', android)
        self.assertIn('if (!busy && result == null)', android)
        self.assertIn('Rendered UI submits only through PasswordChangeSurface.Form', android)

    def test_leaf_callbacks_enforce_readiness_not_just_button_enabled_state(self):
        leaf = (COMMON / 'PasswordChangeDialog.kt').read_text()
        self.assertIn('if (!busy && done)', leaf)
        self.assertIn('else if (PasswordChangeAdmission.canSubmit(', leaf)
        self.assertIn('clear(); onSubmit(a, b, c)', leaf)
        self.assertIn('onDismiss = { if (!busy) { clear(); onDismiss() } }', leaf)
        self.assertNotIn('rememberSaveable', leaf)
