"""Common ordinary preview ownership; native adapters keep payload and storage capabilities."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


def source(path):
    return (ROOT / path).read_text()


class SharedRestorePreviewFlowTest(unittest.TestCase):
    def test_common_owner_reserves_before_authority_and_validates_install(self):
        owner = source('ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/RestorePreviewFlow.kt')
        for marker in ('workflow.start(', 'workflow.decoded(', 'workflow.readFailed(', 'workflow.confirm(',
                       'workflow.beginInstall(', 'workflow.installed(', 'workflow.cancel()', 'port.generation() == generation'):
            self.assertIn(marker, owner)
        read = owner.split('fun beginDocumentRead(', 1)[1].split('fun decoded(', 1)[0]
        self.assertLess(read.index('checking = true'), read.index('live(port)'))
        self.assertNotIn('import java.', owner)
        self.assertNotIn('import android.', owner)

    def test_native_preview_hosts_consume_common_owner(self):
        paths = (
            'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEncryptedRestore.kt',
            'ios/App/Sources/VaultStore.swift',
            'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt',
        )
        for path in paths:
            host = source(path)
            self.assertIn('RestorePreviewFlow(', host, path)
            self.assertIn('RestorePreviewAuthority', host, path)
        desktop = source(paths[0])
        for marker in ('request.flow.beginRead(', 'request.flow.decoded(', 'request.flow.beginInstall(',
                       'request.flow.complete(', 'request.flow.close()', 'state.generation == request.generation'):
            self.assertIn(marker, desktop)
        for marker in ('request.busy =', 'request.failed =', 'request.workflow', 'request.ticket'):
            self.assertNotIn(marker, desktop)
        apple = source(paths[1])
        preview = apple.split('public func previewEncryptedBackupCount(', 1)[1].split('public func hasRestorePreview(', 1)[0]
        self.assertIn('flow.beginRead(', preview)
        self.assertIn('flow.decoded(', preview)
        confirmation = apple.split('public func restore(encrypted', 1)[1].split('/// Exports SSH keys', 1)[0]
        self.assertLess(confirmation.index('SharedRestoreMergeAdapter.plan('), confirmation.index('pending.flow.beginInstall('))
        self.assertLess(confirmation.index('pending.flow.beginInstall('), confirmation.index('commit(plan.entries)'))
        self.assertIn('pending.flow.complete(', confirmation)
        self.assertNotIn('SharedBackupDocumentOpen.open', confirmation)
        android = source(paths[2]).split('private fun previewRestore(', 1)[1].split('/** Adds', 1)[0]
        self.assertIn('workflow.beginDocumentRead(', android)
        self.assertIn('previewCount = workflow.count', android)
        self.assertNotIn('CheckboxConfirmationComposeView', android)
        self.assertNotIn('Backup contains ', android)
        adapter = source('ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt')
        self.assertIn('count = previewCount', adapter)
        self.assertLess(android.index('workflow.beginInstall('), android.index('restoreEntries(document, finish)'))
        self.assertIn('finally { workflow.close() }', android)
        self.assertNotIn('workflow.installed(ticket, true)', android)

    def test_generic_import_delegates_read_selection_and_install_state(self):
        host = source('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopFileImport.kt')
        for marker in ('FileImportPreviewFlow(generation)', 'request.flow.beginRead(', 'request.flow.decoded(',
                       'request.flow.beginInstall(', 'request.flow.complete(', 'request.flow.close()',
                       'state.generation == request.generation', 'state.key === request.authorityKey'):
            self.assertIn(marker, host)
        for marker in ('request.busy =', 'request.failed ='):
            self.assertNotIn(marker, host)
        confirmation = host.split('private fun confirmUsing(', 1)[1]
        self.assertLess(confirmation.index('request.flow.beginInstall('), confirmation.index('request.entries = null'))
        self.assertLess(confirmation.index('request.flow.beginInstall('), confirmation.index('commit(chosen)'))
        self.assertIn('SshBossCandidatePresentation.label(', host)


    def test_android_sshboss_selection_uses_shared_import_lifetime_and_original_generation(self):
        native = source('app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt')
        body = native.split('internal fun MainActivity.finishSshBossImport(', 1)[1].split('internal fun MainActivity.chooseSshBossExport(', 1)[0]
        for marker in ('generation: Long', 'FileImportPreviewFlow(generation)', 'flow.beginRead(authority)',
                       'flow.decoded(ticket, authority, incoming.size)', 'flow.beginInstall(authority, selected)',
                       'flow.complete(authority, result != null, previewRetained = true)',
                       'flow.close(); incoming.forEach', 'SshBossCandidatePresentation.label(',
                       'view.ownsSshBossImport(request)', 'current.encryptionKey === VaultSession.getKey()'):
            self.assertIn(marker, body)
        self.assertLess(body.index('flow.beginInstall('), body.index('incoming[it].detachedCopy()'))
        self.assertLess(body.index('flow.complete('), body.index('showVaultFeedback('))
        self.assertNotIn('selected.isEmpty()', body)
        self.assertNotIn('val generation = VaultSession.generation()', body)
        self.assertNotIn('masterKeyBytes', native, 'current SSHBoss backups do not use a master-key file')
        self.assertIn('password = secretText), promptGeneration)', native)
        common = source('ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/FileImportPreviewFlow.kt')
        self.assertIn('ImportSelectionPolicy.indices(selected?.toList(), size)', common)
        self.assertIn('if (success || !previewRetained) decodedCount = null', common)
        self.assertIn('else if (previewRetained) Phase.PREVIEW else Phase.FAILED', common)
        portable = source('ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt')
        self.assertIn('ImportSelectionPolicy.indices(indices, it.size)', portable)
        form = source('ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SshBossImportDialog.kt')
        self.assertEqual(2, form.count('ImportSelectionPolicy.indices('))
        self.assertIn('if (!busy)', form)


if __name__ == '__main__':
    unittest.main()
