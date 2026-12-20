"""Source ratchets for common ownership; not compilation, liveness or device evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
DOMAIN = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'


class HighPriorityUiOwnershipTest(unittest.TestCase):
    def test_editor_hosts_delegate_admission_execution_and_result_policy(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        self.assertIn('flow.execute(', android)
        self.assertIn('EditorSubmissionPresentation.message(outcome, messages)', android)
        self.assertEqual(6, android.count('submitCreatedEditor('))  # declaration plus five creation routes
        self.assertEqual(6, android.count('submitExistingEditor('))  # declaration plus five edit routes
        self.assertIn('VaultSession.isCurrent(generation)', android)
        self.assertIn('target.resolve(entries, VaultSession.generation())', android)
        self.assertIn('EditorSubmissionOutcome.STALE && owns()', android)
        for name in ('DesktopEntryCreation', 'DesktopEntryEditing'):
            text = (ROOT / f'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/{name}.kt').read_text()
            self.assertIn('request.submission.execute(', text)
            self.assertIn('request.submission.close()', text)
        portable = (CONTRACT / 'PortableVaultController.kt').read_text()
        self.assertIn('EditorSubmissionPresentation.completion(', portable)
        self.assertIn('acceptCompletion(request, generation, authorized)', portable)

    def test_uri_camera_and_desktop_use_the_portable_controller(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt').read_text()
        self.assertEqual(2, android.count('val flow = PortablePayloadImportController()'))
        self.assertIn('PayloadImportPresentation.retainBatchForSource(', android)
        self.assertNotIn('submitMigrationUriFromDialog', android)
        self.assertIn('if (!current.retainsEntry(it)) it.destroy()', android)
        self.assertIn('it.collecting = migrationCollector != null', android)
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopUriImport.kt').read_text()
        self.assertIn('PortablePayloadImportController()', desktop)
        self.assertIn('request.flow.submit(', desktop)
        self.assertIn('if (pending === request) coordinator.cancelMigrationImport()', desktop)
        self.assertNotIn('request.message = when', desktop)
        self.assertNotIn('Imported ${result.count}', desktop)

    def test_details_and_email_copy_policy_are_common_without_private_key_material(self):
        for name in ('EntryMetadataDetails', 'SshBossCredentials'):
            text = (ROOT / f'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/{name}.kt').read_text()
            self.assertIn('EntryDetailsPresentation.', text)
        material = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EmailMaterial.kt').read_text()
        self.assertIn('.emailPartsDetails(', material)
        self.assertNotIn('private fun connection(', material)
        common = (DOMAIN / 'EntryDetailsPresentation.kt').read_text()
        self.assertIn('hasPrivateKey: Boolean', common)
        self.assertNotIn('privateKey: String', common)
        projection = (DOMAIN / 'CredentialPresentationCodec.kt').read_text()
        self.assertIn('EmailCopyPolicy.selectors(', projection)
        surfaces = (CONTRACT / 'VaultOperationSurfaces.kt').read_text()
        self.assertIn('EmailCopyPolicy.selectors(', surfaces)
        self.assertIn('MAX_EMAIL_PASSWORD_IDENTITIES', surfaces)
