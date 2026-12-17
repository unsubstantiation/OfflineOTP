"""Synthetic images only. Never write production vault frames to test output."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

try:
    from PIL import Image
except ImportError:
    Image = None


@unittest.skipIf(Image is None, 'Pillow required for image comparison')
class CompareUiTest(unittest.TestCase):
    def test_capture_sets_must_match_and_tolerance_applies_per_pixel(self):
        with tempfile.TemporaryDirectory() as tmp:
            folders = [Path(tmp) / name for name in ('android', 'desktop', 'ios')]
            for folder in folders:
                folder.mkdir()
                Image.new('RGB', (10, 10), 'white').save(folder / 'vault.png')

            def run():
                script = Path(__file__).resolve().parents[1] / 'compare_ui.py'
                return subprocess.run([sys.executable, str(script), *folders], capture_output=True).returncode

            sample = folders[-1] / 'vault.png'
            frame = Image.new('RGB', (10, 10), (243, 255, 255))
            frame.putpixel((0, 0), (0, 0, 0))
            frame.save(sample)
            self.assertEqual(run(), 0)  # Exactly 1% outside tolerance.
            frame.putpixel((0, 1), (242, 255, 255))
            frame.save(sample)
            self.assertEqual(run(), 1)
            Image.new('RGB', (10, 11), 'white').save(sample)
            self.assertEqual(run(), 1)
            sample.unlink()
            self.assertEqual(run(), 1)
