"""All generic confirmation and choice forms have a common request/assembly owner."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
FORMS = {'Message': 'EntryConfirmationDialog', 'Option': 'CheckboxConfirmationDialog',
         'Hideable': 'HideableDialog', 'MultiChoice': 'MultiChoiceSelectionDialog',
         'SingleChoice': 'SingleChoiceSelectionDialog'}


class ConfirmationOwnershipTest(unittest.TestCase):
    def test_only_owner_calls_the_five_leaf_forms(self):
        owner = (COMMON / 'ConfirmationSurface.kt').read_text()
        allowed = {'ConfirmationSurface.kt', 'EntryConfirmationDialog.kt', 'HideableDialog.kt',
                   'MultiChoiceSelectionDialog.kt'}
        for directory in ('ui-foundation/src', 'desktop-compose/src'):
            for source in (ROOT / directory).rglob('*.kt'):
                if source.name in allowed or any(part.endswith('Test') for part in source.parts):
                    continue
                for leaf in FORMS.values():
                    self.assertNotIn(leaf + '(', source.read_text(), str(source))
        for leaf in FORMS.values():
            self.assertEqual(1, owner.count(leaf + '('))

    def test_android_and_portable_enter_common_requests(self):
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        # The Option variant has no producer on any host (chunk C7 census): its only Android entry
        # was an unmounted wrapper, deleted with the census. The variant stays in the shared API
        # for a future flow that needs a checkbox confirmation.
        self.assertNotIn('ConfirmationSurfaceContent(ConfirmationSurface.Option(', android)
        for kind in FORMS:
            if kind == 'Option':
                continue
            self.assertIn('ConfirmationSurfaceContent(ConfirmationSurface.' + kind + '(', android)
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        # The one hideable surface this file used to route — the token-usage notice — was deleted
        # with the sort menu that raised it, so it has nothing left to enter.
        # The search-field checklist reaches the same MultiChoice form through its one common
        # renderer; portable names the renderer, and the renderer names the confirmation request.
        self.assertIn('"searchIncludes" -> PreferenceChecklistSurfaceContent(', portable)
        self.assertIn('ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(',
                      (COMMON / 'SharedSearchFieldsFlow.kt').read_text())
        for adapter in ('ImportResultNotice.kt', 'PlaintextExportNotice.kt', 'ImportSurface.kt', 'SharedVaultEntryDialog.kt'):
            self.assertIn('ConfirmationSurfaceContent(ConfirmationSurface.Message(', (COMMON / adapter).read_text())

    def test_common_policy_admits_only_nonbusy_inbounds_enabled_selections(self):
        owner = (COMMON / 'ConfirmationSurface.kt').read_text()
        self.assertIn('fun confirm() { if (!busy) onConfirm() }', owner)
        self.assertIn('selection.any { it !in items.indices }', owner)
        self.assertIn('!allowEmpty && selection.isEmpty()', owner)
        self.assertIn('index !in enabledIndices', owner)
        self.assertEqual(3, owner.count('onConfirm = surface::confirm'))
        for forbidden in ('data class ', 'rememberSaveable', 'import android.', 'import java.'):
            self.assertNotIn(forbidden, owner)

    def test_desktop_hardware_maps_phases_without_assembling_messages(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for request in ('Removal', 'CopyWorkflow', 'EnrollmentWorkflow'):
            self.assertIn('HardwareSurfaceContent(HardwareSurface.' + request + '(', desktop)
        self.assertNotIn('message = when (request.status)', desktop)
        self.assertNotIn('result = when (owner.status) {\n                            DesktopHardwareEnrollment.Status', desktop)
        self.assertIn('hardwareRemoval.confirm(request, lifetime::checkActive)', desktop)
        self.assertIn('hardwareCopy.submit(request, pin, lifetime::checkActive)', desktop)
        self.assertIn('hardwareCopy.dismiss(request)?.let { warning ->', desktop)
        owner = (COMMON / 'HardwareSurface.kt').read_text()
        self.assertIn('else pin.fill(\'\\u0000\')', owner)
        self.assertIn('phase == HardwareCopyPhase.CONFIRM && selected in labels.indices', owner)
