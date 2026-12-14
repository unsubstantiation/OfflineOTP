"""Retired tag chip click routing must not return."""
import unittest
from host_sources import read_main_activity


class RetiredTagChipTest(unittest.TestCase):
    def test_no_tag_click_route_or_persistence_remains(self):
        source = read_main_activity()
        for retired in ("toggleSharedTag", "onToggleTag", "setTagToggle", "getActiveTags"):
            self.assertNotIn(retired, source)
