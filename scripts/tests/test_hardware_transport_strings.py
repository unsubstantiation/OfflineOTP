"""The shared hardware-key transport prompt takes its words from a value.

`HardwareTransportDialog` is opened by the Kotlin/Native unlock host only; Android keeps its own native
transport prompt. That makes this the first slice where there is **no Android face**: the value exists, the
English defaults are the wording, and there is no `compose_*` resource behind it. The guard pins that
arrangement so the difference is a decision rather than an oversight — and so that wiring Android later has
to add a face deliberately.

What is checked: the value covers the prompt, the dialog renders no literal and references every field, the
host passes nothing (it takes the defaults), no Android source builds the value, and the availability pairs
stay four separate fields instead of one template.

What this does not prove: no Android build, no Xcode, no device. Nothing here shows the long note fits the
iOS sheet, and nothing prevents Android's native prompt from drifting away from this wording — no test can
compare a native prompt to a Compose value it never renders.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
STRINGS = UNLOCK / "HardwareTransportStrings.kt"
DIALOG = UNLOCK / "HardwareTransportDialog.kt"
IOS_HOST = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt"
APP_SOURCES = ROOT / "app/src/main/kotlin"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def fields():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and ": String =" in line:
            names.add(line[4:line.index(":")])
    return names



class HardwareTransportStringsTest(unittest.TestCase):
    def test_the_value_covers_the_prompt(self):
        self.assertEqual(
            sorted(["title", "note", "pinField", "nfcAvailable", "nfcUnavailable", "usbAvailable",
                    "usbUnavailable", "waiting", "useNfc", "useUsb", "cancel"]),
            sorted(fields()))

    def test_the_dialog_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in fields() if "strings." + f not in text))

    def test_the_dialog_takes_the_value_with_a_default(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("strings: HardwareTransportStrings = HardwareTransportStrings())", text)

    def test_the_availability_pairs_stay_four_fields(self):
        for field in ("nfcAvailable", "nfcUnavailable", "usbAvailable", "usbUnavailable"):
            self.assertIn("val %s: String" % field, STRINGS.read_text(encoding="utf-8"))
        self.assertIn("strings.nfcAvailable else strings.nfcUnavailable",
                      DIALOG.read_text(encoding="utf-8"))

    def test_android_has_no_face_and_does_not_build_the_value(self):
        self.assertEqual([], sorted(p.name for p in APP_SOURCES.rglob("AndroidHardwareTransportStrings.kt")))
        for path in APP_SOURCES.rglob("*.kt"):
            self.assertNotIn("HardwareTransportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording; Android's prompt is native" % path)

    def test_the_ios_host_takes_the_defaults(self):
        host = IOS_HOST.read_text(encoding="utf-8")
        self.assertIn("HardwareSurface.Transport(busy = busy, error = hardwareError", host)
        self.assertNotIn("HardwareTransportStrings(", host)


if __name__ == "__main__":
    unittest.main()
