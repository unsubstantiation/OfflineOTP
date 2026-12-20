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
IOS_HOST = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"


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


class SavingAGestureKeepsTheStoredSpellingTest(unittest.TestCase):
    """Reading the specialised copies as `COPY` is only half of it.

    The card display dialog writes back what the user chose. On the desktop that was `mode.name`, so
    opening the dialog on a vault imported from the phone and pressing Save replaced a stored
    `copy_background` with `COPY` — the phone's gesture was gone the next time that vault was opened
    there, with nothing said. `PortableTapMode.storeToken` keeps a stored specialised copy when the
    choice is a copy, and every host that writes the token asks it.
    """

    def setUp(self):
        self.contract = CONTRACT.read_text(encoding="utf-8")

    def test_the_rule_keeps_only_a_specialised_copy(self):
        body = self.contract.split("fun storeToken(", 1)[1].split("\n        }", 1)[0]
        self.assertIn("if (chosen == COPY && specialized) current else chosen.name", body)
        self.assertIn("current.equals(SPECIALIZED_COPY_BACKGROUND, ignoreCase = true)", body)
        # No upper-casing: a locale must not be able to rewrite the token it is comparing.
        self.assertNotIn("uppercase", body)

    def test_the_phone_port_keeps_its_wire_case(self):
        port = ANDROID_PORT.read_text(encoding="utf-8")
        self.assertIn("PortableTapMode.storeToken(chosen, existing.name).lowercase(Locale.ROOT)", port)
        self.assertNotIn("preserveSpecializedCopy", port)

    def test_the_desktop_writes_through_the_rule_and_reads_what_is_stored(self):
        controller = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt").read_text(encoding="utf-8")
        # Two writers reach the token: the one-key saves and the card display dialog's atomic putAll.
        self.assertEqual(4, controller.count("PortableTapMode.storeToken("))
        dialog = controller.split("fun trySaveCardDisplaySelection(", 1)[1].split("} catch", 1)[0]
        self.assertIn("UI_TAP_SINGLE to tapSingle", dialog)
        self.assertIn("UI_TAP_DOUBLE to tapDouble", dialog)
        self.assertNotIn("selection.tapSingle.name", dialog)
        self.assertNotIn("selection.tapDouble.name", dialog)
        for writer, key in (("trySaveTapSingle", "UI_TAP_SINGLE"), ("trySaveTapDouble", "UI_TAP_DOUBLE")):
            body = controller.split("fun %s(" % writer, 1)[1].split("} catch", 1)[0]
            self.assertIn("val key = com.fairuniversal.offlineotp.Utilities.PreferencesExport.%s" % key, body)
            self.assertIn('vault.preferences.getString(key, "")))', body)
            self.assertNotIn("mode.name", body)

    def test_the_iphone_reads_the_stored_token_before_it_writes(self):
        store = IOS_STORE.read_text(encoding="utf-8")
        self.assertIn("VaultPreferenceSurfaces().cardPreferenceBatch(draft: draft,", store)
        batch = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt").read_text(encoding="utf-8")
        self.assertIn("CardDisplayFields.storedTapToken(chosen, existing)", batch)
        for key in ("tapSingleSettingKey", "tapDoubleSettingKey"):
            self.assertIn("VaultStore.%s" % key, store)
        shared = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardDisplayFlow.kt").read_text(encoding="utf-8")
        self.assertIn("PortableTapMode.storeToken(it, existing)", shared)

    def test_the_desktop_test_pins_the_round_trip(self):
        pinned = (ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopCardDisplayAtomicTest.kt").read_text(encoding="utf-8")
        self.assertIn("fun savingTheDialogKeepsAnImportedGestureThisHostCannotPerform()", pinned)
        self.assertIn('assertEquals("copy_background", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))', pinned)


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
        self.assertIn("CardDisplayFields.shared.storedTapMode(raw: raw, fallback: fallback)", body)
        shared = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardDisplayFlow.kt").read_text(encoding="utf-8")
        self.assertIn("PortableTapMode.fromName(raw, PortableTapMode.fromName(fallback))", shared)

    def test_the_desktop_reads_through_the_rule(self):
        controller = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt").read_text(encoding="utf-8")
        self.assertEqual(2, controller.count("PortableTapMode.fromName("))
        self.assertNotIn("isPortableTapMode", controller)


if __name__ == "__main__":
    unittest.main()
