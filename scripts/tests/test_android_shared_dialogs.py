"""Guard the Android dialogs that use the shared Compose forms across :ui-foundation and :ui.

Entry action dialogs (delete, mOTP PIN, HOTP counter, thumbnail picker), entry detail/copy/tag
prompts (SSH field copy, FairEmail connection details, password details, tag picker), and
MainActivity prompts (automatic-time warning, password import mode chooser, FairEmail encrypted
backup password prompt, and biometric enrollment) share Compose forms rather than duplicating
native AlertDialog/EditText builders. Android retains session checks, keychain/SAF adapters, and
lock-time host dismissal.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
HOST = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
SETTINGS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
ACTIONS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/EntryActionDialogs.kt"
CONTROLLER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
MAIN = read_main_activity()
UI_GRADLE = ROOT / "ui-foundation/build.gradle"


def function_body(text: str, signature: str, closing: str) -> str:
    start = text.index(signature)
    end = text.index(closing, start)
    return text[start:end]


class AndroidSharedDialogTest(unittest.TestCase):
    def test_android_hosts_render_the_shared_forms(self):
        host = HOST.read_text(encoding="utf-8")
        for form in (
            "SettingsSurfaceContent(SettingsSurface.Biometric(",
            "ConfirmationSurfaceContent(ConfirmationSurface.Message(",
            "EntryActionSurfaceContent(EntryActionSurface.Pin(",
            "EntryActionSurfaceContent(EntryActionSurface.Number(",
            "ThumbnailPickerDialog(",
            "ConfirmationSurfaceContent(ConfirmationSurface.Hideable(",
            "ActionChooserSurfaceContent(ActionChooserSurface(",
            "EmailDetailsDialog(",
            "EntryActionSurfaceContent(EntryActionSurface.Details(",
            "ImportSurfaceContent(ImportSurface.Email(",
            "PasswordImportDialog(",
            "TransferSurface.Password(",
            "TransferSurface.Archive(",
            # The preferences-import form is mounted by the flow host, which renders the same
            # surface through PreferencesImportFlowContent (chunk C7 removed the direct wrapper).
            "PreferencesImportFlowContent(flow, detail, strings, onApplied, onDismiss)",
        ):
            self.assertIn(form, host)
        imports = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ImportSurface.kt").read_text()
        self.assertIn("EmailImportDialog(", imports)
        self.assertIn("PreferencesImportDialog(", imports)
        self.assertIn("ForestTheme {", host)
        self.assertIn("ViewCompositionStrategy.DisposeOnDetachedFromWindow", host)
        self.assertIn("fun show()", host)
        self.assertIn("fun dismiss()", host)
        self.assertIn("activity.getWindow().decorView", host)
        self.assertIn("attachedTo?.removeView(this)", host)
        # A Material 3 AlertDialog opens its own window; a second Android Dialog would nest windows.
        self.assertNotIn("android.app.Dialog", host)
        self.assertNotIn("android.app.AlertDialog", host)
        form = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BiometricEnableDialog.kt").read_text()
        self.assertNotIn("rememberSaveable", form)
        self.assertIn("password = \"\"", form)

    def test_biometric_enrollment_follows_verified_password_and_uses_native_keychain(self):
        auth = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        body = auth.split("override fun onTaskResult", 1)[1].split("private fun showTerminalFailure", 1)[0]
        self.assertLess(body.index("AuthenticationOutcome.Rejected"), body.index("passwordEnrollment.start("))
        self.assertIn("VaultSession.isCurrent(verified.generation)", body)
        self.assertIn("verified.key.takeBytes()", body)
        self.assertIn("verified.close()", body)
        enrollment = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordBiometricEnrollment.kt").read_text()
        self.assertIn("BiometricKeyStore.save(host, bytes, permitted, result)", enrollment)
        self.assertIn("owned.fill(0)", enrollment)
        self.assertNotIn("plainPassword", enrollment)

    def test_delete_confirmation_is_the_shared_compose_form(self):
        actions = ACTIONS.read_text(encoding="utf-8")
        body = function_body(actions, "fun delete(", "\n    }\n")
        self.assertIn("DeleteConfirmationComposeView(", body)
        self.assertIn("view.show()", body)
        self.assertIn("confirm.run()", body)
        self.assertIn("pending.host?.dismiss()", body)
        self.assertNotIn("AlertDialog.Builder", body)

    def test_all_entry_action_dialogs_use_shared_compose_hosts(self):
        actions = ACTIONS.read_text(encoding="utf-8")
        for view_cls in (
            "CounterEntryComposeView(",
            "PinEntryComposeView(",
            "DeleteConfirmationComposeView(",
            "ThumbnailPickerComposeView(",
        ):
            self.assertIn(view_cls, actions)
        self.assertNotIn("AlertDialog.Builder", actions)
        self.assertNotIn("android.widget.EditText", actions)

    def test_vault_controller_and_main_activity_route_prompts_to_shared_compose_hosts(self):
        controller = CONTROLLER.read_text(encoding="utf-8")
        for view_cls in (
            "EntryCopyComposeView(",
            "EmailDetailsComposeView(",
            "EntryDetailsComposeView(",
            "QrCodeComposeView(",
        ):
            self.assertIn(view_cls, controller)
        self.assertNotIn("activeTagsDialog", controller)
        self.assertIn("activeQrDialog?.dismiss()", controller)
        self.assertNotIn("AlertDialog.Builder", controller)
        self.assertNotIn("ManualEntryDialog.show(", controller)
        self.assertNotIn("Dialogs.TagsDialog", controller)
        self.assertNotIn("TagsDialog.show(", controller)

        main = MAIN
        for view_cls in (
            "HideableNoticeComposeView(",
            "EmailImportPasswordComposeView(",
            "PasswordImportComposeView(",
            "PasswordExportComposeView(",
            "ArchiveExportComposeView(",
            "CredentialExportSelectionComposeView(",
            "DeleteConfirmationComposeView(",
            "EntryDetailsComposeView(",
            "UriImportComposeView(",
        ):
            self.assertIn(view_cls, main)
        for dismiss in (
            "passwordImportPrompt?.dismiss()",
            "thunderbirdImportPrompt?.dismiss()",
            "autoTimePrompt?.dismiss()",
            "emailExportSelectionDialog?.dismiss()",
            "thunderbirdExportSelectionDialog?.dismiss()",
            "passwordExportPrompt?.dismiss()",
            "uriImportPrompt?.dismiss()",
        ):
            self.assertIn(dismiss, main)
        self.assertIn("internal var activeImportDialog: ComposeDialogHost? = null", main)
        self.assertNotIn("com.fairuniversal.offlineotp.Dialogs.", main)

        settings = SETTINGS.read_text(encoding="utf-8")
        self.assertIn("PreferencesExportComposeView(", settings)
        self.assertIn("EntryDetailsComposeView(", settings)
        self.assertIn("PreferencesImportFlowComposeView(", settings)
        self.assertIn("StorageLocationComposeView(", settings)
        self.assertIn("dismissSettingsPrompts()", settings)
        self.assertNotIn("UIHelper.showGenericDialog", settings)

        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt").read_text(encoding="utf-8")
        self.assertIn("private var activePasswordDialog: ComposeDialogHost? = null", backup)
        self.assertIn("EncryptedRestorePasswordComposeView(", backup)
        self.assertIn("EncryptedExportComposeView(", backup)
        self.assertNotIn("PasswordEntryDialog", backup)
        self.assertNotIn("AlertDialog", backup)

        views = HOST.read_text(encoding="utf-8")
        self.assertIn("class MultiChoiceSelectionComposeView(", views)
        self.assertIn("class QrCodeComposeView(", views)
        self.assertIn("class EncryptedRestorePasswordComposeView(", views)
        self.assertIn("class EncryptedExportComposeView(", views)
        self.assertIn("class UriImportComposeView(", views)
        self.assertIn("class PasswordImportComposeView(", views)
        self.assertIn("class PasswordExportComposeView(", views)
        self.assertIn("class ArchiveExportComposeView(", views)
        self.assertIn("class HardwareCopyComposeView(", views)
        self.assertIn("class StorageLocationComposeView(", views)
        self.assertIn("class BusyProgressComposeView(", views)
        self.assertIn("class HardwareConsentComposeView(", views)
        self.assertIn("class CardDisplayComposeView(", views)
        self.assertIn("class AutoLockComposeView(", views)
        self.assertIn("fun setOnDismissListener(", views)
        # Two wrappers had no mount point anywhere (chunk C7 census): the checkbox-option
        # confirmation has no producer on any host, and the direct preferences-import wrapper was
        # superseded by PreferencesImportFlowComposeView, which mounts the same surface.
        self.assertNotIn("class CheckboxConfirmationComposeView(", views)
        self.assertNotIn("class PreferencesImportComposeView(", views)

        main_activity = read_main_activity()
        self.assertIn("CardDisplayComposeView(", main_activity)
        self.assertIn("AutoLockComposeView(", main_activity)
        self.assertIn("openSearchFieldsDialog()", main_activity)
        self.assertIn("cardDisplayPrompt?.dismiss()", main_activity)
        self.assertIn("searchFieldsPrompt?.dismiss()", main_activity)
        self.assertIn("autoLockPrompt?.dismiss()", main_activity)

        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text(encoding="utf-8")
        self.assertIn("EncryptedRestorePasswordComposeView(", intro)
        self.assertIn("firstRunPasswordDialog?.dismiss()", intro)
        self.assertNotIn("AlertDialog", intro)

        hardware = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text(encoding="utf-8")
        self.assertIn("HardwareCopyComposeView(", hardware)
        self.assertIn("HardwareConsentComposeView(", hardware)
        self.assertIn("HardwareConsentKind.ADVANCE_COUNTER", hardware)
        self.assertIn("HardwareConsentKind.ENROLL_UNLOCK", hardware)
        self.assertIn("HardwareConsentKind.REMOVE_UNLOCK", hardware)
        self.assertIn("BusyProgressComposeView(", hardware)
        self.assertIn("dismissComposeDialog()", hardware)
        self.assertNotIn("AlertDialog", hardware)

        settings = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text(encoding="utf-8")
        self.assertIn("SecurityTaskProgressComposeView(", settings)
        self.assertNotIn("AlertDialog", settings)

        hardware_unlock = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareUnlockActivity.kt").read_text(encoding="utf-8")
        self.assertIn("BusyProgressComposeView(", hardware_unlock)
        self.assertNotIn("AlertDialog", hardware_unlock)

    def test_shared_ui_module_comment_matches_the_current_platform_boundary(self):
        gradle = UI_GRADLE.read_text(encoding="utf-8")
        self.assertNotRegex(gradle, re.compile(r"iOS currently uses SwiftUI", re.IGNORECASE))
        self.assertIn("All production rendering lives in this module", gradle)


if __name__ == "__main__":
    unittest.main()
