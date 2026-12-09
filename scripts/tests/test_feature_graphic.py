"""The feature-graphic banner's two halves must keep agreeing (tenth-pass audit, finding 8).

`assets/feature_graphic.png` is composited by `generate_icons.py` (white panel, approved
master pasted at 60,123); `assets/feature_graphic.svg` is the editable master the store
listing banner was typeset from. They are two halves of one asset maintained by one
script, and nothing compiled by Gradle or read by fastlane compares them — so this guard
pins what can be pinned from the standard library alone:

* the SVG's canvas, image placement and labels are exactly what the PNG composite is
  built to match (text positions 60/123/254/254, 1024x500 canvas, the three labels);
* the SVG's embedded bitmap is still the approved master shape (IHDR 1254x1254 PNG) and
  its SHA-256 has not moved — regenerating from a new master is a deliberate change that
  must update this pin in the same commit, the same convention as `test_inter_font.py`;
* the PNG is 1024x500 RGB and byte-identical to the fastlane listing copy (the same
  equivalence `test_documentation_accuracy.py` pins — repeated here so this file is the
  banner's one guard).

`generate_icons.py --check` (Pillow) is the stronger pixel-level gate; this is the
no-dependency floor that runs everywhere the suite runs.
"""
import hashlib
import re
import struct
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SVG = ROOT / "assets/feature_graphic.svg"
PNG = ROOT / "assets/feature_graphic.png"
FASTLANE = ROOT / "fastlane/metadata/android/en-US/images/featureGraphic.png"
EMBED_SHA256 = "ef0754d081ee81961ea1ec9b86b994918fc9a5048f3938062a6513cca62cbc5d"
LABELS = ("OfflineOTP", "Offline two-factor", "authentication for Android")


def ihdr(path: Path):
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", f"{path} is not a PNG"
    _length, kind = struct.unpack(">I4s", data[8:16])
    assert kind == b"IHDR"
    width, height, depth, color = struct.unpack(">IIBB", data[16:26])
    return width, height, depth, color


class FeatureGraphicAgreementTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.svg = SVG.read_text(encoding="utf-8")

    def test_svg_canvas_is_the_png_canvas(self):
        root = re.search(r'<svg[^>]*width="(\d+)"[^>]*height="(\d+)"[^>]*viewBox="([^"]+)"', self.svg)
        self.assertIsNotNone(root, "the SVG lost its canvas declaration")
        self.assertEqual(("1024", "500", "0 0 1024 500"), root.groups())

    def test_svg_background_rect_stays_white(self):
        self.assertRegex(self.svg, r'<rect width="1024" height="500" fill="#ffffff"/>')

    def test_svg_image_placement_matches_the_composite(self):
        image = re.search(r'<image[^>]*x="(\d+)"[^>]*y="(\d+)"[^>]*width="(\d+)"[^>]*height="(\d+)"', self.svg)
        self.assertIsNotNone(image, "the SVG no longer carries the pasted art")
        self.assertEqual(("60", "123", "254", "254"), image.groups())

    def test_svg_labels_are_the_agreed_set(self):
        labels = tuple(re.findall(r"<text[^>]*>([^<]+)</text>", self.svg))
        self.assertEqual(LABELS, labels)
        self.assertNotIn("open source", self.svg.lower())

    def test_svg_embedded_bitmap_is_the_approved_master(self):
        match = re.search(r'href="data:image/png;base64,([A-Za-z0-9+/=\n]+)"', self.svg)
        self.assertIsNotNone(match, "the SVG carries no embedded bitmap anymore")
        import base64
        data = base64.b64decode(match.group(1))
        self.assertTrue(data.startswith(b"\x89PNG\r\n\x1a\n"))
        width, height, _depth, _color = ihdr_bytes(data)
        self.assertEqual((1254, 1254), (width, height), "the embed is not the approved master")
        self.assertEqual(EMBED_SHA256, hashlib.sha256(data).hexdigest(),
                        "the embedded bitmap changed; regenerate via scripts/branding/generate_icons.py "
                        "and update this pin in the same change")

    def test_png_agrees_with_the_fastlane_listing(self):
        width, height, _depth, color = ihdr(PNG)
        self.assertEqual((1024, 500), (width, height))
        self.assertEqual(2, color, "the banner PNG is no longer RGB")
        self.assertEqual(hashlib.sha256(PNG.read_bytes()).digest(),
                         hashlib.sha256(FASTLANE.read_bytes()).digest(),
                         "the app banner and the fastlane feature graphic drifted apart")


def ihdr_bytes(data: bytes):
    assert data[:8] == b"\x89PNG\r\n\x1a\n"
    _length, kind = struct.unpack(">I4s", data[8:16])
    assert kind == b"IHDR"
    width, height, depth, color = struct.unpack(">IIBB", data[16:26])
    return width, height, depth, color


if __name__ == "__main__":
    unittest.main()
