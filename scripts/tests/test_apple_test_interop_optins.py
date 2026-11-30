"""Source guard for Foundation test interop opt-ins; not native build evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class AppleTestInteropOptInsTest(unittest.TestCase):
    def test_foundation_filesystem_tests_explicitly_opt_in(self):
        directory = ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain'
        for path in directory.glob('*.kt'):
            source = path.read_text()
            if 'NSFileManager' in source:
                with self.subTest(file=path.name):
                    self.assertRegex(source.split('package ', 1)[0],
                                     r'@file:OptIn\([^)]*kotlinx\.cinterop\.ExperimentalForeignApi::class[^)]*\)')
