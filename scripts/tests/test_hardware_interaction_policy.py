"""Common readiness is presentation policy, not a substitute for effect-side authorization."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
FOUNDATION = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class HardwareInteractionPolicyTest(unittest.TestCase):
    def test_portable_and_native_typed_confirmations_share_policy(self):
        rows = (PORTABLE / 'VaultHardwareSurfaces.kt').read_text()
        native = (FOUNDATION / 'HardwareOathDialog.kt').read_text()
        for method in ('canRename', 'canDelete'):
            for source in (rows, native):
                self.assertIn('HardwareInteractionPolicy.' + method + '(', source)
        self.assertIn('summary.busy, account.canRename,', rows)
        self.assertIn('summary.renameName, summary.renameConfirmation', rows)
        self.assertIn('if (accepting && HardwareInteractionPolicy.canRename(', native)
        self.assertIn('if (accepting && HardwareInteractionPolicy.canDelete(', native)
        self.assertNotIn('rememberSaveable', native)

    def test_portable_seed_and_hotp_rows_require_one_operation_consent(self):
        rows = (PORTABLE / 'VaultHardwareSurfaces.kt').read_text()
        self.assertEqual(2, rows.count('enabled = HardwareInteractionPolicy.canCopy('))
        for capability in ('supportedNfc', 'supportedUsb'):
            self.assertIn('summary.busy, summary.copyIndex >= 0, summary.copyConsent, summary.' + capability, rows)
        self.assertIn('HardwareInteractionPolicy.canCalculate(summary.busy, account.counterBased, summary.counterConsent)', rows)
        self.assertIn('PortableRow("hardwareRemoveConfirm", text.removeAction, enabled = !summary.busy)', rows)
        # Busy is deliberately per-row: turning on surface.busy also disables cancellation.
        self.assertNotIn('busy = summary.busy', rows)

    def test_swift_keeps_session_consent_and_device_side_validation(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        copy = host[host.index('case "hardwareSeedNFC", "hardwareSeedUSB":'):host.index('case "hardwareEnroll", "hardwareRemove":')]
        self.assertIn('!hardwareBusy', copy)
        self.assertIn('surfaceEpoch == store.generation', copy)
        self.assertIn('draft["hardwareSeedConsent"] == "true"', copy)
        self.assertIn('draft["hardwareSeedConsent"] = "false"', copy)
        reader = host[host.index('private func runHardware('):host.index('private func close()', host.index('private func runHardware('))]
        self.assertIn('guard active, store.isUnlocked, surfaceKey == "hardwareOath", !hardwareBusy', reader)
        self.assertIn('account?.counterBased != true || consent', reader)
        self.assertIn('draft["hardwareCounterConsent"] = "false"', reader)
        self.assertIn('self.store.generation == generation', reader)
        self.assertIn('hardwareAccounts[selected].permitsRename(issuer: issuer, account: name)', host)
