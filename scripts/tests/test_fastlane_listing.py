"""The fastlane store listing is pinned in the state `fastlane/README.md` records
(eleventh-pass audit, finding 6).

The listing is openly stale (legacy screenshots, no text metadata, `en-US` only) and is recorded
as such in `fastlane/README.md`. Until a real refresh replaces the screenshots and adds copy from a
running build, this guard holds the listing at exactly its inventoried state so that:

* no file appears in the listing unreviewed (a screenshot with new branding is a deliberate
  release action, and it moves this guard in the same commit);
* no file disappears silently (the store ships its only imagery from this tree);
* the five screenshots keep the exact bytes the README's "known-stale" section describes.
"""
import hashlib
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FASTLANE = ROOT / "fastlane"
README = FASTLANE / "README.md"

FEATURE_GRAPHIC = "fastlane/metadata/android/en-US/images/featureGraphic.png"
ICON = "fastlane/metadata/android/en-US/images/icon.png"

SCREENSHOT_SHA256 = {
    "fastlane/metadata/android/en-US/images/sevenInchScreenshots/00_main_activity.png":
        "4fbf41dd006f8a3a234bccf363a3251d8eff55f6d978c1d6e1adaee369bf6481",
    "fastlane/metadata/android/en-US/images/sevenInchScreenshots/01_settings_activity.png":
        "f001e060153ad686a2f1f51744e0bc814b9fcf5815b9821a717d99094b354c2c",
    "fastlane/metadata/android/en-US/images/sevenInchScreenshots/02_backup_activity.png":
        "960c5230dbc1cfea97df91ce1908b62991059b6576be34f7d3b1da8463eb34d8",
    "fastlane/metadata/android/en-US/images/sevenInchScreenshots/03_main_activity_dark.png":
        "a0dd42d284aedc664d974ee7f971ac004dbfc3a110b60e228cf1f9e6b9a53e81",
    "fastlane/metadata/android/en-US/images/sevenInchScreenshots/04_main_activity_black.png":
        "cf8130ba4a0cc5d025d272abfcd6ce6863d05b4c6967c7ae26ac257551e074c6",
}

FEATURE_GRAPHIC_SHA256 = "d6e9485ac2bc3e451a20019c1ad90a05b305521e5d8a5f1ae386b3ff2b47db81"
ICON_SHA256 = "ead225516f6d17d6169c9a546b912520fdce2338bcd85cca591a5b318062b032"

EXPECTED_FILES = tuple(sorted([README.relative_to(ROOT).as_posix()]
                              + [FEATURE_GRAPHIC, ICON]
                              + list(SCREENSHOT_SHA256)))


class FastlaneListingTest(unittest.TestCase):
    def test_the_listing_contains_exactly_the_inventoried_files(self):
        actual = tuple(sorted(p.relative_to(ROOT).as_posix() for p in FASTLANE.rglob("*") if p.is_file()))
        self.assertEqual(EXPECTED_FILES, actual,
                         "the store listing changed; refresh fastlane/README.md and this guard deliberately")

    def test_the_known_stale_screenshots_are_pinned(self):
        for relative, digest in SCREENSHOT_SHA256.items():
            self.assertEqual(digest, hashlib.sha256((ROOT / relative).read_bytes()).hexdigest(),
                             f"{relative} changed; refresh the listing and this pin deliberately")

    def test_the_current_artwork_is_pinned(self):
        self.assertEqual(FEATURE_GRAPHIC_SHA256,
                         hashlib.sha256((ROOT / FEATURE_GRAPHIC).read_bytes()).hexdigest())
        self.assertEqual(ICON_SHA256, hashlib.sha256((ROOT / ICON).read_bytes()).hexdigest())

    def test_the_record_names_the_stale_pieces(self):
        text = README.read_text(encoding="utf-8")
        for expected in ("Known-stale", "Known-missing: all text metadata", "en-US"):
            self.assertIn(expected, text)


if __name__ == "__main__":
    unittest.main()
