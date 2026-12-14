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
        # Transport rows now project capability; the shared form owns local per-operation
        # consent. Both request and rendered callback must enforce it, not just row metadata.
        for capability in ('supportedNfc', 'supportedUsb'):
            self.assertIn('enabled = enabled && summary.' + capability, rows)
        request = (FOUNDATION / 'HardwareSurface.kt').read_text()
        self.assertIn('HardwareInteractionPolicy.canCopy(busy, true, consent,', request)
        leaf = (FOUNDATION / 'HardwareCopyDialog.kt').read_text()
        self.assertIn('(consentLabel == null || consent)', leaf)
        self.assertIn('pin = ""; consent = false', leaf)
        controls = (FOUNDATION / 'HardwareOathTransportControls.kt').read_text()
        self.assertIn('HardwareInteractionPolicy.canCalculate(busy, account.counterBased, consent)', controls)
        self.assertIn('transportControls?.canCalculate(index, counterConsent)', (FOUNDATION / 'HardwareOathDialog.kt').read_text())
        self.assertIn('PortableRow("hardwareRemoveConfirm", text.removeAction, enabled = !summary.busy && phase == PortableHardwareRemovalPhase.CONFIRM)', rows)
        # Row-based OATH retains per-row busy; enrollment/copy have dedicated renderers
        # that explicitly permits cancellation while surface.busy is set.
        self.assertNotIn('busy = summary.busy', rows[rows.index('    fun oath('):])
        self.assertIn('busy = summary.busy', rows[:rows.index('    fun remove(')])

    def test_swift_keeps_session_consent_and_device_side_validation(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        copy = host[host.index('case "hardwareSeedNFC", "hardwareSeedUSB":'):host.index('case "hardwareEnroll", "hardwareRemove":')]
        self.assertIn('!hardwareBusy', copy)
        self.assertIn('surfaceEpoch == store.generation', copy)
        self.assertIn('consent: draft["hardwareSeedConsent"] == "true"', copy)
        self.assertIn('flow.beginWrite(port: authority,', copy)
        self.assertIn('flow.start(port: authority)', copy)
        self.assertIn('draft["hardwareSeedConsent"] = "false"', copy)
        reader = host[host.index('private func runHardware('):host.index('private func close()', host.index('private func runHardware('))]
        self.assertIn('guard active, foreground, store.isUnlocked, surfaceKey == "hardwareOath", !hardwareBusy', reader)
        self.assertIn('flow.begin(port: authority, operation: operation', reader)
        self.assertIn('counterBased: account?.counterBased == true,', reader)
        self.assertIn('counterConsent: consent, passwordLength:', reader)
        self.assertIn('draft["hardwareCounterConsent"] = "false"', reader)
        self.assertIn('flow.complete(ticket: ticket, port: authority,', reader)
        self.assertIn('self.hardwareOathCommand === flow', reader)
        self.assertIn('Int64(self?.store.generation ?? -1)', reader)
        self.assertIn('hardwareAccounts[selected].permitsRename(issuer: issuer, account: name)', host)
