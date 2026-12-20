"""The shared enrollment prompt takes its words from a value — and was invisible to the census.

`HardwareEnrollmentDialog` is the shape the wide count cannot see: every message was already a *parameter*
with an English default, so `Text("…")` matched nothing and the file had no entry in the work list. On the
desktop it was English all the same, because the desktop host passes none of those parameters.

The fix keeps the parameters — Android passes its own translated labels — and makes each nullable, where
`null` means "use the value". One parameter needs more than that: the Android host deliberately **hides**
the secondary warning, and `null` cannot mean both "hide" and "use the default", so `hideSecondaryWarning`
is a flag of its own. The guard fails if that distinction is lost, because losing it would silently show
Android a warning it decided not to show.

What this does not prove: no desktop window, no Android build, no key. The two status lines the desktop host
used to compute after enrollment live in `ComposeMain.kt` too, but they read the shared catalogue now
(`VaultHardwareStrings.enrollDone` / `enrollUncertain`), like every other build.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
STRINGS = UNLOCK / "HardwareEnrollmentStrings.kt"
DIALOG = UNLOCK / "HardwareEnrollmentDialog.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
DESKTOP_HOST = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"

LITERAL = re.compile(r'(?:Text|TextButton|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and ": String =" in line:
            names.add(line[4:line.index(":")])
    return names


class HardwareEnrollmentStringsTest(unittest.TestCase):
    def test_the_value_covers_the_prompt(self):
        self.assertEqual(sorted(["title", "primaryWarning", "secondaryWarning", "pinLabel", "busyLabel",
                                 "submitLabel", "cancelLabel", "doneLabel"]), sorted(field_names()))

    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_message_falls_back_to_the_value(self):
        text = DIALOG.read_text(encoding="utf-8")
        for field in field_names():
            self.assertIn("strings." + field, text)

    def test_the_overrides_are_nullable_and_named(self):
        text = DIALOG.read_text(encoding="utf-8")
        for param in ("title", "primaryWarning", "pinLabel", "busyLabel", "submitLabel", "cancelLabel",
                      "doneLabel"):
            self.assertIn("%s: String? = null" % param, text)

    def test_hiding_the_secondary_warning_is_a_flag_not_a_null(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("hideSecondaryWarning: Boolean = false", text)
        self.assertIn("hideSecondaryWarning -> null", text)
        consent = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedHardwareConsentFlow.kt").read_text(encoding="utf-8")
        self.assertIn("hideSecondaryWarning = true", consent)

    def test_the_desktop_host_still_takes_the_defaults(self):
        host = DESKTOP_HOST.read_text(encoding="utf-8")
        self.assertIn("HardwareSurface.EnrollmentWorkflow(inputKey = owner,", host)
        self.assertNotIn("HardwareEnrollmentStrings(", host)
        owner = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt").read_text()
        self.assertIn("strings: HardwareEnrollmentStrings = HardwareEnrollmentStrings()", owner)
        self.assertIn("strings = surface.strings", owner)


if __name__ == "__main__":
    unittest.main()
