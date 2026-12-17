"""The shared artwork picker takes its words from the host, and its callers forward them.

The picker is embedded in the manual-entry, password and both email forms, so its chrome is on screen
whenever someone picks artwork: the search field, the "default uses a letter tile" note, the empty-result
line, the "(selected)" marker and the back action. Nine names now live in `SharedThumbnailPickerStrings`,
with `AndroidSharedThumbnailPickerStrings` behind them.

Three things this guard pins:

* **the `(selected)` marker is a formatter**, not a suffix glued onto the name in code — a language may put
  the marker before the noun, after it, or express it with a different word;
* **the embedding dialogs forward the value**: `EmailEditDialog`, `EmailEntryDialog`, `ManualEntryDialog` and
  `PasswordEntryDialog` each take `pickerStrings` and pass it to `ThumbnailPicker`, and the shared vault view host
  passes one value to all four. Without that the picker would be translated inside a form that is not;
* **the `:ui` adapter no longer says "Cancel"**: its standalone dialog takes the value and uses
  `strings.close` for the dismiss button.

What this does not prove: no Android build, no device. Nothing renders the picker, so the 240 dp list and the
search field are unmeasured in any locale, and the iOS host still takes the English defaults.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedThumbnailPickerStrings.kt"
CONTENT = VAULT / "SharedThumbnailPickerDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedThumbnailPickerStrings.kt"
ADAPTER = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ThumbnailPicker.kt"
EMBEDDERS = ("EmailEditDialog", "EmailEntryDialog", "ManualEntryDialog", "PasswordEntryDialog")
HOST_VIEW = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
ACTIVITY = read_main_activity()
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val "):
            names.add(line[4:line.index(":")])
    return names


def mapped():
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ name ->\s*res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class SharedThumbnailPickerStringsParityTest(unittest.TestCase):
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

    def test_the_selected_marker_is_a_formatter(self):
        self.assertIn("selectedName = { name -> res.getString(R.string.%s, name)"
                      % mapped()["selectedName"], MAPPER.read_text(encoding="utf-8"))
        self.assertIn("%1$s", resources()[mapped()["selectedName"]])
        self.assertIn("strings.selectedName(name)", CONTENT.read_text(encoding="utf-8"))
        self.assertNotIn('" (selected)"', CONTENT.read_text(encoding="utf-8"))

    def test_the_dismiss_button_has_its_own_name(self):
        # The shared default is "Close"; the standalone adapter used to hard-code "Cancel". A face that
        # borrowed compose_cancel would silently change the shared default's meaning on Android only.
        self.assertEqual("compose_close", mapped()["close"])


class SharedThumbnailPickerWiringTest(unittest.TestCase):
    def test_the_embedded_picker_has_no_visible_literal(self):
        text = CONTENT.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_the_embedding_dialogs_forward_the_value(self):
        for name in EMBEDDERS:
            path = ROOT / ("ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/"
                           + name + ".kt")
            text = path.read_text(encoding="utf-8")
            self.assertIn("pickerStrings: SharedThumbnailPickerStrings", text, name)
            if name in ("ManualEntryDialog", "EmailEntryDialog", "PasswordEntryDialog", "EmailEditDialog"):
                self.assertIn("pickerStrings = pickerStrings", text)
                filename = "EmailEditorSurface.kt" if name == "EmailEditDialog" else "EntryEditorSurface.kt"
                common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault" / filename).read_text()
                self.assertIn("SharedThumbnailPickerContent(", common)
                self.assertIn("strings = surface.pickerStrings", common)
            else:
                self.assertIn("strings = pickerStrings", text, name)

    def test_the_host_view_passes_one_value_to_all_of_them(self):
        host = HOST_VIEW.read_text(encoding="utf-8")
        self.assertIn("private val pickerStrings: SharedThumbnailPickerStrings", host)
        # Four forms plus the password-creation form, which drew the picker with the shared English
        # defaults until `test_android_strings_handoff.py` named it.
        self.assertEqual(5, host.count("pickerStrings = pickerStrings"))
        self.assertIn("pickerStrings = AndroidSharedThumbnailPickerStrings.of(this)",
                      ACTIVITY)

    def test_the_adapter_no_longer_hard_codes_cancel(self):
        text = ADAPTER.read_text(encoding="utf-8")
        self.assertNotIn('dismissLabel = "Cancel"', text)
        self.assertIn("dismissLabel = strings.close", text)


if __name__ == "__main__":
    unittest.main()
