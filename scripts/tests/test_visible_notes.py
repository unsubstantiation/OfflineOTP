"""A revealed secure note must be readable in full, on every card the app draws.

Notes are the one entry kind whose content is meant to be read rather than copied out of a dialog, so
the card shows the whole note — wrapped, no truncation, no placeholder — once its details are visible.

These guards used to read the three `component_card_*` layouts and `EntryViewHolder`, the device-suite
copy of the card renderer. P6 retired that renderer, so the same property is now pinned where the note is
actually drawn: the shared Compose card in `ui-foundation`, fed by the portable card content the phone,
the desktop and the iPhone all build from. The rule that replaced the layout assertions is the one the
renderer encoded in code — a note's line count is unbounded while every other revealed value stops at
three lines — and the placeholder name the old card used (`secure_note_hidden`) must stay out of the
catalogues.

What this does not prove: that the card measures and wraps correctly on a device; it reads source.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CARD = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt"
RENDERER = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt"
PORTABLE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt"
STRINGS = ROOT / "app/src/main/res/values/strings_main.xml"


class SharedCardVisibleNoteTest(unittest.TestCase):
    def test_a_note_is_never_clipped_to_the_three_line_detail_budget(self):
        card = CARD.read_text(encoding="utf-8")
        self.assertIn("maxLines = if (isNote) Int.MAX_VALUE else 3", card,
                      "a note body gets no line cap; every other revealed value stops at three lines")
        self.assertIn("text = revealedContent", card)

    def test_the_note_body_is_the_revealed_content_of_a_note_card(self):
        self.assertIn("revealedContent = content.revealedContent, isNote = content.isNote",
                      RENDERER.read_text(encoding="utf-8"))
        portable = PORTABLE.read_text(encoding="utf-8")
        self.assertIn("revealedContent = card.visibleRevealedContent().ifEmpty { null }", portable)
        self.assertIn("isNote = card.isNote", portable)

    def test_the_card_prints_no_placeholder_where_the_note_goes(self):
        for path in (CARD, RENDERER, PORTABLE, STRINGS):
            self.assertNotIn("secure_note_hidden", path.read_text(encoding="utf-8"), path.name)


class DocumentationTest(unittest.TestCase):
    def test_readme_describes_visible_notes(self):
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        section = readme.split("### Secure notes", 1)[1].split("###", 1)[0]
        self.assertIn("in full", section)
        self.assertNotIn("Notes are hidden in the list", section)
        self.assertRegex(section, r"(?i)reveal")


if __name__ == "__main__":
    unittest.main()
