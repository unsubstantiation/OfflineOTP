"""Source-level guards for the tag filter click path.

#994 was a tag filter that stored the decorated row text ("Alpha (3)") instead of the tag itself.
The native drawer is gone: the shared chip bar hands the host a tag from the projection's own list,
and `MainActivity.toggleSharedTag` applies the single-tag rule to it. The item counts still decorate
the chips, so the property worth pinning is unchanged — a filter decision never comes from displayed
text. `Checks.kt` covers the adapter side (`getItem` follows the sorted display order).
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MAIN = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt")


def toggle_body(text):
    start = text.index("private fun toggleSharedTag(tag: String?)")
    end = text.index("\n    }\n", start)
    return text[start:end]


class TagChipClickGuardTest(unittest.TestCase):
    def setUp(self):
        self.text = MAIN.read_text(encoding="utf-8")
        self.toggle = toggle_body(self.text)

    def test_the_clicked_tag_is_the_projection_value(self):
        self.assertIn("onToggleTag = { tag -> toggleSharedTag(tag) }", self.text)
        self.assertIn("if (tag != null && tag !in tags.getTags()) return", self.toggle)

    def test_decorated_chip_text_is_never_parsed_back_into_a_tag(self):
        # The rejected shape read the row's label ("Alpha (3)") back into a tag name.
        self.assertNotIn(".text.toString()", self.text)
        self.assertNotIn("drawerList.onItemClickListener", self.text)
        self.assertNotIn("CheckedTextView", self.text)

    def test_the_toggle_is_still_persisted_and_filtered(self):
        self.assertIn("settings!!.setTagToggle(tag, single || !selected)", self.toggle)
        self.assertIn("tags.setTagState(tag, single || !selected)", self.toggle)
        self.assertIn("adapter?.filterByTags(tags.getActiveTags())", self.toggle)


if __name__ == "__main__":
    unittest.main()
