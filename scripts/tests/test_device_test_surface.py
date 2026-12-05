"""Which layouts production uses, and which only a test does.

R7 pruned 68 unreferenced names and 22 layouts, and left a claim that two layouts were orphaned. That
claim was wrong twice over: `component_frame` and `component_tags` are included from
`activity_container.xml` and `activity_main.xml`, and the layouts that really had no production reader
were the three `component_card_*` ones — the view renderer's card shapes, which stopped being production
code at the Compose cutover and survived only as a copy inside `app/src/androidTest`, kept compiling by
`scripts/kotlin-sandbox/run.sh`.

P6 retired that renderer: the card shapes, `EntriesCardAdapter`, `EntryViewHolder` and the drag-and-drop
trio are gone, and the sandbox drives the production controller through `scripts/kotlin-sandbox/Harness.kt`
instead. So the table below is empty, and the guards keep their teeth in the direction that still matters:
a layout must have a production reader, no layout may be kept alive by test code alone, and the renderer
must not come back.

What this does not prove: that every layout still inflates, that the retargeted sandbox checks exercise
the device paths they used to, or that nothing in `res/values` refers to what was deleted. It reads text.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LAYOUTS = ROOT / "app/src/main/res/layout"
APP = ROOT / "app"
PRODUCTION = APP / "src/main"
TESTS = (ROOT / "app/src/androidTest", ROOT / "scripts/kotlin-sandbox")

# Layouts no production code refers to. Each entry says who does refer to it and why it is still here.
# Empty since P6 deleted the three `component_card_*` shapes along with the renderer that inflated them.
TEST_ONLY = {}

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
        # A named exception would still have to be used *somewhere*, otherwise it is a real orphan. The
        # table is empty, so the live version of that rule is: no layout may be kept alive by test code
        # alone -- exactly the shape the retired card renderer had.
        self.assertEqual({}, TEST_ONLY, "the test-only table was meant to empty out with P6")
        production = references(PRODUCTION)
        names = layout_names()
        for root in TESTS:
            for name in references(root):
                self.assertTrue(name not in names or production.get(name),
                                f"{name} is read by test code but not by production")

    def test_the_test_only_set_does_not_grow(self):
        production = references(PRODUCTION)
        actual = {name for name in layout_names() if name not in production}
        self.assertEqual(sorted(TEST_ONLY), sorted(actual),
                         "a production-less layout appeared; either delete it or say why here")

    def test_every_entry_says_why(self):
        for name, reason in TEST_ONLY.items():
            self.assertGreaterEqual(len(reason.split()), 5, name)

    def test_the_retired_renderer_stays_retired(self):
        for name in ("EntriesCardAdapter", "EntryViewHolder", "SimpleDoubleClickListener"):
            self.assertEqual([], [path for path in APP.rglob(f"{name}.kt")],
                             f"{name} came back; the card layouts and their guards went with it")
        self.assertFalse((APP / "src/androidTest/kotlin/com/fairuniversal/offlineotp/View").exists(),
                         "the test-only view package is retired; checks use scripts/kotlin-sandbox/Harness.kt")


if __name__ == "__main__":
    unittest.main()
