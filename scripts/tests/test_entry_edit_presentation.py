"""Request selection belongs to common code; native factories only convert values/effects."""
from pathlib import Path
import unittest
import re

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
JVM = ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class EntryEditPresentationTest(unittest.TestCase):
    def test_common_owner_has_exhaustive_lazy_typed_projections_not_render_slots(self):
        owner = (COMMON / 'EntryEditPresentation.kt').read_text()
        for kind, slot, surface in (
            ('MANUAL', 'manual', 'EntryEditorSurface.Manual'),
            ('PASSWORD', 'password', 'EntryEditorSurface.Password'),
            ('EMAIL_ACCOUNT', 'account', 'EmailEditorSurface.Account'),
            ('EMAIL_CONNECTIONS', 'connections', 'EmailEditorSurface.Connections'),
            ('EMAIL_CREDENTIALS', 'credentials', 'EmailEditorSurface.Credentials'),
        ):
            self.assertIn(slot + ': () -> ' + surface + '?', owner)
            self.assertIn('EntryEditKind.' + kind + ' -> ' + slot + '()?.let', owner)
        self.assertIn('EntryEditorSurfaceContent(request.surface)', owner)
        self.assertIn('EmailEditorSurfaceContent(request.surface)', owner)
        self.assertIn('null -> Unit', owner)
        self.assertNotIn('@Composable () ->', owner)
        for forbidden in ('remember(', 'rememberSaveable', 'Database.Entry', 'DesktopEntryEditing',
                          'import android.', 'data class ', 'VaultSession'):
            self.assertNotIn(forbidden, owner)

    def test_adapters_and_desktop_reuse_the_exact_same_pure_projection(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        block = desktop.split('val editRequest = editing.pending', 1)[1].split('entryActions.pending?.let { actionRequest ->', 1)[0]
        self.assertNotIn('remember(editRequest)', block)
        for form, factory, surface, renderer in (
            ('EmailSettingsDialog', 'emailSettingsPresentation', 'EmailEditorSurface.Connections', 'EmailEditorSurfaceContent'),
            ('EmailPasswordDialog', 'emailPasswordPresentation', 'EmailEditorSurface.Credentials', 'EmailEditorSurfaceContent'),
            ('EmailEditDialog', 'emailEditPresentation', 'EmailEditorSurface.Account', 'EmailEditorSurfaceContent'),
            ('PasswordEntryDialog', 'passwordEntryPresentation', 'EntryEditorSurface.Password', 'EntryEditorSurfaceContent'),
        ):
            adapter = (JVM / (form + '.kt')).read_text()
            if form == 'EmailEditDialog':
                host = (JVM / 'VaultView.kt').read_text()
                self.assertIn('EntryEditPresentationContent(EntryEditPresentation(', host)
                self.assertIn(factory + '(', host)
                self.assertNotIn('@Composable', adapter)
            else:
                self.assertIn(renderer + '(' + factory + '(', adapter)
            self.assertIn('return ' + surface + '(', adapter)
            self.assertIn(factory + '(', block)
            projection = adapter.split('fun ' + factory + '(', 1)[1]
            for forbidden in ('@Composable', 'remember(', 'SurfaceContent(', 'SharedDialogFrame(', 'VaultSession'):
                self.assertNotIn(forbidden, projection)
        manual = (JVM / 'ManualEntryDialog.kt').read_text()
        self.assertIn('fun manualEditPresentation(', manual)
        self.assertIn('initial = initial.toPortable(), editing = true', manual)
        self.assertIn('manualEditPresentation(', block)

    def test_current_native_request_and_effect_authority_are_preserved(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        block = desktop.split('val editRequest = editing.pending', 1)[1].split('entryActions.pending?.let { actionRequest ->', 1)[0]
        for getter in ('initialEmailSettings', 'initialEmailPasswords', 'initialEmailEdit', 'initialPasswordInput', 'initialInput'):
            self.assertIn('editing.' + getter + '(editRequest)', block)
        self.assertEqual(5, len(re.findall(r'else null\n\s*}', block)))
        self.assertIn('presenter.isRevealed(editRequest.entryId)', block)
        self.assertIn('lifetime::checkActive', block)
        self.assertIn('entryActions.pending?.let { entryActions.dismiss(it) }', block)
        self.assertIn('DesktopSavePicker.archiveExport(window)', block)
        credentials = (JVM / 'EmailPasswordDialog.kt').read_text()
        self.assertIn('val input = initial.withoutSecrets()', credentials)
        connections = (JVM / 'EmailSettingsDialog.kt').read_text()
        self.assertIn('password = ""', connections)
