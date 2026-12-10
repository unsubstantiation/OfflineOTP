"""The fastlane store listing pinned to its refreshed state (2026-12-10).

The legacy andOTP-era seven-inch screenshots were removed and the listing gained review-ready text:
`title.txt`, `short_description.txt`, `full_description.txt`. There are deliberately no screenshots in
this tree — capture them from a current build, then pin them here in the same commit.

This guard holds the listing at exactly that state so that:

* no file appears in the listing unreviewed (a screenshot or a locale is a deliberate release action);
* the text obeys Play's metadata limits (title 30, short description 80, full description 4,000) and
  never carries the retired branding;
* the two current artworks keep the exact bytes the README records.
"""
import hashlib
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FASTLANE = ROOT / "fastlane"
README = FASTLANE / "README.md"

FEATURE_GRAPHIC = "fastlane/metadata/android/en-US/images/featureGraphic.png"
ICON = "fastlane/metadata/android/en-US/images/icon.png"
TITLE = "fastlane/metadata/android/en-US/title.txt"
SHORT = "fastlane/metadata/android/en-US/short_description.txt"
FULL = "fastlane/metadata/android/en-US/full_description.txt"

FEATURE_GRAPHIC_SHA256 = "d6e9485ac2bc3e451a20019c1ad90a05b305521e5d8a5f1ae386b3ff2b47db81"
ICON_SHA256 = "ead225516f6d17d6169c9a546b912520fdce2338bcd85cca591a5b318062b032"

EXPECTED_FILES = tuple(sorted([README.relative_to(ROOT).as_posix(), FEATURE_GRAPHIC, ICON, TITLE, SHORT, FULL]))


class FastlaneListingTest(unittest.TestCase):
    def test_the_listing_contains_exactly_the_refreshed_files(self):
        actual = tuple(sorted(p.relative_to(ROOT).as_posix() for p in FASTLANE.rglob("*") if p.is_file()))
        self.assertEqual(EXPECTED_FILES, actual,
                         "the store listing changed; refresh fastlane/README.md and this guard deliberately")

    def test_no_screenshot_is_invented(self):
        screenshots = [p for p in FASTLANE.rglob("*.png") if "sevenInchScreenshots" in p.parts or "phoneScreenshots" in p.parts]
        self.assertEqual([], screenshots,
                         "screenshots must come from a current build and be pinned here, not dropped in silently")

    def test_the_current_artwork_is_pinned(self):
        self.assertEqual(FEATURE_GRAPHIC_SHA256,
                         hashlib.sha256((ROOT / FEATURE_GRAPHIC).read_bytes()).hexdigest())
        self.assertEqual(ICON_SHA256, hashlib.sha256((ROOT / ICON).read_bytes()).hexdigest())

    def test_the_text_obeys_the_store_limits(self):
        title = (ROOT / TITLE).read_text(encoding="utf-8").strip()
        short = (ROOT / SHORT).read_text(encoding="utf-8").strip()
        full = (ROOT / FULL).read_text(encoding="utf-8").strip()
        self.assertLessEqual(len(title), 30, "title exceeds Play's 30-character limit")
        self.assertLessEqual(len(short), 80, "short description exceeds Play's 80-character limit")
        self.assertLessEqual(len(full), 4000, "full description exceeds Play's 4,000-character limit")
        self.assertNotIn("\n", title)
        self.assertNotIn("\n", short)
        self.assertTrue(title, "title is empty")
        self.assertTrue(short, "short description is empty")
        self.assertTrue(full, "full description is empty")

    def test_the_copy_states_what_the_readme_reviews(self):
        full = (ROOT / FULL).read_text(encoding="utf-8").lower()
        for phrase in ("offline", "android", "debian", "windows", "macos",
                       "argon2id", "aes-256-gcm", "backup", "ssh", "note", "password", "email"):
            self.assertIn(phrase, full, f"the full description no longer names {phrase}")

    def test_retired_branding_is_absent(self):
        for path in FASTLANE.rglob("*"):
            if path.is_file() and path.suffix in (".txt", ".md"):
                self.assertIsNone(re.search(r"and\s*otp", path.read_text(encoding="utf-8"), re.I),
                                  f"{path.relative_to(ROOT)} carries the retired branding")

    def test_the_record_matches_the_refresh(self):
        text = README.read_text(encoding="utf-8")
        for expected in ("refreshed", "No screenshots", "en-US"):
            self.assertIn(expected, text)


if __name__ == "__main__":
    unittest.main()
