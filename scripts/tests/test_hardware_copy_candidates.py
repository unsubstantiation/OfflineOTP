"""Guards for "an empty copy picker is never shown".

The copy-to-key picker offers the vault entries that can actually be written to a key. Android has
always refused to open it when there are none — `hardware_no_candidates` says no compatible TOTP or HOTP
account exists — while the desktop opened the dialog with an empty list, which offers the user no way
forward and no reason. The desktop now reports the empty case separately from a refusal (closed, locked
or already open) so the host can say the phone's sentence and nothing else.

A guard failure means the desktop started opening an empty picker again, the host stopped saying so, or
the phone's refusal was dropped.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DESKTOP_COPY = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareCopy.kt"
DESKTOP_COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
ANDROID_PAGE = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt"
ANDROID_STRINGS = ROOT / "app/src/main/res/values/strings_hardware.xml"


class HardwareCopyCandidatesGuardTest(unittest.TestCase):
    def setUp(self):
        self.copy = DESKTOP_COPY.read_text()
        self.compose = DESKTOP_COMPOSE.read_text()
        self.android = ANDROID_PAGE.read_text()

    def test_the_desktop_separates_an_empty_candidate_set_from_a_refusal(self):
        self.assertIn("enum class OpenResult { OPENED, NOTHING_TO_COPY, REFUSED }", self.copy)
        open_ = self.copy.split("fun open(): OpenResult", 1)[1].split("fun select(", 1)[0]
        self.assertIn("if (closed || state.isLocked || pending != null) return OpenResult.REFUSED", open_)
        self.assertIn("if (candidates.isEmpty()) return OpenResult.NOTHING_TO_COPY", open_)
        self.assertIn("return OpenResult.OPENED", open_)
        # Nothing may be published before the candidate check: no empty request leaks out.
        self.assertLess(open_.index("candidates.isEmpty()"), open_.index("pending = Request(candidates, state.generation)"))
        self.assertIn("pending = Request(candidates, state.generation); changed()", open_)

    def test_the_desktop_host_reads_the_shared_catalogue_for_the_phone_sentence(self):
        # The sentence lives in VaultHardwareStrings.seedNoCandidates; the Android face is
        # `hardware_no_candidates`, pinned to the catalogue byte for byte by test_hardware_oath_wording.py.
        self.assertIn("if (hardwareCopy.open() == DesktopHardwareCopy.OpenResult.NOTHING_TO_COPY)", self.compose)
        self.assertIn("copyNotice = VaultSentences.hardware.seedNoCandidates", self.compose)

    def test_the_phone_still_refuses_an_empty_picker(self):
        self.assertIn("if (candidates.isEmpty())", self.android)
        self.assertIn("R.string.hardware_no_candidates", self.android)
        strings = ANDROID_STRINGS.read_text()
        self.assertIn('name="hardware_no_candidates"', strings)
        self.assertIn("No compatible TOTP or HOTP accounts", strings)


if __name__ == "__main__":
    unittest.main()
