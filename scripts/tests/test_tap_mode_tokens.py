"""A stored tap gesture means the same thing on every host.

The portable vocabulary is five modes — `nothing`, `reveal`, `copy`, `copy_background` (copy the
code and step the app aside) and `send_keystrokes` (type the code into the previously used app) —
because the shared card state now names the phone's two extra gestures as first-class modes rather
than folding them into `COPY`. A token nothing recognises still takes the caller's fallback, so an
unreadable value cannot silently become a copy.

Writers store the chosen mode's own name: there is no token-translation rule left to keep a stored
specialised spelling alive across a save, because the spelling and the mode are now the same thing.

These guards pin that reading and writing shape on every host, textually; the behaviour itself is
covered by the contract and host tests.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
ANDROID_SETTINGS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt"
ANDROID_PORT = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt"
SHARED_FLOW = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardDisplayFlow.kt"
DESKTOP_CONTROLLER = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt"
IOS_STORE = ROOT / "ios/App/Sources/VaultStore.swift"
IOS_HOST = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"


class TheVocabularyNamesAllFiveGesturesTest(unittest.TestCase):
    def setUp(self):
        self.contract = CONTRACT.read_text(encoding="utf-8")

    def test_the_vocabulary_is_the_five_modes_in_choice_order(self):
        self.assertIn("""enum class PortableTapMode {
    NOTHING,
    REVEAL,
    COPY,""", self.contract)
        self.assertIn("COPY_BACKGROUND,", self.contract)
        self.assertIn("SEND_KEYSTROKES;", self.contract)

    def test_from_name_reads_each_token_as_itself(self):
        body = self.contract.split("fun fromName(", 1)[1].split("\n        }", 1)[0]
        self.assertIn("raw?.trim()?.uppercase() ?: return fallback", body)
        self.assertIn("entries.firstOrNull { it.name == normalized } ?: fallback", body)
        # No spelling is folded into another mode: the two phone gestures read back as themselves.
        self.assertNotIn("return COPY", body)
        self.assertNotIn("SPECIALIZED", self.contract)

    def test_a_token_nothing_recognises_still_takes_the_fallback(self):
        body = self.contract.split("fun fromName(", 1)[1].split("\n        }", 1)[0]
        self.assertIn("?: fallback", body)


class WritersStoreTheChosenModesOwnNameTest(unittest.TestCase):
    def test_no_store_token_rule_remains(self):
        for base in ("app/src/main", "desktop/src/main", "ui-contract/src/commonMain",
                     "ui-foundation/src/commonMain", "jvm-adapters/src/main", "ios"):
            for source in (ROOT / base).rglob("*"):
                if source.is_file() and source.suffix in (".kt", ".swift"):
                    self.assertNotIn("storeToken", source.read_text(encoding="utf-8"),
                                     "%s still translates stored tokens on write" % source)

    def test_the_phone_port_writes_the_modes_own_name(self):
        port = ANDROID_PORT.read_text(encoding="utf-8")
        self.assertIn(".putString(context.getString(R.string.settings_key_tap_single), selection.tapSingle.name)", port)
        self.assertIn(".putString(context.getString(R.string.settings_key_tap_double), selection.tapDouble.name)", port)

    def test_the_desktop_writes_the_modes_own_name(self):
        controller = DESKTOP_CONTROLLER.read_text(encoding="utf-8")
        dialog = controller.split("fun trySaveCardDisplaySelection(", 1)[1].split("} catch", 1)[0]
        self.assertIn("val tapSingle = selection.tapSingle.name", dialog)
        self.assertIn("val tapDouble = selection.tapDouble.name", dialog)
        self.assertIn("UI_TAP_SINGLE to tapSingle", dialog)
        self.assertIn("UI_TAP_DOUBLE to tapDouble", dialog)
        for writer in ("trySaveTapSingle", "trySaveTapDouble"):
            body = controller.split("fun %s(" % writer, 1)[1].split("} catch", 1)[0]
            self.assertIn("vault.preferences.putString(key, mode.name)", body)

    def test_the_desktop_test_pins_the_round_trip(self):
        pinned = (ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopCardDisplayAtomicTest.kt").read_text(encoding="utf-8")
        self.assertIn("fun savingTheDialogStoresTheGestureTheUserChose()", pinned)
        self.assertIn('assertEquals("COPY_BACKGROUND", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))', pinned)
        self.assertIn('assertEquals("COPY", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))', pinned)


class EveryHostCallsThatRuleTest(unittest.TestCase):
    def test_the_phone_reads_through_from_name(self):
        settings = ANDROID_SETTINGS.read_text(encoding="utf-8")
        self.assertEqual(2, settings.count("PortableTapMode.fromName("))
        self.assertIn("return PortableTapMode.fromName(singleTap)", settings)
        self.assertIn("return PortableTapMode.fromName(doubleTap)", settings)
        port = ANDROID_PORT.read_text(encoding="utf-8")
        self.assertNotIn("Constants.TapMode.COPY_BACKGROUND,\n    Constants.TapMode.SEND_KEYSTROKES ->", port)

    def test_the_desktop_reads_through_from_name(self):
        controller = DESKTOP_CONTROLLER.read_text(encoding="utf-8")
        self.assertEqual(2, controller.count("PortableTapMode.fromName("))
        self.assertNotIn("isPortableTapMode", controller)

    def test_the_iphone_host_reads_through_from_name(self):
        host = IOS_HOST.read_text(encoding="utf-8")
        self.assertIn('tapSingle = PortableTapMode.fromName(rowValue("tapSingle"))', host)
        self.assertIn('tapDouble = PortableTapMode.fromName(rowValue("tapDouble"))', host)

    def test_the_swift_store_reads_through_the_shared_rule(self):
        store = IOS_STORE.read_text(encoding="utf-8")
        body = store.split("private static func storedTapMode(", 1)[1].split("\n    }", 1)[0]
        self.assertIn("CardDisplayFields.shared.storedTapMode(raw: raw, fallback: fallback)", body)
        shared = SHARED_FLOW.read_text(encoding="utf-8")
        self.assertIn("PortableTapMode.fromName(raw, PortableTapMode.fromName(fallback)).name", shared)


if __name__ == "__main__":
    unittest.main()
