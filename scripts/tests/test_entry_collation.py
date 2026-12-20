"""One text rule, and the same intent on both sides of the JVM boundary.

The vault used to sort: by issuer and by label, through a `Collator` at PRIMARY strength, with the
device's language deciding where a letter sorts — and the iPhone implemented a second answer that
folded case, accents and width away with `locale: nil`. That ordering had exactly one reader, the
sort menu's alphabetical modes. The menu is deleted and the user orders the list by hand (a drag, or
the arrows on the left of a row), so the collation, its locale questions and the second Swift
implementation went with it.

What is left is the search rule, stated once in `EntryTextPolicy`'s documentation and implemented
twice: a case-blind substring test on the JVM (`String.contains(ignoreCase = true)`, locale
independent) and the same rule over Foundation's `range(of:options:)` on the iPhone. These checks
fail if an alphabetical order is reintroduced, if a build pins a collator, or if a host starts
answering the order question itself.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
COLLATION = CORE / "Utilities/TextCollation.kt"
ENTRY_LIST = CORE / "Database/EntryList.kt"
POLICY = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt"
TEST = ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/SharedEntryListTest.kt"
SWIFT = ROOT / "ios/App/Sources/SharedEntryListAdapter.swift"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def without_comments(text: str) -> str:
    """Code only: the comments explain what was deleted and name it."""
    return re.sub(r"(?s)/\*.*?\*/|//[^\n]*", "", text)


class EntryCollationTest(unittest.TestCase):
    def test_the_search_intent_is_stated_once(self):
        text = read(POLICY)
        self.assertIn("case-blind substring test", text)
        self.assertIn("nothing sorts", text)
        # The order question is answered by the vault, not by a comparison: the policy states that
        # a move is the only thing that changes the row order.
        self.assertIn("fun reorderedIndices(", text)
        self.assertNotIn("comparePrimary", text)
        self.assertNotIn("Collator", text)

    def test_no_build_carries_a_collator(self):
        for path in (COLLATION, ENTRY_LIST):
            text = without_comments(read(path))
            self.assertNotIn("Collator", text, f"{path.name} still builds a collator")
            self.assertNotIn("java.text", text, f"{path.name} still imports a collator")
        collation = without_comments(read(COLLATION))
        self.assertIn("fun entryTextPolicy(): EntryTextPolicy", collation)
        self.assertEqual(1, collation.count("override fun contains("))
        # Nothing may pin, inherit or ask a locale: there is no order for a language to decide.
        offenders = []
        for path in sorted(CORE.rglob("*.kt")):
            for number, line in enumerate(read(path).splitlines(), 1):
                if re.search(r"Collator\.getInstance\(", line):
                    offenders.append(f"{path.relative_to(ROOT).as_posix()}:{number}")
        self.assertEqual([], offenders, "a sorting collator came back into :jvm-adapters")

    def test_the_list_uses_the_shared_policy_only(self):
        entry_list = read(ENTRY_LIST)
        self.assertIn("EntryListPolicy(", entry_list)
        self.assertIn("TextCollation.entryTextPolicy()", entry_list)
        for gone in ("sortEntries", "getEntriesSorted", "SortMode"):
            self.assertNotIn(gone, entry_list, f"the list still carries its own order: {gone}")

    def test_the_iphone_keeps_only_the_search_rule(self):
        body = without_comments(read(SWIFT))
        self.assertNotIn("comparePrimary", body, "the iPhone answers the order question again")
        # `locale: nil` stays on purpose: the search is a case-blind substring test that no
        # language may reinterpret. What must not come back is an ordering comparison.
        self.assertNotIn("Locale.current", body)
        self.assertNotIn("diacriticInsensitive", body, "the iPhone folds accents for an order again")
        self.assertNotIn("CompareOptions", body)
        self.assertEqual(1, body.count("func contains(haystack: String, needle: String) -> Bool"))

    def test_the_suite_asserts_the_shipping_rule(self):
        text = read(TEST)
        self.assertIn("private val policy = EntryListPolicy(TextCollation.entryTextPolicy())", text,
                      "the suite tests a policy the clients do not run")
        self.assertIn("fun theStoredOrderIsTheOnlyOrder()", text)
        self.assertIn("fun aMoveIsTheOnlyWayAStoredOrderChanges()", text)
        self.assertIn("fun theSearchIsCaseBlindAndLocaleIndependent()", text)
        for gone in ("TextCollation.primary()", "comparePrimary", "sort = \"LABEL\""):
            self.assertNotIn(gone, text, f"the suite still exercises a deleted order: {gone}")


if __name__ == "__main__":
    unittest.main()
