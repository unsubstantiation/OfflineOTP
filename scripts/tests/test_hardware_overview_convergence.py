"""The overview owns presentation in common code; Android retains device authority."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class HardwareOverviewConvergenceTest(unittest.TestCase):
    def test_common_projection_owns_groups_and_host_only_supplies_data_and_words(self):
        host = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt').read_text()
        publish = host.split('private fun publishHardwarePage()', 1)[1].split('/** A tap', 1)[0]
        self.assertIn('HardwarePageProjection.groups(listRevision, accounts, deviceBusy, words)', publish)
        for forbidden in ('PortableToolGroup(', 'PortableToolItem(', 'flatMapIndexed', 'buildList', 'accountKey('):
            self.assertNotIn(forbidden, publish)
        for retained in ('if (!sessionReady()) { page.clear(); return }', 'index !in expiredAccounts',
                         'account.usableAt(clock())', 'activity.getString(R.string.hardware_delete_account, name)'):
            self.assertIn(retained, publish)
        projection = (CONTRACT / 'HardwarePageProjection.kt').read_text()
        for forbidden in ('import android.', 'import java.', 'androidx.compose', 'System.currentTimeMillis'):
            self.assertNotIn(forbidden, projection)
        self.assertIn('if (account.code != null && account.counterBased)', projection)
        self.assertIn('val enabled = !busy', projection)
        self.assertTrue((CONTRACT / 'HardwarePageAction.kt').exists())
        self.assertFalse((ROOT / 'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwarePageAction.kt').exists())

    def test_host_dispatch_still_rechecks_native_authority_and_wipes_password(self):
        host = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt').read_text()
        dispatch = host.split('fun dispatch(key: String, typedPassword: CharArray)', 1)[1].split('private fun', 1)[0]
        for retained in ('!sessionReady() || deviceBusy || composeDialog != null || dialog != null',
                         'HardwarePageAction.parseAccountKey(key, listRevision)', 'typedPassword.fill',
                         'HardwarePageAction.Command.DELETE', 'HardwarePageAction.Command.RENAME',
                         'HardwarePageAction.Command.CONSENT_COUNTER', 'HardwarePageAction.command(target.action,'):
            self.assertIn(retained, dispatch)

    def test_common_test_matrix_is_executed_by_sandbox_discovery(self):
        tests = (ROOT / 'ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwarePageProjectionTest.kt').read_text()
        for case in ('overviewOrderAndWordsAreCommonEvenWithNoAccounts',
                     'accountRowsKeepNativeIndicesAndExposeNextOnlyForALiveHotpCode',
                     'busyDisablesAllActionsWithoutChangingTheirIdentityOrOrder',
                     'returnedProjectionDoesNotAliasTheMutableAccountInputAndDiagnosticsRedactCodes',
                     'vocabularyRoundTripsEveryActionAndRejectsMalformedAndForeignKeys'):
            self.assertIn('fun ' + case, tests)
        runner = (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text()
        self.assertIn('find "$CONTRACT_COMMON_TEST"', runner)
