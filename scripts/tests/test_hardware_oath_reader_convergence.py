"""Portable OATH reading/account actions use the native common form, not generic row UI."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class HardwareOathReaderConvergenceTest(unittest.TestCase):
    def test_reader_no_longer_falls_back_to_generic_rows(self):
        route = (UI / 'SharedPortableSurface.kt').read_text()
        route = route[route.index('"hardwareOath" ->'):route.index('"hardwareSeedCopy" ->')]
        self.assertNotIn('PortableSurfaceDialog(', route)
        self.assertIn('HardwareSurfaceContent(HardwareSurface.Oath(', route)
        self.assertIn('transportControls = controls', route)
        self.assertIn('HardwareOathReadAction(it.key, it.title, it.enabled)', route)
        self.assertIn('account.value != "false"', route)  # Unknown metadata requires counter consent.
        self.assertIn('complete(onAction("hardwareCalculate:$index"))', route)
        self.assertIn('complete(onAction("hardwareRenameSelect:$it"))', route)
        self.assertIn('complete(onAction("hardwareDeleteSelect:$it"))', route)
        self.assertEqual(2, route.count('surfaceActions.change("hardwareCounterConsent", "false")'))

    def test_shared_form_owns_nonsticky_consent_transport_account_and_code_layout(self):
        leaf = (UI / 'HardwareOathDialog.kt').read_text()
        self.assertIn('var counterConsent by remember(inputKey) { mutableStateOf(false) }', leaf)
        self.assertIn('pin = ""; counterConsent = false', leaf)
        self.assertIn('transportControls.reads.forEach', leaf)
        self.assertIn('transportControls?.canCalculate(index, counterConsent)', leaf)
        self.assertIn('transportControls.calculate(index, value, consent)', leaf)
        self.assertIn('Text(transportControls.code)', leaf)
        self.assertIn('onClick = { transportControls.copy() }', leaf)
        self.assertIn('Text(account.renameDetail)', leaf)
        self.assertIn('if (transportControls == null) strings.readRefresh else null', leaf)
        self.assertNotIn('rememberSaveable', leaf)

    def test_request_snapshots_metadata_and_does_not_replace_native_authorization(self):
        request = (UI / 'HardwareOathTransportControls.kt').read_text()
        self.assertIn('reads.toList()', request)
        self.assertIn('accounts.toList()', request)
        self.assertIn('HardwareInteractionPolicy.canCalculate(busy, account.counterBased, consent)', request)
        self.assertIn('accounts.count { it.index == account.index } == 1', request)
        self.assertIn('reads.count { it.id == id } == 1', request)
        self.assertIn("else pin.fill('\\u0000')", request)
        self.assertIn('active && !busy && copyEnabled && !code.isNullOrEmpty()', request)
        self.assertNotIn('data class ', request)
        self.assertNotIn('String(pin)', request)
        native = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('flow.begin(port: authority, operation: operation, counterBased: account?.counterBased == true,', native)
        self.assertIn('counterConsent: consent, passwordLength:', native)
        self.assertIn('let expires = hardwareCodeExpiry, expires > Date()', native)
        self.assertIn('flow.complete(ticket: ticket, port: authority,', native)
