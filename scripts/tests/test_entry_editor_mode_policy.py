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
            self.assertNotIn('onManageTags = if', block)
            self.assertNotIn('onDelete = if', block)
            # Importing an otpauth:// link is a tools-menu row, not an editor switch: the editor
            # carries no path of its own to the URI importer.
            self.assertNotIn('onSwitchToUriImport', block)
            self.assertNotIn('switchToUriImport', block)
        self.assertIn('editing = editingEntry', manual)
        self.assertIn('editing = rowValue(VaultOperationSurfaces.editingKey) == "true"', email)
        # canShowQr is native payload capability, not another presentation-mode rule.
        self.assertIn('onShowQrCode = if (rowValue("canShowQr") == "true")', manual)
        self.assertNotIn('editingEntry && rowValue("canShowQr")', manual)

    def test_common_owner_and_direct_leaves_share_navigation_and_tool_gates(self):
        owner = (COMMON / 'EntryEditorSurface.kt').read_text()
        self.assertIn('EntryEditorActionPolicy.creationNavigation(editing, busy)', owner)
        self.assertIn('EntryEditorActionPolicy.editActions(editing, busy)', owner)
        for action in ('onShowQrCode', 'onShareKeystrokes', 'onDelete'):
            self.assertIn(action + ' = if (surface.editActionsEnabled) surface.' + action + ' else null', owner)
        for name in ('SharedManualEntryDialog.kt', 'SharedPasswordEntryDialog.kt', 'SharedEmailAccountDialog.kt'):
            leaf = (COMMON / name).read_text()
            # Four gated actions left per leaf (submit, the two form switches and cancel/close);
            # the URI-import switch was the fifth and is gone.
            self.assertGreaterEqual(leaf.count('EntryEditorActionPolicy.creationNavigation(editing, busy)'), 4, name)
            self.assertNotIn('switchUriImport', leaf)
        for name in ('SharedManualEntryDialog.kt', 'SharedPasswordEntryDialog.kt'):
            self.assertIn('EntryEditorActionPolicy.editActions(editing, busy)', (COMMON / name).read_text())

    def test_android_and_common_router_retain_identity_epoch_and_draft_clearing(self):
        android = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt').read_text()
        block = android.split('val request = editor', 1)[1]
        self.assertNotIn('onSwitchToUriImport', block)
        self.assertNotIn('onOpenUriImport', android)
        self.assertIn('if (!ended && editor === request)', block)
        # Nothing replaces the editor with an import any more: the callbacks that survive only
        # clear the editor they own, and every submit re-checks the identity first.
        self.assertIn('onDismiss = { if (editor === request) clearEntryEditor() }', block)
        self.assertNotIn('open()', block)
        router = (COMMON / 'SharedEntryEditorDialog.kt').read_text()
        self.assertIn('expectedEpoch != epoch || !EntryEditorActionPolicy.creationNavigation(editing)', router)
        self.assertIn('epoch++', router)
        self.assertEqual(3, router.count('inputKey = inputKey to switchEpoch'))
        self.assertIn('input = PortableEntryDraft()\n                                onSwitchToPassword()', (COMMON / 'SharedManualEntryDialog.kt').read_text())
