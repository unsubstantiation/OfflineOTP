from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class FirstRunBackupRestoreTest(unittest.TestCase):
    def test_android_final_setup_offers_create_or_restore_without_auto_creating(self):
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        # The last step is the shared completion screen; its two actions are the only way a vault is
        # created, so reaching the step can never provision one.
        # The flow is shared: the completion step is the foundation's, and Android only translates
        # it and mounts it. The activity's two callbacks are still the only way a vault is created.
        wizard = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        completion = wizard.split("SharedSetupSteps.COMPLETION ->", 1)[1].split("else ->", 1)[0]
        self.assertIn("SharedSetupCompletionScreen(", completion)
        self.assertIn("state.pressCreate()", completion)
        self.assertIn("state.pressRestore()", completion)
        host = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/"
                        "ComposeDialogViews.kt").read_text()
        self.assertIn("SharedSetupWizardScreen(state, strings, chrome,", host)
        self.assertIn("fun submitRestore() { if (state.pressRestore()) onRestore() }", host)
        strings = (ROOT / "app/src/main/res/values/strings_intro.xml").read_text()
        self.assertIn('name="intro_slide4_create_vault"', strings)
        self.assertIn('name="intro_slide4_restore_backup"', strings)
        self.assertIn("onRestore = { chooseFirstRunBackup() }", activity)
        self.assertIn("onCreateVault = { password ->", activity)
        self.assertIn("internal fun createInitialVaultFromSetup(", activity)
        self.assertFalse((ROOT / "app/src/main/res/layout/component_intro_finished.xml").exists(),
                         "the native completion slide must stay retired")

    def test_android_restores_entries_in_same_initial_vault_transaction_and_keeps_auth_choice(self):
        task = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/FirstRunBackupRestoreTask.kt").read_text()
        # One shared reader for every host; the Android task does not decrypt on its own.
        self.assertIn("shared.open(secret, data, format ?: \"auto\")", task)
        self.assertNotIn("EncryptedBackupCodec", task)
        self.assertIn("DatabaseHelper.stringToEntries(document)", task)
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        # The hint moved into the resources so it is translated; the sentence is unchanged.
        self.assertIn("decodeDescription = getString(R.string.compose_backup_intro_password_hint)", activity)
        strings = (ROOT / "app/src/main/res/values/strings_compose.xml").read_text()
        self.assertIn("Your selected Android vault authentication remains unchanged", strings)
        self.assertIn("FinishIntroTask(this, encryptionType, authMethod, password, androidSyncEnabled, initialEntries)", activity)
        finish = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/FinishIntroTask.kt").read_text()
        self.assertIn("changeVaultEncryptionWithContainer", finish)
        self.assertIn("credentials?.containerHeader()", finish)
        self.assertIn("encryptionType != Constants.EncryptionType.PASSWORD", finish)
        db = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt").read_text()
        self.assertIn("if (initialize) entriesToString(initialEntries ?: ArrayList()) else null", db)
        self.assertIn("persistence.changeKeyWithJournal(", db)
        self.assertIn("initialEntries", db)

    def test_restore_dialog_is_shared_for_desktop_and_ios(self):
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreDialog.kt").read_text()
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BackupDialogStrings.kt").read_text()
        self.assertIn('val newVaultPasswordField: String = "New vault password"', wording)
        self.assertIn("no merge choice is needed", wording)
        self.assertIn("Text(strings.newVaultPasswordField)", dialog)
        self.assertIn("NewVaultRestoreDialog(", (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt").read_text())
        self.assertIn("NewVaultRestoreDialog(", (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreViewController.kt").read_text())

    def test_first_run_submit_uses_common_controller_and_one_use_capability(self):
        bridge = (ROOT / 'ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreViewController.kt').read_text()
        self.assertIn('PortableNewVaultRestoreController()', bridge)
        self.assertIn('controller.submit(actions,', bridge)
        self.assertIn('busy = controller.busy', bridge)
        self.assertIn('actions.dismiss(completion.message)', bridge)
        self.assertNotIn('actions.restore(', bridge)
        self.assertNotIn('actions.restoreSelected(', bridge)
        host = (ROOT / 'ios/App/Sources/ComposeUnlockHost.swift').read_text().split('final class RestoreCoordinator:', 1)[1]
        for marker in ('func execute(request: PortableNewVaultRestoreRequest)', 'request.takeCredentials()',
                       'Int64(store.generation) == request.generation', 'format: request.format',
                       'data = Data()', 'store.reportFirstRunRestoreResult(message)', 'UIScene.didEnterBackgroundNotification',
                       'UIApplication.shared.applicationState != .background'):
            self.assertIn(marker, host)
        self.assertNotIn('func restoreSelected(', host)
        self.assertNotIn('func restore(backupPassword:', host)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        restore = store.split('public func restoreNewVault(', 1)[1].split('private func create(', 1)[0]
        self.assertIn('PortableNewVaultRestoreInput.shared.validationError(', restore)
        self.assertNotIn('newPassword.count', restore)
        self.assertIn('hasVault = vault.isInitialized', restore)
        self.assertIn('PortableNewVaultRestoreInput.shared.recoveryMessage()', restore)

    def test_the_password_prompt_does_not_gate_the_restore_on_a_vault_session(self):
        """The wizard has no session, so a session generation cannot be its lifetime check.

        Choosing a file backgrounds the process, and `relock-on-background` advances the vault
        generation while the picker is open. Gating "Open backup" on `VaultSession.isCurrent` threw
        away the password the user had just typed, and the press did nothing at all.
        """
        intro = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/IntroScreenActivity.kt").read_text()
        prompt = intro.split("private fun promptFirstRunBackupPassword", 1)[1].split("firstRunPasswordDialog = view", 1)[0]
        self.assertNotIn("VaultSession.isCurrent", prompt)
        self.assertIn("firstRunPasswordDialog === view && !isFinishing() && !isDestroyed()", prompt)
        # Both callbacks dispatch: the plain one and the format-selected one.
        self.assertEqual(2, prompt.count("readFirstRunBackup("))
        # The key handoff must use the generation setup actually committed under.
        result = intro.split("private fun handleTaskResult", 1)[1].split("internal fun finishSetup", 1)[0]
        self.assertIn("setupGeneration = result.generation", result)

    def test_the_restore_dialogs_offer_only_a_source_and_never_an_encoding(self):
        """andOTP's unencrypted and pre-0.6.3 encodings have no route, so they are not options."""
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                          "EncryptedRestoreDialog.kt").read_text()
        picker = dialog.split("fun FullBackupFormatSelection(", 1)[1]
        for retired in ("\"plain\"", "\"pre063\"", "encodingPlain", "encodingPre063",
                        "plainWarning", "pre063Warning", "andOtpEncodingTitle", "ENCRYPTED_ANDOTP"):
            self.assertNotIn(retired, picker)
            self.assertNotIn(retired, dialog)
        first_run = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/"
                             "NewVaultRestoreDialog.kt").read_text()
        for retired in ('"plain"', '"pre063"', "variant"):
            self.assertNotIn(retired, first_run)
        wording = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                           "BackupDialogStrings.kt").read_text()
        for gone in ("encodingPlain", "encodingPre063", "plainWarning", "pre063Warning"):
            self.assertNotIn(gone, wording)


if __name__ == "__main__":
    unittest.main()
