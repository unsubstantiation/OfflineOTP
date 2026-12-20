"""The shared hardware-key copy dialog takes its words from the host.

This dialog already had four host-supplied labels (`transportNotice`, `requireTouchLabel`, `confirmLabel`,
`dismissLabel`), but the title, the picker note, the empty state and the OATH password field label were
hardcoded English — so a localized device showed an English title above translated buttons.

Three of the four overrides keep working as overrides: the dialog now treats `transportNotice`, `confirmLabel`
and `dismissLabel` as nullable and falls back to the value, and Android still passes "OK"/"Cancel" because that
is what this platform's buttons say.

One resource is **reused, not created**: Android's `hardware_copy_warning` names the transports this platform
actually uses (USB or NFC) and says the app copy stays; the shared English default was written for a PC/SC key.
The Android face therefore maps the notice onto the existing translated string instead of duplicating a
paragraph that is subtly wrong on a phone. The parity test exempts that one field and asserts the reuse.

What this does not prove: no Android build, no device, no Xcode, no desktop window. The notice is the longest
text in the dialog and nothing measures it against a real dialog height in any language.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "HardwareCopyStrings.kt"
DIALOG = VAULT / "HardwareCopyDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidHardwareCopyStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
# The notice is longer than a dialogs' usual prose and is also a public constant, so it is the one literal left.
EXEMPT = {"transportNotice"}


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


class HardwareCopyStringsParityTest(unittest.TestCase):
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
                                    if f in defaults and f not in EXEMPT and defaults[f] != res[n]))

    def test_the_transport_notice_reuses_the_translated_warning(self):
        self.assertEqual("hardware_copy_warning", mapped()["transportNotice"])
        self.assertIn('<string name="hardware_copy_warning">',
                      (VALUES / "strings_hardware.xml").read_text(encoding="utf-8"))

    def test_the_close_verb_reuses_the_generic_resource(self):
        self.assertEqual("compose_close", mapped()["dismiss"])

    def test_the_long_notice_has_one_english_copy(self):
        """The constant is the value's default, so it lives with the value and the dialog renders it."""
        text = STRINGS.read_text(encoding="utf-8")
        self.assertIn("val transportNotice: String = DEFAULT_HARDWARE_COPY_NOTICE", text)
        self.assertEqual(1, text.count("This exports the secret seed"))
        self.assertNotIn("This exports the secret seed", DIALOG.read_text(encoding="utf-8"))


class HardwareCopyDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_overrides_are_nullable_fallbacks(self):
        text = DIALOG.read_text(encoding="utf-8")
        for override, field in (("transportNotice", "transportNotice"), ("confirmLabel", "confirm"),
                                ("dismissLabel", "dismiss")):
            self.assertIn("%s: String? = null" % override, text)
            self.assertIn("%s ?: strings.%s" % (override, field), text)

    def test_every_host_carries_a_value(self):
        self.assertIn("private val strings: HardwareCopyStrings", HOST_VIEWS.read_text(encoding="utf-8"))
        self.assertIn("strings = AndroidHardwareCopyStrings.of(activity)", ACTIVITY.read_text(encoding="utf-8"))
        self.assertIn("strings = hardwareCopyStrings", DESKTOP.read_text(encoding="utf-8"))

    def test_android_still_keeps_its_own_button_words(self):
        """The shared default says "Export seed to connected key"; Android's platform buttons say OK/Cancel."""
        activity = ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("confirmLabel = activity.getString(R.string.button_ok),", activity)
        self.assertIn("dismissLabel = activity.getString(R.string.button_cancel),", activity)


if __name__ == "__main__":
    unittest.main()
