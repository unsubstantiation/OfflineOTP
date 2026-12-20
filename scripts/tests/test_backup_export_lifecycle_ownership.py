"""Structural ownership guards; not a substitute for native compilation or lifecycle tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


class BackupExportLifecycleOwnershipTest(unittest.TestCase):
    def test_android_password_copy_executes_shared_route_and_retains_chooser_revalidation(self):
        host = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        block = host.split('private fun copyPasswordValue(', 1)[1].split('private fun showFieldChooserDialog(', 1)[0]
        self.assertIn('PasswordCopyPresentation.route(choices.size', block)
        self.assertIn('choices.all { it.second == first.second }', block)
        self.assertIn('PasswordCopyRoute.COPY_FIRST', block)
        self.assertIn('PasswordCopyRoute.CHOOSE', block)
        self.assertIn('withTarget(target', block)
        self.assertIn('currentChoices.map { it.first } != labels', block)

    def test_desktop_adapts_common_preparation_and_completion(self):
        native = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEncryptedExport.kt').read_text()
        self.assertIn('EncryptedBackupExportFlow(generation)', native)
        for marker in ('request.flow.begin(', 'request.flow.preparationFailed(', 'request.flow.prepared(',
                       'request.flow.complete(', 'request.flow.succeeded', 'request.flow.close()'):
            self.assertIn(marker, native)
        self.assertNotIn('request.busy =', native)
        self.assertNotIn('request.failure =', native)
        self.assertNotIn('saved = true', native)
        submit = native.split('fun submit(request:', 1)[1].split('private fun start(', 1)[0]
        self.assertLess(submit.index('begin(request)'), submit.index('snapshot()'))
        start = native.split('private fun start(', 1)[1]
        self.assertLess(start.index('request.flow.prepared('), start.index('val task = Work('))
        self.assertIn('input.close(); return false', start)

    def test_android_backup_activity_adopts_the_shared_export_flow(self):
        host = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt').read_text()
        self.assertIn('EncryptedBackupExportFlow(VaultSession.generation())', host)
        open_export = host.split('private fun doBackupCrypt(', 1)[1].split('private fun abandonEncryptedExport(', 1)[0]
        # Admission precedes the password form, so a re-entrant submission cannot start a second
        # export onto the document this one already created.
        self.assertLess(open_export.index('flow.begin(encryptedExportAuthority)'),
                        open_export.index('EncryptedExportComposeView('))
        self.assertEqual(open_export.count('flow.prepared(encryptedExportAuthority)'), 3,
                         'confirm, snapshot and migrate-and-snapshot must each admit through the flow')
        # Abandonment never deletes a document a running write owns.
        abandon = host.split('private fun abandonEncryptedExport(', 1)[1].split('private fun doBackupCryptWithPassword(', 1)[0]
        self.assertIn('val writing = flow.phase == EncryptedBackupExportPhase.WRITING', abandon)
        self.assertIn('if (!writing && canOperate()) discardActiveBackupDocument()', abandon)
        self.assertLess(abandon.index('flow.close()'), abandon.index('discardActiveBackupDocument()'))
        # Terminal outcome and every abandonment close the flow.
        self.assertIn('flow.complete(encryptedExportAuthority,', host)
        clear = host.split('private fun clearActiveAction(', 1)[1].split('private fun clearPendingResumeAction(', 1)[0]
        self.assertIn('encryptedExport?.close()', clear)
        destroy = host.split('public override fun onDestroy(', 1)[1].split('override fun requiresVaultSession(', 1)[0]
        self.assertIn('encryptedExport?.close()', destroy)

    def test_android_host_delegates_form_state_and_validation(self):
        host = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        export = host.split('class EncryptedExportComposeView(', 1)[1].split('/** Shared OTP/migration', 1)[0]
        self.assertIn('EncryptedExportDispatchContent(', export)
        self.assertIn('authorized = { dismissals == 0 && authorized() }', export)
        for retired in ('minPasswordLength', 'tooShortMessage', 'errorMessage', 'hasUnpairedSurrogates'):
            self.assertNotIn(retired, export)
        shared = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EncryptedExportDispatchContent.kt').read_text()
        for marker in ('EncryptedBackupExportFlow(0)', 'flow.begin(authority)', 'flow.prepared(authority)',
                       'flow.complete(authority,', 'onDispose { flow.close() }', 'EncryptedExportInput.validationError('):
            self.assertIn(marker, shared)

    def test_portable_snapshot_and_migration_share_export_completion(self):
        common = (PORTABLE / 'PortableVaultController.kt').read_text()
        self.assertIn('fun beginBackupSnapshot(', common)
        self.assertIn('BackupExportMode.MIGRATE_VAULT_COPY', common)
        completion = common.split('fun completeBackupExport(', 1)[1].split('/** Rendering snapshots', 1)[0]
        self.assertIn('request.flow.complete(', completion)
        self.assertIn('ownsSubmission(request)', completion)
        self.assertIn('request.discard()', completion)
        native = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('controller.beginBackupSnapshot(migrating: migrating,', native)
        self.assertIn('controller.completeBackupExport(request: request, generated: snapshot != nil,', native)
        self.assertIn('controller.confirmSurfaceAdmission(sessionGeneration:', native)
        self.assertNotIn('The vault session changed. Close and reopen this dialog.', native)

    def test_retained_task_policy_is_common_and_native_rejection_preserves_delivery(self):
        adapter = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/TaskContracts.kt').read_text()
        self.assertIn('TaskLifecycleController(generation, JvmOperationLock())', adapter)
        for retired in ('private var state', '@Synchronized', 'state is TaskState'):
            self.assertNotIn(retired, adapter)
        runner = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/UiBasedBackgroundTask.kt').read_text()
        self.assertIn('if (!posted) deliveryPosted = false', runner)
        self.assertIn('try { future = executor.submit { runTask() } }', runner)
        self.assertIn('try { cleanupCancellation() } finally {', runner)
        self.assertIn('try { onCancellation() } catch (_: RuntimeException)', runner)
        self.assertIn('try { discardResult(result) } catch (_: RuntimeException)', runner)
        self.assertIn('discardSafely(outcome.value as Result)', runner)
        cancel = runner.split('private fun cancelFor(', 1)[1]
        self.assertIn('pending = if (controller.deliveryConsumed()) null else cancellation()', cancel)
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackgroundTaskActivity.kt').read_text()
        self.assertIn('activeTask === source && activeFragment === fragment && fragment.task === source', activity)
        start = activity.split('protected fun startBackgroundTask(', 1)[1].split('private fun handleTaskOutcome(', 1)[0]
        admission, delivery = start.split('// Only native fragment admission is caught above.', 1)
        self.assertIn('catch (_: IllegalStateException)', admission)
        self.assertNotIn('catch (_: RuntimeException)', admission)
        self.assertNotIn('retained.startTask(task)', admission)
        self.assertIn('retained.startTask(task)', delivery)
        backup = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt').read_text()
        self.assertIn('BackupTaskPresentation.complete(', backup)
        self.assertIn('BackupTaskPresentation.progress(', backup)
        self.assertNotIn('result.payload!!', backup)

    def test_android_export_validation_words_are_resource_injected(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt').read_text()
        self.assertIn('words = AndroidBackupDialogStrings.exportWords(this)', activity)
        adapter = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBackupDialogStrings.kt').read_text()
        for marker in ('backupPasswordMissing =', 'backupPasswordMismatch =', 'passwordTooLong =',
                       'passwordBrokenCharacter =', 'backupWriteFailed ='):
            self.assertIn(marker, adapter)
        self.assertNotIn('EncryptedExportInput.valid', adapter)

    def test_native_copy_hosts_share_choice_policy_and_swift_uses_catalogue_labels(self):
        for name in ('app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt',
                     'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryCopy.kt',
                     'ios/App/Sources/ComposeVaultHost.swift'):
            native = (ROOT / name).read_text()
            self.assertIn('PasswordCopyPresentation', native)
            self.assertNotIn('choices.map { it.second }.distinct().size == 1', native)
            self.assertNotIn('Set(choices.map(\\.secret)).count == 1', native)
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('EntryCopyPresentation.shared.label(command:', swift)
        self.assertIn('EntryCopyPresentation.shared.unavailable(label:', swift)
        self.assertNotIn('return "The entry changed."', swift)

    def test_preferences_preview_supplies_metadata_not_native_failure_prose(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('summary.preferencesFailure = .wrongPlatform', swift)
        self.assertIn('summary.preferencesFailure = .invalid', swift)
        self.assertNotIn('summary.preferencesError', swift)
        common = (PORTABLE / 'VaultExportSurfaces.kt').read_text()
        self.assertIn('PreferencesImportFailure.WRONG_PLATFORM -> text.preferencesWrongPlatform(', common)
        self.assertIn('showConfirm = summary.preferencesFailure == null', common)


if __name__ == '__main__':
    unittest.main()
