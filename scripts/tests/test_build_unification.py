"""Structural gates for consolidation; these do not claim native UI/runtime validation."""
from pathlib import Path
import json
import subprocess
import sys
import unittest
from host_sources import ios_settings_rows, read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
UI = ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui'

class BuildUnificationTest(unittest.TestCase):
    def test_generated_theme_bindings_are_fresh(self):
        result = subprocess.run([sys.executable, str(ROOT / 'scripts/generate-theme.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        catalog = json.loads((ROOT / 'shared/theme/forest.json').read_text())
        # forest_otp_amber is the one survivor of the hand-kept alias era: styles.xml consumes it
        # for colorOtp. The SpeedDial and About-Libraries aliases it sat beside are gone — their
        # screens went with them (ninth pass), and nothing generates them anymore.
        for name in ('forest_otp_amber',):
            self.assertIn(name, catalog['androidResources'])

    def test_password_form_is_shared_and_obsolete_forms_stay_removed(self):
        android = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt').read_text()
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('PasswordEntryDialog(', android)
        self.assertIn('EntryEditPresentationContent(EntryEditPresentation(', desktop)
        self.assertIn('passwordEntryPresentation(', desktop)
        for name in ('EmailEntryDialog.kt', 'PasswordEntryEditDialog.kt'):
            self.assertFalse((APP / 'Dialogs' / name).exists())
        adapter = (UI / 'vault/PasswordEntryDialog.kt').read_text()
        form = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordEntryDialog.kt').read_text()
        self.assertIn('BrowserPasswordCsv.MAX_FIELD_CHARS', adapter)
        self.assertIn('EntryEditorSurfaceContent(passwordEntryPresentation(', adapter)
        self.assertIn("SharedDialogFrame(", form)
        self.assertIn('if (revealPassword) strings.hidePassword else strings.showPassword', form)
        self.assertNotIn('rememberSaveable', form)

    def test_native_password_policy_and_shared_contract_are_wired(self):
        sheet = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = sheet.split('private func submitPasswordEntry()', 1)[1].split('private func submitEmailEdit()', 1)[0]
        for guard in ('entry?.compact() == openedFields && openedGeneration == store.generation',
                      'entry.map { store.isRevealed($0) } ?? false',
                      'controller.beginPasswordEntry(', 'authorized: active && foreground && store.isUnlocked'):
            self.assertIn(guard, submit)
        self.assertIn('SharedPasswordEntryAdapter.supportsCommonEdit', sheet)
        for source in ('desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/PasswordEditContractTest.kt',
                       'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/BrowserPasswordPolicyTest.kt'):
            self.assertIn('password-edit-contract.json', (ROOT / source).read_text())

    def test_import_forms_share_scrollable_body(self):
        foundation = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui'
        components = (foundation / 'vault/DialogComponents.kt').read_text()
        body = components[components.index('fun SharedDialogFrame'):]
        self.assertIn('heightIn(max = SurfaceRowMetrics.DIALOG_MAX_HEIGHT_DP.dp)', body)
        self.assertIn('verticalScroll(rememberScrollState())', body)
        # The standalone body wrapper had no caller once the frame owned the scroll.
        self.assertNotIn('fun ScrollableDialogBody', components)
        for path in (
            foundation / 'vault/EmailImportDialog.kt',
            foundation / 'vault/SharedPasswordImportDialog.kt',
            foundation / 'vault/UriImportDialog.kt',
            foundation / 'vault/PreferencesImportDialog.kt',
        ):
            form = path.read_text()
            # One frame owns the body, the status line and both actions for every import form.
            self.assertIn("SharedDialogFrame(", form)
            self.assertIn('content = {', form)
            self.assertIn('dismissLabel =', form)

    def test_restore_mode_labels_remain_explicit(self):
        mode = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/RestoreModeSelection.kt').read_text()
        # The labels are explicit — the selected one says so — and now come from the host-resolved value.
        self.assertIn('else strings.merge, enabled = !busy', mode)
        self.assertIn('else strings.replaceAllCurrent, enabled = !busy', mode)
        self.assertIn("strings.replaceSelected", mode)

    def test_auto_lock_custom_values_remain_visible_on_ios_and_desktop(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('autoLock', ios_settings_rows())
        self.assertIn('autoLockLabel = text.timeout(state.inactivitySeconds)',
                      (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text())
        self.assertNotIn('AutoLockOptions.', swift)
        self.assertIn('AutoLockSubmission.shared.submit(controller: controller,', swift)
        port = (ROOT / 'ios/App/Sources/SharedAutoLockPort.swift').read_text()
        self.assertIn('store.persistAutoLockSettings(', port)
        self.assertIn('store.activateAutoLockSettings()', port)
        form = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockDialog.kt').read_text()
        self.assertIn('(options + currentSeconds).distinct()', form)
        self.assertIn('strings.durationLabel(seconds)', form)
        self.assertIn("SharedDialogFrame(", form)
        for path in ('desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/AutoLockOptionsContractTest.kt',):
            self.assertIn('auto-lock-options.json', (ROOT / path).read_text())

    def test_android_sshboss_read_does_not_reimplement_desktop_dialog(self):
        main = read_main_activity()
        read = main[main.index('fun MainActivity.promptSshBossSecret('):main.index('fun MainActivity.finishSshBossImport(')]
        self.assertIn('view.showSshBossRead(', read)
        self.assertIn('view.ownsSshBossRead(request)', read)
        self.assertIn('dispose = { bytes.fill(0) }', read)
        self.assertNotIn('AlertDialog', read)
        self.assertNotIn('EditText', read)
        self.assertNotIn('sshBossImportPrompt', main)
        host = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt').read_text()
        self.assertIn('ImportSurfaceContent(ImportSurface.SshBoss(reading.key', host)
        self.assertIn('ImportSurfaceContent(ImportSurface.SshBoss(importing.key', host)
        form = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SshBossImportDialog.kt').read_text()
        self.assertIn('allowKeyFileSelection: Boolean = true', form)
        self.assertIn('val submitted = password; password = ""; onRead(submitted)', form)
        self.assertNotIn('rememberSaveable', form)

    def test_email_identity_bounds_creation_and_persisted_tag_filters_are_aligned(self):
        bounds = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt').read_text()
        self.assertIn('const val MAX_EMAIL_IDENTITIES: Int = 16', bounds)

        swift_host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        email_dialog = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailSettingsDialog.kt').read_text()
        # The add-identity affordance, whose words now come from the host-resolved value.
        self.assertIn('ForestTextAction(strings.addIdentity', email_dialog)
        self.assertIn('PasswordVisualTransformation()', email_dialog)
        self.assertIn('secretFormSubmit(input, PortableEmailSettingsDraft::withoutSecrets', email_dialog)
        self.assertIn('controller.beginEmailSettings(', swift_host)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        self.assertIn('!it.startsWith("addPass:")', controller)

        prefs_kt = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt').read_text()
        for key in ('ui_selected_tags', 'ui_untagged_selected'):
            # The iPhone kit no longer restates these; nothing in `ios/` read them. The shared
            # catalog no longer owns them either.
            self.assertNotIn(f'"{key}"', prefs_kt)
        self.assertIn('"ui_minimize_on_copy"', prefs_kt)
