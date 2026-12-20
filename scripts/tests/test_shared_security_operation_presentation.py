"""Security task outcome presentation must not drift back into Activity result branches."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedSecurityOperationPresentationTest(unittest.TestCase):
    def test_native_callbacks_convert_and_apply_common_plans(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        credentials = activity.split('private fun startSharedCredentialsChange(', 1)[1].split('private fun showSharedEncryption()', 1)[0]
        encryption = activity.split('override fun onTaskResult(result: ChangeEncryptionTask.Result)', 1)[1].split('/** Re-encrypts', 1)[0]
        self.assertIn('credentialsFlow.complete(ticket,', credentials)
        self.assertIn('SecurityOperationPresentation.completion(SecurityOperation.ENCRYPTION', encryption)
        self.assertIn('credentialsTask !== task || !credentialsFlow.owns(ticket)', credentials)
        self.assertIn('credentialsFlow.begin(', credentials)
        for body in (credentials, encryption):
            self.assertNotIn('R.string.settings_toast_encryption_', body)
            self.assertIn('publishSecurityCompletion(', body)
        for marker in ('completion.publishReplacementKey', 'completion.refreshSettings', 'completion.feedback?.let'):
            self.assertIn(marker, encryption)

    def test_common_plan_has_no_native_keys_or_tasks(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SecurityOperationPresentation.kt').read_text()
        for forbidden in ('import android.', 'SecretKey', 'ChangeCredentialsTask', 'R.string.'):
            self.assertNotIn(forbidden, common)
        for marker in ('replacementKeyAvailable', 'SecurityOperationOutcome.BACKUP_FAILURE', 'SecurityOperationText.BACKUP_FAILED'):
            self.assertIn(marker, common)

    def test_progress_and_navigation_policy_are_common(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        body = activity.split('override fun setupUiForTaskState(taskRunning: Boolean)', 1)[1].split('private fun launchSettingsDocumentPicker', 1)[0]
        for marker in ('securityProgress.update(taskRunning, source)', 'canGoBack = securityProgress.canNavigate', 'SecurityProgressWindowEffect.ATTACH', 'SecurityTaskProgressComposeView'):
            self.assertIn(marker, body)
        for forbidden in ('if (taskRunning)', 'if (inProgress == null)', 'canGoBack = true', 'canGoBack = false', 'cancelLabel ='):
            self.assertNotIn(forbidden, body)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedSecurityTaskProgress.kt').read_text()
        self.assertIn('BusyProgressDialog(title = text(progress.title), message = text(progress.message))', renderer)
        self.assertNotIn('onCancel', renderer)
        views = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        self.assertIn('progress.detached(attachment)', views)

    def test_encryption_authentication_result_uses_common_single_use_admission(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        body = activity.split('if (requestCode == Constants.INTENT_SETTINGS_AUTHENTICATE)', 1)[1].split('} else if (requestCode == Constants.INTENT_SETTINGS_PREFERENCES_EXPORT)', 1)[0]
        for marker in ('encryptionAuthentication.consume(', 'if (decision.readKey)', 'takeDerivedKey(decision.generation)',
                       'encryptionAuthentication.validKeyResult(', 'finally { authKey?.fill(0) }', 'decision.feedback?.let'):
            self.assertIn(marker, body)
        self.assertNotIn('EncryptionType.valueOf(newEnc)', body)
        self.assertNotIn('VaultSession.isCurrent(authenticationGeneration)', body)
        self.assertIn('encryptionAuthentication.restore(savedAuthGeneration, VaultSession.generation())', activity)
        self.assertIn('encryptionAuthentication.close()', activity)

    def test_credentials_and_retained_encryption_host_report_distinct_progress_sources(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        credentials = activity.split('private fun startSharedCredentialsChange(', 1)[1].split('private fun showSharedEncryption()', 1)[0]
        self.assertIn('applySecurityTaskState(SecurityOperation.CREDENTIALS, true)', credentials)
        self.assertIn('applySecurityTaskState(SecurityOperation.CREDENTIALS, false)', credentials)
        self.assertNotIn('setupUiForTaskState(', credentials)
        self.assertIn('applySecurityTaskState(SecurityOperation.ENCRYPTION, taskRunning)', activity)
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SecurityTaskProgress.kt').read_text()
        self.assertIn('val running: Boolean get() = activeSources.isNotEmpty()', common)
        self.assertIn('activeSources.add(source) else activeSources.remove(source)', common)
