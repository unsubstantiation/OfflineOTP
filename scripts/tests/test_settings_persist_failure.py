"""A settings write that fails must not be announced as saved (eleventh-pass audit, finding 1).

The Apple persistence bridge used to swallow write failures (`try?` on `IosPropertyListSettings`),
while the hosts announced success unconditionally — the iPhone said "Backup filenames will include
timestamps." even when the plist could not be written. The desktop client has carried a Boolean
since the fifth pass; this guard holds the Apple side to the same rule:

* the Swift protocol offers a failure report (`consumePersistFailure()`), defaulted to "no failure"
  so in-memory adapters (tests, previews) keep compiling;
* `PropertyListSettings` records failures from `IosPropertyListSettings` (no `try?` swallowing);
* the `VaultStore` setters report persistence on return, and every public settings setter does;
* the hosts that announce a success show the shared `settingSaveFailed` sentence on failure —
  the same sentence as Android's `settings_save_failed` face;
* the sentence lives in the shared catalogue, not retyped per host.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KIT = ROOT / "ios/Sources/OfflineOTPKit/PasswordVault.swift"
BRIDGE = ROOT / "ios/App/Sources/SharedPropertyListSettings.swift"
STORE = ROOT / "ios/App/Sources/VaultStore.swift"
HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceStrings.kt"
ANDROID_RES = ROOT / "app/src/main/res/values/strings_settings.xml"

# Two setters left this list with the features they persisted: the sort order (`setSortMode`) and
# the token-usage notice's remembered answer (`setUsedTokensDialogShown`).
SETTERS = (
    "setCardLayout", "setBackupAppendDateTime", "setHideIssuer", "setShowPreviousToken",
    "setShowIndividualTimeouts", "setTokenGroupSize",
    "setInactivityLockSeconds",
)

SETTER_SIGNATURES = {
    "setCardLayout": r"public func setCardLayout\(_ layout: String\) -> Bool",
    "setBackupAppendDateTime": r"public func setBackupAppendDateTime\(_ append: Bool\) -> Bool",
    "setHideIssuer": r"public func setHideIssuer\(_ hidden: Bool\) -> Bool",
    "setShowPreviousToken": r"public func setShowPreviousToken\(_ show: Bool\) -> Bool",
    "setShowIndividualTimeouts": r"public func setShowIndividualTimeouts\(_ show: Bool\) -> Bool",
    "setTokenGroupSize": r"public func setTokenGroupSize\(_ groupSize: Int\) -> Bool",
    "setInactivityLockSeconds": r"public func setInactivityLockSeconds\(_ seconds: Int\) -> Bool",
}


def case_block(source: str, name: str) -> str:
    match = re.search(r'case %s:(.*?)(?=\n        case |\n        default:|\Z)' % re.escape(name), source, re.S)
    assert match, f"ComposeVaultHost has no case {name}"
    return match.group(1)


class SettingsPersistFailureTest(unittest.TestCase):
    def test_the_protocol_reports_failure_by_default_nothing(self):
        kit = KIT.read_text(encoding="utf-8")
        self.assertIn("public func consumePersistFailure() -> Bool { false }", kit)

    def test_the_bridge_does_not_swallow_write_failures(self):
        bridge = BRIDGE.read_text(encoding="utf-8")
        for swallowed in ("try? engine.setString", "try? engine.setInteger", "try? engine.remove"):
            self.assertNotIn(swallowed, bridge, f"the bridge still swallows failures: {swallowed}")
        for needed in ("consumePersistFailure", "noteFailure", "func attempt"):
            self.assertIn(needed, bridge)

    def test_every_public_settings_setter_reports(self):
        store = STORE.read_text(encoding="utf-8")
        for setter, signature in SETTER_SIGNATURES.items():
            self.assertRegex(store, signature, f"VaultStore.{setter} does not return Bool")
        self.assertGreaterEqual(store.count("settings.consumePersistFailure()"), len(SETTER_SIGNATURES) * 2,
                                "each setter consumes stale failures before writing and after")

    def test_search_updates_only_after_a_successful_atomic_write(self):
        store = STORE.read_text(encoding="utf-8")
        search = store.split("public func persistSearchIncludes(", 1)[1].split("private static func", 1)[0]
        self.assertIn("searchPreferenceBatch(selection: selection)", search)
        self.assertLess(search.index("try persistPreferenceBatch(batch)"), search.index("searchIncludes ="))
        host = HOST.read_text(encoding="utf-8")
        self.assertIn("try store.persistSearchIncludes(selection: request.selection)", host)

    def test_the_hosts_announce_save_failure_from_the_catalogue(self):
        host = HOST.read_text(encoding="utf-8")
        # Both toggle keys share one case that asks PreferenceTogglePresentation for the plan and
        # its completion; the completion is where a failed setter becomes `settingSaveFailed`.
        block = case_block(host, '"hideIssuer", "backupTimestamp"')
        self.assertIn("PreferenceTogglePresentation.shared.plan(action: command, currentValue: current)", block)
        self.assertIn("plan.completion(saved: saved, words: wording.surface.preferences)", block)
        toggle = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PreferenceTogglePresentation.kt").read_text(encoding="utf-8")
        self.assertIn("!saved -> words.settingSaveFailed", toggle)
        # The order's completion (and its version of this sentence) went with the sort menu. What is
        # left is the rule: no setter failure is announced as saved, and the sentence is shared.
        self.assertNotIn("applySortMode", host)
        self.assertNotIn("SortCompletion", host)

    def test_the_catalogue_and_the_android_face_say_the_same_sentence(self):
        catalogue = CATALOGUE.read_text(encoding="utf-8")
        match = re.search(r'val settingSaveFailed: String = "(.*?)",', catalogue)
        self.assertIsNotNone(match, "VaultPreferenceStrings has no settingSaveFailed")
        android = ANDROID_RES.read_text(encoding="utf-8")
        face = re.search(r'<string name="settings_save_failed">(.*?)</string>', android, re.S)
        self.assertIsNotNone(face, "strings_settings.xml has no settings_save_failed")
        self.assertEqual(match.group(1), face.group(1))


if __name__ == "__main__":
    unittest.main()
