"""A stored tap gesture means the same thing on every host, including the two only the phone can do.

Android's list preferences store five card-tap gestures: `nothing`, `reveal`, `copy`,
`copy_background` (copy the code and step the app aside, so the code is on the clipboard and another
app is in front) and `send_keystrokes` (type the code into the previously used app). The portable
vocabulary has three, because no other host can drive another app, and every host that read a stored
token itself answered the two extra names differently:

* the phone's own port mapped all three copies to `COPY`, and
* `PortableTapMode.fromName` — and the Swift store's own `storedTapMode` — treated them as *no match*
  and returned the caller's fallback.

So a preferences document exported from the phone and imported on the desktop turned a copy-on-tap
into a **reveal**-on-tap (the fallback for a single tap), showing the secret where the phone hides the
app, and a double-tap of `send_keystrokes` into `NOTHING` — the gesture stopped working. Nothing said
so: the import reported the key as applied.

Now the two spellings are named once, in `PortableTapMode`, and read as a copy by the rule every host
calls. A token nothing recognises still takes the caller's fallback, so an unreadable value cannot
silently become a copy either.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
ANDROID_PORT = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt"
IOS_STORE = ROOT / "ios/App/Sources/VaultStore.swift"
IOS_HOST = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt"


class TheRuleReadsThePhoneOnlyGesturesAsACopyTest(unittest.TestCase):
    def setUp(self):
        self.contract = CONTRACT.read_text(encoding="utf-8")

    def test_the_spellings_are_named_once(self):
        self.assertIn('const val SPECIALIZED_COPY_BACKGROUND = "COPY_BACKGROUND"', self.contract)
        self.assertIn('const val SPECIALIZED_SEND_KEYSTROKES = "SEND_KEYSTROKES"', self.contract)

    def test_from_name_answers_copy_for_them(self):
        body = self.contract.split("fun fromName(", 1)[1].split("\n        }", 1)[0]
        self.assertIn("if (normalized == SPECIALIZED_COPY_BACKGROUND || normalized == SPECIALIZED_SEND_KEYSTROKES) return COPY", body)
        self.assertLess(body.index("return COPY"), body.index("firstOrNull"))

    def test_a_token_nothing_recognises_still_takes_the_fallback(self):
        body = self.contract.split("fun fromName(", 1)[1].split("\n        }", 1)[0]
        self.assertIn("?: fallback", body)
        self.assertIn("raw?.trim()?.uppercase() ?: return fallback", body)

    def test_the_vocabulary_did_not_grow(self):
        # The shared card state has three gestures; adding the phone's two would claim every host can
        # perform them.
        self.assertIn("""enum class PortableTapMode {
    NOTHING,
    REVEAL,
    COPY;""", self.contract)


class EveryHostCallsThatRuleTest(unittest.TestCase):
    def test_the_phone_port_delegates(self):
        port = ANDROID_PORT.read_text(encoding="utf-8")
        self.assertIn("PortableTapMode.fromName(mode.name, PortableTapMode.NOTHING)", port)
        self.assertNotIn("Constants.TapMode.COPY_BACKGROUND,\n    Constants.TapMode.SEND_KEYSTROKES ->", port)

    def test_the_iphone_host_reads_through_the_rule(self):
        host = IOS_HOST.read_text(encoding="utf-8")
        self.assertIn('tapSingle = PortableTapMode.fromName(rowValue("tapSingle"), PortableTapMode.REVEAL)', host)
        self.assertIn('tapDouble = PortableTapMode.fromName(rowValue("tapDouble"), PortableTapMode.NOTHING)', host)

    def test_the_swift_store_reads_them_as_a_copy(self):
        store = IOS_STORE.read_text(encoding="utf-8")
        body = store.split("private static func storedTapMode(", 1)[1].split("\n    }", 1)[0]
        self.assertIn('if candidate == "COPY_BACKGROUND" || candidate == "SEND_KEYSTROKES" { return "COPY" }', body)
        self.assertLess(body.index('return "COPY"'), body.index('["NOTHING", "REVEAL", "COPY"]'))
        self.assertIn("return fallback", body)

    def test_the_desktop_reads_through_the_rule(self):
        controller = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt").read_text(encoding="utf-8")
        self.assertEqual(2, controller.count("PortableTapMode.fromName("))
        self.assertNotIn("isPortableTapMode", controller)


if __name__ == "__main__":
    unittest.main()
