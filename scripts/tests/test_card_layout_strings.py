"""The shared card-layout settings take their words from the host.

`SharedCardLayoutDialog` is the densest shared settings surface — layout, label display, label size,
token grouping, both tap gestures, the auto-hide delay, the thumbnail size and eight toggles — and every
word of it was English. `:ui-foundation` cannot import `:ui-model`, so the wording is declared beside the
dialog as `SharedCardLayoutStrings` with the English text as the default. The desktop (no resource bundle) and
the Kotlin/Native host render those defaults; **Android does not** — it builds the value in
`AndroidSharedCardLayoutStrings` from its own resources, because this is the dialog the phone opens
from its tools row and its settings page, and until that mapper existed both of those screens drew
every word of it in English.

These guards keep the mapping whole and the literals out:

* the dialog contains no visible literal and references every field;
* the option words are shared, not duplicated: `Default` labels the layout, the label size and the
  grouping, and the tap words label both gesture lists, so a translator is asked once per word;
* the value keeps `:ui-contract`'s normalisation and supplies the words. The contract helpers
  (`PortableCardLayout.thumbnailSizeLabel`, `PortableTapMode.revealTimeoutLabel`) still answer English for
  their other callers, and that is recorded here as remaining work rather than glossed over: if someone
  migrates them, this test fails and the record has to be corrected.

What this does not prove: no Android build, no device, no desktop window. Nothing here shows the sections
fit on a small screen or that a translated option word is shorter than the English one it replaces.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedCardLayoutStrings.kt"
DIALOG = VAULT / "SharedCardLayoutDialog.kt"
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def fields():
    return set(re.findall(r'val (\w+): (?:String|\(\w+\) -> String)',
                          STRINGS.read_text(encoding="utf-8")))


class CardLayoutStringsTest(unittest.TestCase):
    def test_the_value_covers_the_settings(self):
        self.assertGreaterEqual(len(fields()), 35)

    def test_the_value_still_defaults_to_the_english_text(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("data class SharedCardLayoutStrings(", source)
        self.assertIn('val title: String = "Card layout"', source)
        self.assertIn('val defaultOption: String = "Default"', source)

    def test_the_formatters_take_their_numbers_as_a_parameter(self):
        source = STRINGS.read_text(encoding="utf-8")
        for field in ("sp", "dp", "seconds", "selected"):
            self.assertIn("val %s: (" % field, source)

    def test_the_dialog_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{3,}"', text))
        self.assertIn("title = strings.title,", text)
        self.assertIn("strings.selected(label)", text)
        self.assertIn("strings.sp(size)", text)
        self.assertIn("strings.dp(sizeDp)", text)
        self.assertIn("strings.seconds(seconds)", text)
        self.assertIn("strings.stayVisible", text)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        missing = sorted(field for field in fields() if "strings." + field not in text)
        self.assertEqual([], missing, "unused style fields: %s" % missing)

    def test_the_form_takes_the_value_with_a_default(self):
        self.assertIn("strings: SharedCardLayoutStrings = SharedCardLayoutStrings()",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_contract_helpers_still_answer_english(self):
        # Recorded, not fixed: these two live in `:ui-contract`, which other screens also read, so
        # migrating them is its own decision. The dialog composes its own words and leaves the
        # normalisation to these helpers; if they stop answering English, correct this record.
        contract = CONTRACT.read_text(encoding="utf-8")
        self.assertIn('return if (normalized <= 0) "Default" else "$normalized dp"', contract)
        # The reveal-timeout label's words moved to `PortableCardStrings`; the shape stayed here.
        self.assertIn('if (seconds <= 0) PortableCardStrings.current.stayVisible else "${seconds}s"', contract)
        self.assertIn('val stayVisible: String = "Stay visible until hidden"',
                      (CONTRACT.parent / "PortableCardStrings.kt").read_text(encoding="utf-8"))
        dialog = DIALOG.read_text(encoding="utf-8")
        self.assertIn("PortableCardLayout.normalizeThumbnailSizeDp(dpValue)", dialog)
        self.assertNotIn("thumbnailSizeLabel(", dialog)
        self.assertNotIn("revealTimeoutLabel(", dialog)

    def test_only_the_mapper_constructs_the_value(self):
        # A mapper is the one place an Android source may build a shared wording value: it resolves the
        # words from `R.string`. Anywhere else, a constructed value is hand-written English.
        mapper = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedCardLayoutStrings.kt"
        source = mapper.read_text(encoding="utf-8")
        self.assertIn("SharedCardLayoutStrings(", source)
        # Every member is resolved by the mapper, never left to its English default.
        missing = sorted(field for field in fields() if not re.search(r"\b%s\s*=" % field, source))
        self.assertEqual([], missing, "fields the Android mapper leaves English: %s" % missing)
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path == mapper:
                continue
            self.assertNotIn("SharedCardLayoutStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)

    def test_both_android_screens_pass_the_mapper(self):
        from host_sources import read_main_activity
        hosts = {"MainActivity": read_main_activity()}
        hosts["SettingsActivity"] = (
            ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt").read_text(encoding="utf-8")
        for name, activity in hosts.items():
            self.assertIn("strings = AndroidSharedCardLayoutStrings.of(this)", activity,
                          "%s opens the dialog without its words" % name)


if __name__ == "__main__":
    unittest.main()
