"""The shared camera capture prompt takes its words from a value, and has no Android face.

`CameraCaptureDialog` is opened by the desktop host when the QR image reader wants one frame; Android's
scanner is a native camera surface, so there is no `AndroidCameraCaptureStrings` and no resource name
behind this value. This is the second value in the migration with that shape (the hardware transport
handoff was the first), and the guard pins it so the difference stays a decision.

`requirements` stays **one** field although it names three platforms: it is one sentence with one remedy,
and splitting it by platform would leave a host holding a fragment it cannot render.

What this does not prove: no desktop window, no device, no camera. Nothing here shows that the three-line
requirements paragraph fits the frame the dialog gets, and the device string is whatever the platform
returns — `/dev/video0` on Linux, a numeric index on macOS, an exact DirectShow name on Windows.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "CameraCaptureStrings.kt"
DIALOG = VAULT / "CameraCaptureDialog.kt"
DESKTOP_HOST = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
APP_SOURCES = ROOT / "app/src/main/kotlin"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and ": String =" in line:
            names.add(line[4:line.index(":")])
    return names


class CameraCaptureStringsTest(unittest.TestCase):
    def test_the_value_covers_the_prompt(self):
        self.assertEqual(sorted(["title", "note", "requirements", "deviceField", "captureAction", "cancel"]),
                         sorted(field_names()))

    def test_the_dialog_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: CameraCaptureStrings = CameraCaptureStrings())",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_three_platform_requirements_stay_one_field(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("val requirements: String", source)
        self.assertIn("Linux:", source)
        self.assertIn("Windows:", source)
        self.assertNotIn("val linuxRequirement", source)

    def test_android_has_no_face_and_the_desktop_is_the_only_host(self):
        self.assertEqual([], sorted(p.name for p in APP_SOURCES.rglob("AndroidCameraCaptureStrings.kt")))
        self.assertEqual([], sorted(str(p) for p in APP_SOURCES.rglob("*.kt")
                                    if "CameraCaptureStrings(" in p.read_text(encoding="utf-8")))
        self.assertIn("UriImportFlowContent(ImportSurface.Uri(", DESKTOP_HOST.read_text(encoding="utf-8"))
        self.assertIn("CameraCaptureRequest(", DESKTOP_HOST.read_text(encoding="utf-8"))
        self.assertIn("CameraCaptureDialog(", (VAULT / "UriImportFlow.kt").read_text())
        self.assertNotIn("CameraCaptureStrings(", DESKTOP_HOST.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
