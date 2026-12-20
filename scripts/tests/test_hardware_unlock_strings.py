"""The shared FIDO2 PRF unlock form takes its words from a value.

This dialog is why the second census table exists. Its seven strings were *all* in the parameter list — the
title was the only literal inside a `Text(...)` call, and six defaults (transport notice, PIN label, confirm,
dismiss, cancel-while-busy, busy notice) sat in the signature where the narrow pattern cannot see them. Chunk 10o
found the same shape in another dialog and had to re-measure the whole surface because of it.

The parameters stay, because the phone passes its own transport paragraph (`hardware_unlock_notice` plus
`hardware_connect`) and its own button wording (`hardware_unlock_button`); they are now nullable overrides.

`busyNotice` is one message rather than the two concatenated halves it used to be — the old default joined
"...Cancel abandons this attempt: the PIN is " and "discarded, nothing is unlocked..." — because a translation
cannot be asked to make a sentence meet in the middle.

What this does not prove: no Android build, no device, no desktop window. The busy state is unreachable in the
desktop unit tests, so "Cancel attempt" replacing "Back to password" is checked as source, not as a rendered
button, and nothing here presses it on a real key wait.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
STRINGS = UNLOCK / "HardwareUnlockStrings.kt"
DIALOG = UNLOCK / "HardwareUnlockDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidHardwareUnlockStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareUnlockActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
VALUES = ROOT / "app/src/main/res/values"

PROSE = re.compile(r'"[A-Z][^"]{4,}"')
EXEMPT = {"pinLabel"}  # reused translated `hardware_fido_pin_hint`, same text as the default


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class HardwareUnlockStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and defaults[f] != res[n]))

    def test_the_pin_label_reuses_the_translated_hint(self):
        self.assertEqual("hardware_fido_pin_hint", mapped()["pinLabel"])
        self.assertEqual("FIDO PIN (optional)", resources()["hardware_fido_pin_hint"])

    def test_the_busy_notice_is_one_message(self):
        text = STRINGS.read_text(encoding="utf-8")
        self.assertIn("password unlock stays available.\"", text)
        self.assertNotIn('" +\n', text)


class HardwareUnlockDialogTest(unittest.TestCase):
    def test_the_dialog_has_no_literal_text_left(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], PROSE.findall(text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_every_former_default_is_now_a_nullable_override(self):
        text = DIALOG.read_text(encoding="utf-8")
        for name in ("transportNotice", "pinLabel", "confirmLabel", "dismissLabel",
                     "cancelBusyLabel", "busyNotice"):
            self.assertIn("%s: String? = null" % name, text)

    def test_the_busy_button_still_swaps_its_word(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("dismissLabel = if (busy) cancelBusyLabel ?: strings.cancelBusy "
                      "else dismissLabel ?: strings.dismiss,", text)

    def test_both_hosts_carry_a_value(self):
        self.assertIn("private val strings: HardwareUnlockStrings",
                      HOST_VIEWS.read_text(encoding="utf-8"))
        self.assertIn("strings = AndroidHardwareUnlockStrings.of(this)",
                      ACTIVITY.read_text(encoding="utf-8"))
        self.assertIn("strings = hardwareUnlockStrings", DESKTOP.read_text(encoding="utf-8"))

    def test_the_phone_keeps_its_own_notice_and_button(self):
        activity = ACTIVITY.read_text(encoding="utf-8")
        self.assertIn('getString(R.string.hardware_unlock_notice) + "\\n\\n" + getString(R.string.hardware_connect)',
                      activity)
        self.assertIn("confirmLabel = getString(R.string.hardware_unlock_button)", activity)


if __name__ == "__main__":
    unittest.main()
