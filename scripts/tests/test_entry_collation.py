"""One alphabetical order, and the same intent on both sides of the JVM boundary.

The vault sorts by issuer and by label. Two comparators in `:core` set up their own
`Collator.getInstance()` at PRIMARY strength — identical copies — and the iPhone's
`SharedEntryListAdapter.swift` implemented a third answer: it folded case, accents and width away with
`locale: nil` and compared the bytes. So `Åsa` sorted **before** `Zebra` on the iPhone and **after**
it on the phone and the desktop for anyone whose device language is Swedish, and nothing could notice:
the JVM test double pinned `Locale.ROOT`, which is neither what the desktop ran nor what the iPhone
ran.

The intent is now written down once, in `EntryTextPolicy`'s documentation, and both builds implement
it:

* case, accents and width do not reorder anything (a stable sort keeps the source order);
* the *device's* language decides where a letter sorts — `Collator.getInstance()` with no locale on
  the JVM, `Locale.current` in Swift.

These checks fail if a build pins a locale in shipping code, if the iPhone goes back to `locale: nil`,
or if the suite stops asserting the shipping rule.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp"
COLLATION = CORE / "Utilities/TextCollation.kt"
ENTRY_LIST = CORE / "Database/EntryList.kt"
POLICY = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt"
TEST = ROOT / "core/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/SharedEntryListTest.kt"
SWIFT = ROOT / "ios/App/Sources/SharedEntryListAdapter.swift"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def without_comments(text: str) -> str:
    """Code only: the Swift body's comment names the mistake it replaced."""
    return re.sub(r"//[^\n]*", "", text)


class EntryCollationTest(unittest.TestCase):
    def test_the_intent_is_stated_once(self):
        text = read(POLICY)
        self.assertIn("case, accents and width do not reorder anything", text)
        self.assertIn("the device's language decides where a letter sorts", text)
        self.assertIn("Locale.current", text)
        self.assertIn("TextCollation.primary()", text)

    def test_the_jvm_build_uses_one_collator(self):
        text = read(COLLATION)
        self.assertIn("fun primary(): Collator = Collator.getInstance().apply { strength = Collator.PRIMARY }", text)
        # The locale argument is what a build must not decide for the others.
        self.assertIsNone(re.search(r"Collator\.getInstance\(\s*\w", text),
                          "TextCollation pins a locale; the device's is the intent")
        entry_list = read(ENTRY_LIST)
        self.assertNotIn("Collator.getInstance()", entry_list, "a comparator builds its own collator again")
        # Search and ordering are the shared list policy's decisions; the JVM list supplies only
        # the platform text primitives and never reaches around the policy for its own sort rule.
        self.assertIn("EntryListPolicy(", entry_list)
        self.assertIn("TextCollation.entryTextPolicy()", entry_list)
        self.assertNotIn("TextCollation.primary()", entry_list,
                         "the list sorts through the shared policy, not its own collator")
        collation = read(COLLATION)
        self.assertEqual(1, len(re.findall(r"=\s*Collator\.getInstance\(\)", collation)),
                         "the shipping collator is built in exactly one place")
        self.assertIn("fun entryTextPolicy(): EntryTextPolicy", collation)

    def test_no_shipping_source_pins_a_locale_for_sorting(self):
        offenders = []
        for path in sorted(CORE.rglob("*.kt")):
            for number, line in enumerate(read(path).splitlines(), 1):
                if re.search(r"Collator\.getInstance\(\s*(Locale\.|java\.util\.Locale\.)", line):
                    offenders.append(f"{path.relative_to(ROOT).as_posix()}:{number}")
        self.assertEqual([], offenders, "a locale is pinned where the device's is the rule")

    def test_the_iphone_sorts_in_the_devices_language(self):
        text = read(SWIFT)
        start = text.index("func comparePrimary(")
        body = without_comments(text[start:text.index("\n    }", start)])
        self.assertIn("locale: Locale.current", body)
        self.assertNotIn("locale: nil", body, "the iPhone compares without a locale again")
        self.assertNotIn("folding(options:", body, "the iPhone folds accents away and compares bytes again")
        self.assertIn("[.caseInsensitive, .diacriticInsensitive, .widthInsensitive]", body)

    def test_the_suite_asserts_the_shipping_rule(self):
        text = read(TEST)
        self.assertIn("private val primary = TextCollation.primary()", text,
                      "the suite pins a collator the desktop does not run")
        self.assertIn("fun theShippingOrderIsAccentBlindAndLocaleAware()", text)
        self.assertIn('assertEquals(0, primary.compare("apple", "Ápple"))', text)


if __name__ == "__main__":
    unittest.main()
