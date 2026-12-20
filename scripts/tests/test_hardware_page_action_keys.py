"""The hardware page's key format is one vocabulary, and the round-trip is tested.

The Android OATH page renders a `PortableToolItem` key per command and parses that same key back when
the user taps it. Written in both places by hand (`"account:$listRevision:$index"` out, `split(':')`
and a `parts.size != 3` test in), a mismatch is silent: the row renders, the tap does nothing, and no
log line says why. No gate here drives the page, so the format contract and the staleness rule live
in `jvm-adapters` `HardwarePageAction`, where a `desktopTest` can exercise them.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
MODEL_TEST = ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/ui/vault"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


def read(path: Path) -> str:
    return path.read_text()


class HardwarePageActionTest(unittest.TestCase):
    def setUp(self):
        self.vocabulary = read(MODEL / "HardwarePageAction.kt")
        self.activity = read(APP / "Activities/HardwareKeyActivity.kt")

    def test_the_vocabulary_is_shared_and_platform_free(self):
        for constant in ('const val LIST = "list"', 'const val COPY = "copy"',
                         'const val ENROLL = "enroll"', 'const val REMOVE = "remove"'):
            self.assertIn(constant, self.vocabulary)
        for prefix in ('ACCOUNT("account")', 'DELETE("delete")', 'RENAME("rename")', 'NEXT("next")'):
            self.assertIn(prefix, self.vocabulary)
        # jvm-adapters carries no platform and no wall clock; the vocabulary is pure text work.
        self.assertNotIn("import android", self.vocabulary)
        self.assertNotIn("System.currentTimeMillis", self.vocabulary)

    def test_the_page_renders_and_dispatches_through_that_vocabulary(self):
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction", self.activity)
        projection = read(MODEL / "HardwarePageProjection.kt")
        self.assertIn("HardwarePageProjection.groups(listRevision, accounts, deviceBusy, words)", self.activity)
        self.assertGreaterEqual(projection.count("HardwarePageAction.accountKey(revision, index"), 3,
                                "the common account row, delete and rename keys must come from the vocabulary")
        for render in ("HardwarePageAction.LIST", "HardwarePageAction.COPY",
                       "HardwarePageAction.ENROLL", "HardwarePageAction.REMOVE"):
            self.assertIn(render + ",", projection)
        self.assertIn("HardwarePageAction.parseAccountKey(key, listRevision)", self.activity)
        for dispatch in ("HardwarePageAction.LIST ->", "HardwarePageAction.COPY ->",
                         "HardwarePageAction.ENROLL ->", "HardwarePageAction.REMOVE ->"):
            self.assertIn(dispatch, self.activity)
        for action in ("Account.DELETE ->", "Account.RENAME ->", "Account.NEXT ->", "Account.ACCOUNT ->"):
            self.assertIn(action, self.vocabulary)
        self.assertIn("HardwarePageAction.command(target.action,", self.activity)
        for command in ("DELETE", "RENAME", "CONSENT_COUNTER", "COPY_CODE", "CALCULATE", "IGNORE"):
            self.assertIn("HardwarePageAction.Command." + command, self.activity)

    def test_the_page_no_longer_spells_the_format_itself(self):
        self.assertNotIn('"account:$listRevision', self.activity)
        self.assertNotIn("split(':')", self.activity)
        self.assertNotIn('parts.size != 3', self.activity)
        for literal in ('"list" ->', '"copy" ->', '"enroll" ->', '"remove" ->'):
            self.assertNotIn(literal, self.activity)

    def test_the_round_trip_and_the_staleness_rule_stay_pinned_by_a_test(self):
        test = read(MODEL_TEST / "HardwarePageActionTest.kt")
        self.assertIn("fun everyAccountCommandRoundTripsAtTheCurrentRevision", test)
        self.assertIn("fun aKeyMintedForAnEarlierListIsRefusedRatherThanResolvedAgainstTheNewOne", test)
        self.assertIn("fun malformedOrForeignKeysAreRefused", test)
        self.assertIn("for (action in Account.entries)", test)
        # The pinned jvm-adapters test set in test_compose_ui_module must include this file, or a rename
        # here would leave the round-trip untested while the executable test silently disappeared.
        pinned = read(ROOT / "scripts/tests/test_compose_ui_module.py")
        self.assertIn('"HardwarePageActionTest.kt"', pinned)


if __name__ == "__main__":
    unittest.main()
