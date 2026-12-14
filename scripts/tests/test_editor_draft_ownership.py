"""Editor seeding/masking and settings-preview ownership; source checks are not build evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
DOMAIN = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'


class EditorDraftOwnershipTest(unittest.TestCase):
    def test_apple_projects_native_values_into_common_editor_seeds(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        editor = host.split('private func openEntryEdit(', 1)[1].split('private func surfaceState(', 1)[0]
        self.assertIn('EntryEditorRouting.shared.edit(', editor)
        for marker in ('emailEdit(initial:', 'emailPasswords(identityCount:', 'emailSettings(initial:',
                       'passwordSnapshot(metadata:', 'passwordCreate()', 'emailCreate()', 'manual(kind:'):
            self.assertIn('EditorDraftSeeds.shared.' + marker, editor)
        for retired in ('let coreNames:', 'let pwNames:', 'for (idIdx, fields)', 'draft["inPort"] = "993"',
                        'draft["digits"] = entry.map'):
            self.assertNotIn(retired, editor)
        self.assertNotIn('openEmailEditor(index:', host)
        manual = editor.split('private func openEditor(', 1)[1]
        self.assertIn('openedGeneration = entry == nil ? nil : store.generation', manual)

    def test_android_editor_replacement_and_retention_use_common_navigation(self):
        host = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        self.assertIn('private val editorNavigation = VaultModalNavigation(', host)
        helper = host.split('private fun navigateFromEditor(', 1)[1].split('fun attachComposeEditor(', 1)[0]
        self.assertIn('editorNavigation.fromEditor(kind, action, isCurrent =', helper)
        self.assertIn('composeEditTarget === target', helper)
        self.assertIn('target.resolve(entries, VaultSession.generation())', helper)
        self.assertIn('VaultSession.getKey() === encryptionKey', helper)
        for marker in ('EntryEditKind.MANUAL, EntryEditorAction.QR',
                       'EntryEditKind.MANUAL, EntryEditorAction.DETAILS',
                       'EntryEditKind.MANUAL, EntryEditorAction.SHARE_KEYSTROKES',
                       'EntryEditKind.PASSWORD, EntryEditorAction.DETAILS',
                       'EntryEditKind.PASSWORD, EntryEditorAction.EXPORT_ARCHIVE',
                       'EntryEditKind.EMAIL_ACCOUNT, EntryEditorAction.DETAILS'):
            self.assertIn('navigateFromEditor(target, ' + marker, host)
        deletion = host.split('private fun deleteFromComposeEditor(', 1)[1].split('private fun openManualEntryDetailsDialog(', 1)[0]
        self.assertIn('navigateFromEditor(', deletion)
        self.assertIn('EntryEditorAction.DELETE', deletion)
        self.assertNotIn('view.clearEntryEditor()', deletion)

    def test_password_masking_and_blank_alias_retention_use_one_policy(self):
        model = (ROOT / 'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryInput.kt').read_text()
        codec = (DOMAIN / 'PasswordEntryCodec.kt').read_text()
        seeds = (PORTABLE / 'EditorDraftSeeds.kt').read_text()
        surfaces = (PORTABLE / 'VaultOperationSurfaces.kt').read_text()
        for source in (model, codec, seeds, surfaces):
            self.assertIn('PasswordEditFieldPolicy.secret(', source)
        self.assertIn('PasswordEditFieldPolicy.secret(norm) && typed.isEmpty()', model)
        self.assertIn('PasswordEditFieldPolicy.secret(names[i]) && typed.isEmpty()', codec)
        self.assertNotIn('PASSWORD_COLUMN_NAMES', model)
        self.assertIn('PortableEmailAccountDraft()', seeds)
        self.assertIn('PortableEntryDraft(kind = kind)', seeds)
        self.assertIn('initial.withoutSecrets()', seeds)

    def test_settings_sync_and_detached_readers_share_admission(self):
        common = (PORTABLE / 'PreferencesImportFlow.kt').read_text()
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopPreferencesImport.kt').read_text()
        for source in (common, desktop):
            self.assertIn('PreferencesImportAdmission(', source)
        for marker in ('admission.beginRead(', 'admission.decoded(', 'admission.beginApply(', 'admission.complete(', 'admission.close()'):
            self.assertIn(marker, common)
        self.assertIn('finally { applying.fill(0) }', common)
        for marker in ('request.flow.beginRead(', 'request.flow.decoded(', 'request.flow.beginApply(', 'request.flow.complete('):
            self.assertIn(marker, desktop)
        self.assertNotIn('request.busy =', desktop)
        self.assertNotIn('request.failed =', desktop)
        confirmation = desktop.split('fun confirm(', 1)[1]
        self.assertLess(confirmation.index('request.flow.beginApply('), confirmation.index('apply(plan)'))
        self.assertLess(confirmation.index('request.flow.complete('), confirmation.index('refresh(plan)'))


if __name__ == '__main__':
    unittest.main()
