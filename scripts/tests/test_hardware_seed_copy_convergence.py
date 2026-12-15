"""Portable seed copying renders the native shared form; consent is local and non-sticky."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class HardwareSeedCopyConvergenceTest(unittest.TestCase):
    def test_portable_routes_into_one_leaf_and_preserves_transport_capabilities(self):
        route = (UI / 'SharedPortableSurface.kt').read_text()
        route = route[route.index('"hardwareSeedCopy" ->'):route.index('"hardwareEnroll" ->')]
        self.assertIn('HardwareSurfaceContent(HardwareSurface.SeedCopyTransports(', route)
        self.assertIn('HardwareCopyTransport(it.key, it.title, it.enabled)', route)
        self.assertIn('candidates.getOrNull(index)?.takeIf { it.enabled }', route)
        self.assertIn('selected.detail', route)
        owner = (UI / 'HardwareSurface.kt').read_text()
        self.assertEqual(1, owner.count('HardwareCopyDialog('))
        self.assertIn('is HardwareSurface.SeedCopyTransports -> HardwareSurfaceContent(HardwareSurface.Copy(', owner)
        self.assertIn('HardwareInteractionPolicy.canCopy(busy, true, consent,', owner)
        self.assertIn('actions.count { it.id == id } == 1', owner)

    def test_shared_form_requires_and_consumes_explicit_consent(self):
        leaf = (UI / 'HardwareCopyDialog.kt').read_text()
        self.assertIn('var consent by remember(inputKey, selected) { mutableStateOf(false) }', leaf)
        self.assertIn('enabled = !busy && action.enabled && (consentLabel == null || consent)', leaf)
        self.assertIn('val value = pin.toCharArray(); val authorized = consent', leaf)
        self.assertIn('pin = ""; consent = false\n                                onTransportSubmit(action.id, value, requireTouch, authorized)', leaf)
        self.assertIn('onDismiss = { pin = ""; consent = false; onDismiss() }', leaf)
        self.assertNotIn('rememberSaveable', leaf)
        self.assertIn('transportActions: List<HardwareCopyTransport>? = null', leaf)
        self.assertIn('consentLabel: String? = null', leaf)

    def test_bridge_handoff_wipes_buffer_and_native_authorization_remains(self):
        route = (UI / 'SharedPortableSurface.kt').read_text()
        for key in ('hardwareSeedPassword', 'hardwareSeedTouch', 'hardwareSeedConsent'):
            self.assertIn('surfaceActions.change("' + key + '"', route)
        self.assertIn("finally { pin.fill('\\u0000') }", route)
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        native = host[host.index('case "hardwareSeedNFC", "hardwareSeedUSB":'):host.index('case "hardwareEnroll", "hardwareRemove":')]
        for guard in ('surfaceEpoch == store.generation', 'store.entries[index].compact() == hardwareCopyFields',
                      'draft["hardwareSeedConsent"] == "true"', 'draft["hardwareSeedConsent"] = "false"',
                      'draft.removeValue(forKey: "hardwareSeedPassword")',
                      'let flow = hardwareSeedCopy', 'flow.complete(port: authority, outcome: error == nil ? .copied : .uncertain)'):
            self.assertIn(guard, native)
        # The opening generation is captured by the flow and re-checked through the authority delegate,
        # which reads the live store generation rather than a captured local.
        self.assertIn('HardwareSeedCopyFlow(generation: Int64(store.generation)', host)
        authority = host.split('private func seedCopyAuthority(', 1)[1].split('private func cancelHardwareSeedCopy', 1)[0]
        self.assertIn('Int64(self?.store.generation ?? -1)', authority)
        self.assertNotIn('self.store.generation == generation', native)
