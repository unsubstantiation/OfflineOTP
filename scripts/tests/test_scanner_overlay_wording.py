"""The camera overlay's one word comes from a value, not from the file that draws it.

`ScannerControlsViewController` drew `ForestTextAction("Cancel", …)` — an English literal in the only
chrome the app paints over the iPhone's VisionKit camera surface. It had no translation to borrow and
nothing in the tree could notice, because the word is not one of the `compose_*` names and the file is
not compiled by the Kotlin sandbox. `CameraCaptureStrings` already carries a `cancel`; the overlay now
takes that value, so a host that can translate has somewhere to put the translation.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCANNER = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ScannerControlsViewController.kt"
SHARED = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedScannerControls.kt"
STRINGS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CameraCaptureStrings.kt"


class ScannerOverlayWordingTest(unittest.TestCase):
    def test_the_overlay_takes_its_word(self):
        text = SCANNER.read_text(encoding="utf-8")
        self.assertIn("private val strings: CameraCaptureStrings", text)
        self.assertIn("SharedScannerControls(strings = strings,", text)
        self.assertIn("ForestTextAction(strings.cancel,", SHARED.read_text())
        self.assertNotIn('"Cancel"', text, "the overlay must not spell its action in English")

    def test_the_app_can_construct_it_from_swift(self):
        """A defaulted parameter is not a no-argument initializer across the Kotlin/Native boundary.

        `ScannerControlsPresentation()` in `QrCameraScanner.swift` is what the app writes, and the
        constructor that makes it compile has to exist for real — Kotlin's default arguments are not
        exported to Swift, so with only a default the app target failed to build.
        """
        text = SCANNER.read_text(encoding="utf-8")
        self.assertIn("constructor() : this(CameraCaptureStrings())", text)
        app = (ROOT / "ios/App/Sources/QrCameraScanner.swift").read_text(encoding="utf-8")
        self.assertIn("ScannerControlsPresentation()", app)

    def test_the_value_still_names_the_word(self):
        text = STRINGS.read_text(encoding="utf-8")
        self.assertIn("val cancel: String = \"Cancel\"", text)

    def test_the_overlay_inset_is_named_once(self):
        text = SHARED.read_text(encoding="utf-8")
        self.assertNotIn("Row(", SCANNER.read_text())
        swift = (ROOT / "ios/App/Sources/QrCameraScanner.swift").read_text()
        self.assertNotIn("constant: 12", swift)
        self.assertNotIn("equalToConstant: 120", swift)
        self.assertIn("CGFloat(controls.preferredHeightDp)", swift)
        self.assertIn("INSET_DP = 8", text)
        self.assertNotIn("padding(8.dp)", text)


if __name__ == "__main__":
    unittest.main()
