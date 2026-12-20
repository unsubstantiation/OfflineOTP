"""Android SSH chooser selects a typed SSH field and persists usage before publication."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class AndroidSshCopyTest(unittest.TestCase):
    def test_chooser_routes_only_selected_ssh_material_after_target_and_usage_checks(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        chooser = source.split('private fun chooseSshKeyToCopy(', 1)[1].split(
            'private fun chooseEmailPasswordToCopy(', 1)[0]
        for expected in ('SshCopyPolicy.fields(', 'SshCopyField.PUBLIC_KEY', 'SshCopyField.PRIVATE_KEY',
                         'SshCopyField.PASSWORD', 'withTarget(target, Consumer',
                         'SshCopyPolicy.value(choices[index], current.publicKey, current.privateKey,',
                         'actual.getSshConnection()?.password.orEmpty()', 'recordCopyUse(actual)',
                         'copyWithFeedback(value)'):
            self.assertIn(expected, chooser)
        self.assertLess(chooser.index('if (!recordCopyUse(actual))'), chooser.index('copyWithFeedback(value)'))
        for retired in ('emailAccount', 'currentAccount', 'SshField', 'selector == -1'):
            self.assertNotIn(retired, chooser)

    def test_field_chooser_is_a_tracked_shared_dialog_and_closes_before_dispatch(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        helper = source.split('private fun showFieldChooserDialog(', 1)[1].split(
            'private fun dismissTransientUi(', 1)[0]
        self.assertIn('EntryCopyComposeView(', helper)
        self.assertIn('activeCopyChooserDialog = host', helper)
        self.assertIn('activeCopyChooserDialog === pending.host', helper)
        self.assertIn('pending.resolved = true', helper)
        self.assertLess(helper.index('closeHost()'), helper.index('onSelect(index)'))
        self.assertIn('activeCopyChooserDialog?.dismiss()', helper)

    def test_field_policy_never_uses_integer_or_display_label_selectors(self):
        # The chooser rule lives in :shared-domain, beside the email copy policy; the JVM facade
        # forwards to it and keeps only the Android vocabulary stable.
        policy = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshCopyPolicy.kt').read_text()
        self.assertIn('enum class SshCopyField { PUBLIC_KEY, PRIVATE_KEY, PASSWORD }', policy)
        for field in ('SshCopyField.PUBLIC_KEY -> publicKey', 'SshCopyField.PRIVATE_KEY -> privateKey',
                      'SshCopyField.PASSWORD -> password'):
            self.assertIn(field, policy)
        facade = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/View/SshCopyPolicy.kt').read_text()
        self.assertNotIn('typealias SshCopyField =', facade, 'the alias is deleted; call sites use the common value')
        self.assertIn('import com.fairuniversal.offlineotp.domain.SshCopyField', facade)
        self.assertIn('com.fairuniversal.offlineotp.domain.SshCopyPolicy.value(', facade)
        self.assertIn('com.fairuniversal.offlineotp.domain.SshCopyPolicy.fields(', facade)
