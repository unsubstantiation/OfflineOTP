"""Entry editor selection belongs to common code; JVM adapters only convert values/effects."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
JVM = ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class EntryEditorOwnershipTest(unittest.TestCase):
    def test_adapter_has_no_mode_state_or_leaf_selection(self):
        adapter = (JVM / 'ManualEntryDialog.kt').read_text()
        self.assertIn('SharedEntryEditorDialog(', adapter)
        self.assertIn('initial = initial.toPortable()', adapter)
        for forbidden in ('mutableStateOf', 'remember(', 'switchMode', 'enum class EntryCreationMode',
                          'SharedManualEntryDialog(', 'EmailEntryDialog(', 'PasswordEntryDialog('):
            self.assertNotIn(forbidden, adapter)
        self.assertIn('onModeChanged = onModeChanged', adapter)
        self.assertNotIn('onManageTags', adapter)
        self.assertIn('onDelete = onDelete', adapter)

    def test_common_owner_selects_all_three_forms_and_picker(self):
        owner = (COMMON / 'EntryEditorSurface.kt').read_text()
        router = (COMMON / 'SharedEntryEditorDialog.kt').read_text()
        for kind, call in (('Manual', 'SharedManualEntryDialog('), ('Password', 'SharedPasswordEntryDialog('),
                           ('Email', 'SharedEmailAccountDialog(')):
            self.assertIn(call, owner)
            self.assertIn('EntryEditorSurfaceContent(EntryEditorSurface.' + kind + '(', router)
        self.assertIn('SharedThumbnailPickerContent(', owner)
        self.assertIn('strings = surface.pickerStrings', owner)
        self.assertNotIn('onManageTags', owner)
        # The editor has no URI-import switch: the tools menu is the only import path.
        self.assertNotIn('onSwitchToUriImport', owner)
        self.assertIn('onSwitchToPassword = if (surface.switchesEnabled) surface.onSwitchToPassword else null', owner)
        for platform in ('import android.', 'import java.', 'import com.fairuniversal.offlineotp.Utilities.'):
            self.assertNotIn(platform, owner)
        self.assertNotIn('rememberSaveable', owner)

    def test_route_epochs_reject_callbacks_from_removed_forms(self):
        owner = (COMMON / 'SharedEntryEditorDialog.kt').read_text()
        self.assertIn('expectedEpoch != epoch', owner)
        self.assertIn('EntryCreationNavigation(initialCreationMode, editing, onPasswordSubmit != null, onEmailSubmit != null)', owner)
        self.assertIn('if (navigation.switchTo(next, switchEpoch)) onModeChanged?.invoke()', owner)
        self.assertEqual(3, owner.count('inputKey = inputKey to switchEpoch'))

    def test_direct_and_routed_forms_use_identical_value_conversions(self):
        router = (JVM / 'ManualEntryDialog.kt').read_text()
        for name in ('EmailEntryDialog.kt', 'PasswordEntryDialog.kt'):
            adapter = (JVM / name).read_text()
            self.assertIn('onSubmit(draft.toEntryInput())', adapter)
            self.assertIn('.toEntryInput())', router)
            self.assertIn('internal fun Portable', adapter)

    def test_portable_routes_and_jvm_adapters_enter_the_same_family_dispatcher(self):
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        for kind in ('Manual', 'Password', 'Email'):
            self.assertIn('EntryEditorSurfaceContent(EntryEditorSurface.' + kind + '(', portable)
        for name, kind in (('EmailEntryDialog.kt', 'Email'), ('PasswordEntryDialog.kt', 'Password')):
            source = (JVM / name).read_text()
            if kind == 'Password':
                self.assertIn('EntryEditorSurfaceContent(passwordEntryPresentation(', source)
                self.assertIn('return EntryEditorSurface.Password(', source)
            else:
                self.assertIn('EntryEditorSurfaceContent(EntryEditorSurface.' + kind + '(', source)
        # No title is an editor-mode identifier, including translated/customized email titles.
        self.assertNotIn('dialog.title != strings.editEmailAccount', portable)
        self.assertIn('editing = rowValue(VaultOperationSurfaces.editingKey) == "true"', portable)
        self.assertNotIn('rowValue(VaultOperationSurfaces.editingKey) != "true"', portable)

    def test_entry_leaf_calls_have_one_common_owner(self):
        names = ('SharedManualEntryDialog', 'SharedPasswordEntryDialog', 'SharedEmailAccountDialog')
        allowed = {'EntryEditorSurface.kt', *(name + '.kt' for name in names)}
        for directory in (ROOT / 'ui-foundation/src',):
            for source in directory.rglob('*.kt'):
                if source.name in allowed or 'commonTest' in source.parts:
                    continue
                for name in names:
                    self.assertNotIn(name + '(', source.read_text(), str(source))
