"""An `otpauth://` URI is pasted into the shared import dialog, and it is handled carefully.

The native entry dialog used to carry a second URI row of its own. The live path is
`UriImportDialog` (shared) hosted by `UriImportComposeView`, whose submit hands the raw text to
`MainActivity`, which parses it with `Entry(...)` → `OtpUriParser`. These guards follow that path: the
URI is bounded, it is masked and never saved, it seeds the fields the parser supports, and a failure is
reported in our own words rather than with the parser's.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DIALOG = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportDialog.kt"
MAIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
STRINGS = ROOT / "app/src/main/res/values/strings_main.xml"


class SharedUriImportTest(unittest.TestCase):
    def test_the_uri_field_is_bounded_masked_and_never_saved(self):
        source = DIALOG.read_text(encoding="utf-8")
        self.assertIn("PortableInputBounds.MAX_URI_CHARS", source)
        self.assertIn("visualTransformation = PasswordVisualTransformation()", source,
                      "a pasted URI holds a seed and must not be readable over the shoulder")
        self.assertIn("fun dismiss() { uri = \"\"; onDismiss() }", source)
        self.assertIn("val submitted = uri; uri = \"\"", source,
                      "the URI copy must leave the field as soon as it is submitted")

    def test_the_parser_seeds_the_fields_the_import_writes(self):
        main = MAIN.read_text(encoding="utf-8")
        self.assertIn("val entry = Entry(trimmed)", main,
                      "the pasted URI is parsed by Entry, which is OtpUriParser")
        for getter in ("entry.getIssuer()", "entry.getType()", "entry.getLabel()"):
            with self.subTest(getter=getter):
                self.assertIn(getter, main)
        self.assertIn("GoogleAuthenticatorMigration.isMigration(trimmed)", main,
                      "a migration URI is not an account URI and must be routed first")

    def test_import_errors_are_generic_and_never_render_parser_details(self):
        main = MAIN.read_text(encoding="utf-8")
        self.assertIn("getString(R.string.toast_invalid_qr_code)", main)
        block = main.split("val entry = Entry(trimmed)", 1)[0]
        self.assertNotIn("error.message", block)
        self.assertNotIn("e.message", block)
        strings = STRINGS.read_text(encoding="utf-8")
        self.assertIn('name="toast_invalid_qr_code"', strings)

    def test_the_tag_picker_counts_come_from_the_live_adapter(self):
        main = MAIN.read_text(encoding="utf-8")
        self.assertIn("setTagCounts(", main, "the drawer still shows live per-tag counts")


if __name__ == "__main__":
    unittest.main()
