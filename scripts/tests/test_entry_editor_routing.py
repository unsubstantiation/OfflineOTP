"""Common editor routing policy must not regress into independent native flag/category tables."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class EntryEditorRoutingTest(unittest.TestCase):
    def test_both_creation_hosts_use_common_category_defaults(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        block = android.split('fun openCreationForCategory(', 1)[1].split('fun openPasswordCreation()', 1)[0]
        self.assertIn('EntryEditorRouting.creation(category?.name.orEmpty())', block)
        # Adding is the form, never an import: the otpauth:// link lives in the tools menu only, so
        # the add action cannot duplicate a tools row.
        add_block = android.split('fun openAddEntry(', 1)[1].split('fun openCreationForCategory(', 1)[0]
        self.assertIn('): Boolean = openCreationForCategory(category)', add_block)
        self.assertNotIn('openQrImport()', add_block)
        self.assertNotIn('qrImportForAdd', android)
        self.assertIn('when (defaults.mode)', block)
        self.assertIn('Entry.OTPType.valueOf(defaults.kind)', block)
        self.assertNotIn('Category.PASSWORDS ->', block)
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        block = desktop.split('val addRequest = creation.pending', 1)[1].split('val editRequest = editing.pending', 1)[0]
        self.assertIn('EntryEditorRouting.creation(addRequest.initialCategory?.name.orEmpty())', block)
        self.assertIn('initialCreationMode = addMode', block)
        self.assertIn('ManualEntryInput(type = addInitialType)', block)
        self.assertNotIn('when (addRequest.initialCategory)', block)

    def test_apple_creation_projects_the_same_stable_category_identifier(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        # `case "add"` asks the shared routing for the defaults; `openCreator` projects them. OTP
        # categories open the QR-tool menu instead, so only non-OTP categories reach the creator.
        dispatch = host.split('case "add":', 1)[1].split('case "dismissToast":', 1)[0]
        self.assertIn('openCreator(EntryEditorRouting.shared.creation(category: category))', dispatch)
        self.assertIn('EntryEditorRouting.shared.isOtpCategory(category: category)', dispatch)
        self.assertIn('openSurface("addOtpMenu")', dispatch)
        self.assertNotIn('qrImportForAdd', dispatch)
        self.assertNotIn('surfaceAction("uriImport")', dispatch)
        self.assertNotIn('qrImportForAdd', host)
        block = host.split('private func openCreator(', 1)[1].split('private func openPasswordCreator(', 1)[0]
        self.assertIn('switch defaults.mode', block)
        self.assertIn('EntryKind(rawValue: defaults.kind) ?? .totp', block)
        self.assertNotIn('store.category ==', block)
        self.assertNotIn('func categoryKind()', host)

    def test_desktop_edit_flags_are_resolved_once_with_common_precedence(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        block = desktop.split('val editRequest = editing.pending', 1)[1].split('entryActions.pending?.let { actionRequest ->', 1)[0]
        self.assertEqual(3, block.count('EntryEditorRouting.edit('))
        self.assertEqual(1, block.count('kind = EntryEditorRouting.edit(editRequest.isEmail, editRequest.isPassword,'))
        self.assertIn('EntryEditPresentationContent(EntryEditPresentation(', block)
        for slot in ('connections', 'credentials', 'account', 'password', 'manual'):
            self.assertIn(slot + ' = {', block)
        for kind in ('EMAIL_CONNECTIONS', 'EMAIL_CREDENTIALS', 'EMAIL_ACCOUNT', 'PASSWORD', 'MANUAL'):
            self.assertNotIn('editKind == EntryEditKind.' + kind, block)
        for renderer in ('EmailSettingsDialog(', 'EmailPasswordDialog(', 'EmailEditDialog(', 'PasswordEntryDialog(', 'ManualEntryDialog('):
            self.assertNotIn(renderer, block)
        for effect in ('submitEmailSettings', 'submitEmailPasswords', 'submitEmailEdit', 'submitPassword', 'editing.submit('):
            self.assertIn(effect, block)
        self.assertIn('presenter.isRevealed(editRequest.entryId)', block)
        self.assertIn('lifetime::checkActive', block)

    def test_routing_contract_has_no_credential_engine_or_platform_dependency(self):
        policy = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/EntryEditorRouting.kt').read_text()
        for forbidden in ('import android', 'Database.Entry', 'VaultSession', 'secret:', 'password: String', 'Composable', 'remember('):
            self.assertNotIn(forbidden, policy)
        mode = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryCreationMode.kt').read_text()
        self.assertIn('enum class EntryCreationMode { MANUAL, PASSWORD, EMAIL }', mode)
        router = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEntryEditorDialog.kt').read_text()
        self.assertNotIn('enum class EntryCreationMode', router)
        self.assertIn('expectedEpoch != epoch', router)
