"""The shared OTP-URI import prompt takes its words from the host.

`UriImportDialog` is opened from the vault's add menu on Android (`UriImportComposeView`), so every message
on it is translated. `:ui-foundation` cannot import `:ui-model`, so the messages sit beside the dialog as
`UriImportStrings` and Android resolves them from `compose_uri_import_*`.

These guards keep the mapping whole and the literals out:

* every field of `UriImportStrings` is mapped on Android, every mapped resource exists, and each reads the
  same in English as the default;
* the dialog contains no visible literal and references every field;
* the pairs that look like one message stay two fields: the allowed/excluded states of the issuer toggle,
  the camera and image failures, and the two "busy" lines. A translator has to be able to give each its
  own grammar, and the guard fails if someone collapses them;
* the Android host view forwards a value and `MainActivity` resolves one, and no other Android source
  builds the value by hand.

What this does not prove: no Android build, no device. The wording is checked as text and as resource
names; the desktop and the Kotlin/Native host render the defaults, and nothing shows the long camera
failure message fits on a phone.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "UriImportStrings.kt"
DIALOG = VAULT / "UriImportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidUriImportStrings.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def fields():
    return set(re.findall(r'val (\w+): String', STRINGS.read_text(encoding="utf-8")))


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)\)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class UriImportStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(fields()), sorted(mapped()),
                         "a field was added to UriImportStrings without a resource")

    def test_every_mapped_resource_exists(self):
        res = resources()
        for field, name in sorted(mapped().items()):
            self.assertIn(name, res, "%s maps to R.string.%s, which no values file defines"
                          % (field, name))

    def test_the_english_text_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        for field, name in mapped().items():
            self.assertEqual(defaults[field], res[name], field)

    def test_the_look_alike_pairs_stay_separate(self):
        source = STRINGS.read_text(encoding="utf-8")
        for field in ("allowAdditional", "excludeAdditional", "cameraFailed", "imageFailed",
                      "cameraBusy", "readingImage"):
            self.assertIn("val %s: String" % field, source)


class UriImportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertIn("Text(text = strings.title)", text)
        self.assertIn("strings.cameraBusy else strings.readingImage", text)
        self.assertIn("strings.cameraFailed else strings.imageFailed", text)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        missing = sorted(field for field in fields() if "strings." + field not in text)
        self.assertEqual([], missing, "unused style fields: %s" % missing)

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: UriImportStrings = UriImportStrings()",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_host_view_and_the_activity_resolve_a_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val strings: UriImportStrings", hosts)
        self.assertIn("onDismiss = onDismiss,\n                strings = strings", hosts)
        self.assertIn("strings = AndroidUriImportStrings.of(this)",
                      ACTIVITY.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidUriImportStrings.kt":
                continue
            self.assertNotIn("UriImportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
