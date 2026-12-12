"""Common hardware account callbacks enforce admission independently of disabled buttons."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
OWNER = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt'


class OathRequestAdmissionTest(unittest.TestCase):
    def test_account_callbacks_use_common_admission_and_preserve_optional_capabilities(self):
        owner = OWNER.read_text()
        dispatch = owner[owner.index('is HardwareSurface.Oath ->'):]
        self.assertIn('onSubmit = surface::submit', dispatch)
        self.assertIn('onDismiss = surface::dismiss', dispatch)
        for callback, method in (('onCopyCode', 'copy'), ('onDelete', 'delete'), ('onRename', 'rename')):
            self.assertIn(callback + ' = if (surface.' + callback + ' != null) surface::' + method + ' else null', dispatch)
        self.assertNotIn('onSubmit = surface.onSubmit', dispatch)
        self.assertNotIn('onDismiss = surface.onDismiss', dispatch)

    def test_rejected_account_commands_erase_pin_without_consuming_valid_retry(self):
        owner = OWNER.read_text()
        oath = owner[owner.index('    class Oath('):owner.index('    class Transport(')]
        self.assertIn('!accepting || busy || (index != null && index !in labels.indices)', oath)
        self.assertIn('accepting = false\n            return true', oath)
        self.assertEqual(3, oath.count("pin.fill('\\u0000')"))
        self.assertIn('HardwareInteractionPolicy.canRename(busy, true, name, "RENAME") && claim(index)', oath)
        self.assertIn('codes.getOrNull(index) != null', oath)
        self.assertIn('fun dismiss() { accepting = false; onDismiss() }', oath)
        self.assertNotIn('pin.toString', oath)
        self.assertNotIn('String(pin)', oath)

    def test_effect_adapters_retain_native_authorization(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for effect in ('hardwareOath.submit(request, pin, index, lifetime::checkActive)',
                       'hardwareOath.rename(request, pin, index, issuer, name, lifetime::checkActive)',
                       'deleteConfirmed = true, active = lifetime::checkActive'):
            self.assertIn(effect, host)
        engine = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareOath.kt').read_text()
        self.assertIn('pending === request', engine)
        self.assertIn('!state.isLocked', engine)
