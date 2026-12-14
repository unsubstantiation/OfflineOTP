"""Retired tag drawer stays absent; deletion still refreshes the entry list."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


class RetiredTagDrawerTest(unittest.TestCase):
    def test_no_drawer_holder_or_refresh_api(self):
        self.assertFalse((APP / "View/TagsAdapter.kt").exists())
        source = (APP / "View/AndroidVaultController.kt").read_text()
        for retired in ("updateTagsFilter(", "getTagCounts(", "getTagsAdapter("):
            self.assertNotIn(retired, source)
        self.assertIn("saveAndRefresh(", source)
