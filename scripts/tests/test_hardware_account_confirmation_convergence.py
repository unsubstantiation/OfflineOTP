"""Portable and native account confirmations share one typed request and leaf owner."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class HardwareAccountConfirmationConvergenceTest(unittest.TestCase):
    def test_only_request_owner_assembles_confirmation_forms(self):
        for tree in ('ui/src', 'ui-foundation/src', 'desktop-compose/src'):
            for path in (ROOT / tree).rglob('*.kt'):
                if path.name in ('HardwareOathDialog.kt', 'HardwareAccountConfirmationSurface.kt') or any(part.endswith('Test') for part in path.parts):
                    continue
                for leaf in ('HardwareOathRenameDialog(', 'HardwareOathDeleteDialog('):
                    self.assertNotIn(leaf, path.read_text(), str(path))
        owner = (UI / 'HardwareAccountConfirmationSurface.kt').read_text()
        for kind in ('Rename', 'Delete'):
            self.assertEqual(1, owner.count('HardwareOath' + kind + 'Dialog('))
            self.assertIn('HardwareAccountConfirmationSurface.' + kind, (UI / 'HardwareOathDialog.kt').read_text())
        self.assertEqual(2, owner.count('onConfirm = surface::confirm, onDismiss = surface::dismiss'))
        self.assertNotIn('data class ', owner)

    def test_portable_forms_handoff_typed_confirmation_only_after_common_form_accepts(self):
        route = (UI / 'SharedPortableSurface.kt').read_text()
        route = route[route.index('"hardwareOath" ->'):route.index('"hardwareSeedCopy" ->')]
        for mode in ('rename', 'delete'):
            self.assertIn('listOf(dialogKey, "' + mode + '", ' + mode + 'Warning.value, attempt)', route)
        self.assertIn('capable = renameWarning.enabled', route)
        self.assertIn('surfaceActions.change("hardwareRenameConfirmation", "RENAME")', route)
        self.assertIn('surfaceActions.change("hardwareDeleteConfirmation", "DELETE")', route)
        self.assertEqual(2, route[:route.index("                else -> {")].count("pin.fill('\\u0000')"))
        self.assertEqual(4, route.count('surfaceActions.change("hardwarePassword", "")'))
        self.assertIn('HardwareSurfaceContent(HardwareSurface.Oath(', route)
        self.assertNotIn('PortableSurfaceDialog(', route)
        self.assertIn('errorText = refusal ?: dialog.message.ifEmpty { null }', route)
        self.assertIn('if (message != null) { refusal = message; attempt++ }', route)
        self.assertIn('complete(onAction("hardwareRenameConfirm"))', route)
        self.assertIn('complete(onAction("hardwareDeleteConfirm"))', route)

    def test_native_authorization_and_typed_words_remain_enforced(self):
        leaf = (UI / 'HardwareOathDialog.kt').read_text()
        self.assertIn('if (accepting && HardwareInteractionPolicy.canRename(busy, true, name, confirmation))', leaf)
        self.assertIn('if (accepting && HardwareInteractionPolicy.canDelete(busy, confirmation))', leaf)
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for guard in ('draft["hardwareRenameConfirmation"] == "RENAME"',
                      'draft["hardwareDeleteConfirmation"] == "DELETE"',
                      'hardwareAccounts[selected].permitsRename(issuer: issuer, account: name)'):
            self.assertIn(guard, host)
