"""Which layouts production uses, and which only a test does.

R7 pruned 68 unreferenced names and 22 layouts, and left a claim that two layouts were orphaned. That
claim was wrong twice over: `component_frame` and `component_tags` are included from
`activity_container.xml` and `activity_main.xml`, and the layouts that really have no production reader
are the three `component_card_*` ones — the view renderer's card shapes, which stopped being production
code at the Compose cutover and survive only as a copy inside `app/src/androidTest`, kept compiling by
`scripts/kotlin-sandbox/run.sh`.

Deleting them is not a text change. `EntriesCardAdapter` and `EntryViewHolder` are instantiated by
`Checks.kt` and by two instrumentation tests, so removing them means removing device coverage whose only
verifier is a device run this workspace does not have. This guard therefore does the part that can be
done honestly: it names the test-only layouts, one reason each, and fails if the set grows or if a layout
stops being referenced by anything at all. A future chunk that deletes them changes this table and says
in its commit message that CI ran the instrumentation suite.

What this does not prove: that the three layouts still inflate, that the device tests still pass, or that
nothing in `res/values` refers to them. It reads text.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LAYOUTS = ROOT / "app/src/main/res/layout"
PRODUCTION = ROOT / "app/src/main"
TESTS = (ROOT / "app/src/androidTest", ROOT / "scripts/kotlin-sandbox")

# Layouts no production code refers to. Each entry says who does refer to it and why it is still here.
TEST_ONLY = {
    "component_card_compact": "the retired view renderer's card shape; only androidTest and Checks.kt read it",
    "component_card_default": "the retired view renderer's card shape; only androidTest and Checks.kt read it",
    "component_card_full": "the retired view renderer's card shape; only androidTest and Checks.kt read it",
}

REFERENCE = re.compile(r"@layout/(\w+)|R\.layout\.(\w+)")


def references(root):
    """layout name -> files under `root` that name it."""
    found = {}
    for path in list(root.rglob("*.xml")) + list(root.rglob("*.kt")):
        text = path.read_text(encoding="utf-8", errors="replace")
        for match in REFERENCE.finditer(text):
            name = match.group(1) or match.group(2)
            found.setdefault(name, set()).add(path)
    return found


def layout_names():
    return sorted(path.stem for path in LAYOUTS.glob("*.xml"))


class LayoutSurfaceTest(unittest.TestCase):
    def test_every_layout_is_referenced_by_production_or_named_here(self):
        production = references(PRODUCTION)
        unnamed = [name for name in layout_names()
                   if name not in production and name not in TEST_ONLY]
        self.assertEqual([], unnamed,
                         "a layout with no production reader and no reason; delete it or name it")

    def test_no_layout_is_referenced_by_nothing_at_all(self):
        # A named exception still has to be used *somewhere*; otherwise it is a real orphan.
        test_side = references(TESTS[0])
        for name in TEST_ONLY:
            self.assertIn(name, layout_names(), f"{name} no longer exists; drop its entry")
            self.assertTrue(test_side.get(name), f"{name} is named here but no test reads it")

    def test_the_test_only_set_does_not_grow(self):
        production = references(PRODUCTION)
        actual = {name for name in layout_names() if name not in production}
        self.assertEqual(sorted(TEST_ONLY), sorted(actual),
                         "a production-less layout appeared; either delete it or say why here")

    def test_every_entry_says_why(self):
        for name, reason in TEST_ONLY.items():
            self.assertGreaterEqual(len(reason.split()), 5, name)

    def test_the_retired_renderer_stays_out_of_production(self):
        for name in ("EntriesCardAdapter", "EntryViewHolder"):
            self.assertEqual([], [path for path in PRODUCTION.rglob(f"{name}.kt")],
                             f"{name} is production code again; the layouts are not orphaned")


if __name__ == "__main__":
    unittest.main()
