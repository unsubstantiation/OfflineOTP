"""Editor adapters hand off capabilities; common code owns mode and action admission."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class EntryEditorModePolicyTest(unittest.TestCase):
    def test_portable_projects_editing_once_instead_of_branching_each_effect(self):
        source = (COMMON / 'SharedPortableSurface.kt').read_text()
        manual = source.split('"editor" -> {', 1)[1].split('else -> when {', 1)[0]
        email = source.split('"emailEditor" ->', 1)[1].split('"passwordCreate" ->', 1)[0]
        for block in (manual, email):
            self.assertNotIn('onSwitchToUriImport = if', block)
            self.assertNotIn('onManageTags = if', block)
            self.assertNotIn('onDelete = if', block)
            self.assertIn('onSwitchToUriImport = { onAction("switchToUriImport") }', block)
        self.assertIn('editing = editingEntry', manual)
        self.assertIn('editing = rowValue(VaultOperationSurfaces.editingKey) == "true"', email)
        # canShowQr is native payload capability, not another presentation-mode rule.
        self.assertIn('onShowQrCode = if (rowValue("canShowQr") == "true")', manual)
        self.assertNotIn('editingEntry && rowValue("canShowQr")', manual)

    def test_common_owner_and_direct_leaves_share_navigation_and_tool_gates(self):
        owner = (COMMON / 'EntryEditorSurface.kt').read_text()
        self.assertIn('EntryEditorActionPolicy.creationNavigation(editing, busy)', owner)
        self.assertIn('EntryEditorActionPolicy.editActions(editing, busy)', owner)
        for action in ('onShowQrCode', 'onShareKeystrokes', 'onManageTags', 'onDelete'):
            self.assertIn(action + ' = if (surface.editActionsEnabled) surface.' + action + ' else null', owner)
        for name in ('SharedManualEntryDialog.kt', 'SharedPasswordEntryDialog.kt', 'SharedEmailAccountDialog.kt'):
            leaf = (COMMON / name).read_text()
            self.assertGreaterEqual(leaf.count('EntryEditorActionPolicy.creationNavigation(editing, busy)'), 6, name)
        for name in ('SharedManualEntryDialog.kt', 'SharedPasswordEntryDialog.kt'):
            self.assertIn('EntryEditorActionPolicy.editActions(editing, busy)', (COMMON / name).read_text())

    def test_android_and_common_router_retain_identity_epoch_and_draft_clearing(self):
        android = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComposeView.kt').read_text()
        block = android.split('val request = editor', 1)[1]
        self.assertIn('onSwitchToUriImport = onOpenUriImport?.let', block)
        self.assertNotIn('onSwitchToUriImport = if (!request.editing)', block)
        self.assertIn('if (!ended && editor === request)', block)
        self.assertIn('clearEntryEditor()\n                            open()', block)
        router = (COMMON / 'SharedEntryEditorDialog.kt').read_text()
        self.assertIn('expectedEpoch != epoch || !EntryEditorActionPolicy.creationNavigation(editing)', router)
        self.assertIn('epoch++', router)
        self.assertEqual(3, router.count('inputKey = inputKey to switchEpoch'))
        self.assertIn('input = PortableEntryDraft()\n                                onSwitchToPassword()', (COMMON / 'SharedManualEntryDialog.kt').read_text())
