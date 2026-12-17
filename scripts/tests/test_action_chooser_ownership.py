"""One action/copy chooser owner retains native authority and portable row capabilities."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class ActionChooserOwnershipTest(unittest.TestCase):
    def test_only_common_owner_assembles_leaf(self):
        for tree in ('ui/src', 'ui-foundation/src', 'desktop-compose/src'):
            for path in (ROOT / tree).rglob('*.kt'):
                if path.name in ('EntryCopyDialog.kt', 'ActionChooserSurface.kt') or any(part.endswith('Test') for part in path.parts):
                    continue
                self.assertNotIn('EntryCopyDialog(', path.read_text(), str(path))
        owner = (COMMON / 'ActionChooserSurface.kt').read_text()
        self.assertIn('onSelect = surface::select, onDismiss = surface::dismiss', owner)
        self.assertIn('fields.toList()', owner)
        self.assertIn('enabledIndices?.toSet()', owner)
        self.assertIn('active && !busy && index in fields.indices', owner)
        self.assertIn('fun dismiss() { active = false; onDismiss() }', owner)
        self.assertNotIn('data class ', owner)

    def test_portable_sort_and_entry_actions_preserve_disabled_and_busy_state(self):
        route = (COMMON / 'SharedPortableSurface.kt').read_text()
        self.assertEqual(2, route.count('ActionChooserSurfaceContent(ActionChooserSurface('))
        self.assertIn('enabledIndices = sortRows.indices.filter { sortRows[it].enabled }.toSet()', route)
        self.assertIn('enabledIndices = rows.indices.filter { rows[it].enabled }.toSet()', route)
        self.assertIn('busy = dialog.busy', route)
        leaf = (COMMON / 'EntryCopyDialog.kt').read_text()
        self.assertIn('enabled = enabled, onClick = { if (enabled) onSelect(index) }', leaf)

    def test_desktop_maps_semantic_field_kinds_and_keeps_clipboard_handlers(self):
        desktop = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'
        host = '\n'.join(p.read_text() for p in sorted(desktop.glob('*.kt')))
        for field in ('TOKEN_OR_NOTE', 'ACCOUNT', 'ENTRY_PASSWORD', 'PASSWORD', 'PASSWORD_USERNAME', 'SSH_PUBLIC_KEY', 'SSH_PRIVATE_KEY', 'SSH_PASSWORD', 'EMAIL_INCOMING_PASSWORD', 'EMAIL_OUTGOING_PASSWORD'):
            self.assertIn('EntryEditor.CopyField.' + field + ' -> CopyFieldKind.' + field, host)
        self.assertIn('CopyFieldWording.of(DesktopStrings.locale).label(field.toCopyFieldKind())', host)
        self.assertNotIn('CopyFieldStrings().label(', host)
        self.assertIn('copier.copyPasswordChoice(copyRequest, index, lifetime::checkActive)', host)
        self.assertIn('performCopy(copyRequest, it)', host)
        self.assertIn('copier.dismiss(copyRequest)', host)
