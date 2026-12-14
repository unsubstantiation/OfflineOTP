"""Local record removal has one phase/presentation owner, never prose-derived outcomes."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


class HardwareRemovalConvergenceTest(unittest.TestCase):
    def test_portable_and_native_use_the_same_phase_and_form_owner(self):
        summary = (CONTRACT / 'PortableHardwareSummary.kt').read_text()
        self.assertIn('enum class PortableHardwareRemovalPhase { CONFIRM, REMOVING, REMOVED, FAILED }', summary)
        owner = (UI / 'HardwareSurface.kt').read_text()
        self.assertIn('typealias HardwareRemovalPhase = com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase', owner)
        route = (UI / 'SharedPortableSurface.kt').read_text()
        route = route[route.index('"hardwareRemove" ->'):route.index('"hardwareOath" ->')]
        self.assertIn('HardwareSurfaceContent(HardwareSurface.Removal(', route)
        self.assertIn('it.name == rowValue("hardwareRemoveInfo")', route)
        self.assertIn('?: HardwareRemovalPhase.FAILED', route)
        self.assertIn('onRemove = { onAction("hardwareRemoveConfirm") }', route)
        self.assertNotIn('contains(', route)
        self.assertNotIn('message ==', route)
        self.assertIn('onConfirm = surface::confirm, onDismiss = surface::dismiss', owner)

    def test_native_removal_is_one_shot_and_projects_both_outcomes(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('summary.removalPhase = hardwareRemoval?.phase ?? .confirm', host)
        route = host[host.index('case "hardwareRemoveConfirm":'):host.index('case "hardwareOath":', host.index('case "hardwareRemoveConfirm":'))]
        self.assertIn('!hardwareBusy && surfaceEpoch == store.generation', route)
        self.assertIn('removal.beginSnapshot(currentGeneration:', route)
        self.assertLess(route.index('removal.beginSnapshot('), route.index('try store.removeHardwareUnlockEnvelope()'))
        self.assertEqual(1, route.count('try store.removeHardwareUnlockEnvelope()'))
        self.assertIn('removal.complete(success: success', route)
        self.assertIn('removal.message(words:', route)
        opened = host[host.index('case "hardwareEnroll", "hardwareRemove":'):host.index('case "hardwareEnrollNFC", "hardwareEnrollUSB":')]
        self.assertIn('HardwareRemovalFlow(generation: Int64(store.generation))', opened)
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareRemoval.kt').read_text()
        self.assertIn('internal val flow = HardwareRemovalFlow(generation)', desktop)
        self.assertIn('request.flow.begin(', desktop)
        self.assertIn('request.flow.complete(', desktop)
        common = (CONTRACT / 'HardwareRemovalFlow.kt').read_text()
        self.assertIn('phase = PortableHardwareRemovalPhase.REMOVING', common)
        self.assertIn('phase = if (success) PortableHardwareRemovalPhase.REMOVED else PortableHardwareRemovalPhase.FAILED', common)

    def test_common_removal_acknowledgement_is_consumed(self):
        owner = (UI / 'HardwareSurface.kt').read_text()
        removal = owner[owner.index('    class Removal('):owner.index('    class CopyWorkflow(')]
        self.assertIn('if (!accepting) return', removal)
        self.assertIn('accepting = false\n            if (phase == HardwareRemovalPhase.CONFIRM) onRemove() else onDismiss()', removal)
        self.assertIn('fun dismiss() { accepting = false; onDismiss() }', removal)
