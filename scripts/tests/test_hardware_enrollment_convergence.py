"""Portable transport enrollment uses the native shared PIN/form owner, not generic rows."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui'


class HardwareEnrollmentConvergenceTest(unittest.TestCase):
    def test_portable_transport_form_uses_shared_enrollment_leaf(self):
        owner = (UI / 'vault/HardwareSurface.kt').read_text()
        route = (UI / 'vault/SharedPortableSurface.kt').read_text()
        self.assertIn('"hardwareEnroll" -> HardwareSurfaceContent(HardwareSurface.EnrollmentTransports(', route)
        self.assertIn('primaryWarning = row("hardwareEnrollInfo")?.title.orEmpty()', route)
        self.assertIn('secondaryWarning = rowDetail("hardwareEnrollInfo")', route)
        self.assertIn('HardwareEnrollmentAction(it.key, it.title, it.enabled)', route)
        self.assertIn('surfaceActions.change("hardwareFidoPIN", pin.concatToString())', route)
        self.assertIn("finally { pin.fill('\\u0000') }", route)
        self.assertEqual(1, owner.count('HardwareEnrollmentDialog('))
        self.assertIn('is HardwareSurface.EnrollmentTransports -> HardwareSurfaceContent(HardwareSurface.Enrollment(', owner)
        self.assertIn('cancelWhileBusy = true, message = surface.message', owner)

    def test_native_defaults_preserve_noninterruptible_enrollment(self):
        leaf = (UI / 'unlock/HardwareEnrollmentDialog.kt').read_text()
        self.assertIn('cancelWhileBusy: Boolean = false', leaf)
        self.assertIn('if (busy && !cancelWhileBusy) return', leaf)
        self.assertIn('dismissEnabled = !busy || cancelWhileBusy', leaf)
        self.assertIn('else if (!busy && transportActions == null)', leaf)
        self.assertIn('if (!busy && action.enabled && onTransportSubmit != null)', leaf)
        self.assertIn('pin = ""\n                        onTransportSubmit(action.id, submitted)', leaf)
        self.assertNotIn('rememberSaveable', leaf)

    def test_swift_keeps_native_enrollment_session_and_callback_guards(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        route = host[host.index('case "hardwareEnrollNFC", "hardwareEnrollUSB":'):host.index('case "hardwareRemoveConfirm":')]
        for guard in ('surfaceKey == "hardwareEnroll", !hardwareBusy, surfaceEpoch == store.generation',
                      'draft.removeValue(forKey: "hardwareFidoPIN")', 'flow.reserve(port: authority,',
                      'self.surfaceKey == "hardwareEnroll"', 'flow.beginCompletion(ticket: ticket, port: authority)',
                      'flow.complete(ticket: ticket, port: authority, success: saved)', 'installHardwareUnlockEnvelope'):
            self.assertIn(guard, route)
