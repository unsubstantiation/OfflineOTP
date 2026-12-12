"""Static-framework resource staging is deterministic and does not leave stale payloads."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('ios_resources', ROOT / 'scripts/ios/stage-compose-resources.py')
resources = importlib.util.module_from_spec(spec)
spec.loader.exec_module(resources)


class IosComposeResourceStagingTest(unittest.TestCase):
    def test_real_tree_is_current_and_framework_build_stages_it(self):
        self.assertEqual([], resources.stage(check=True))
        build = (ROOT / 'scripts/ios/build-compose-framework.sh').read_text()
        self.assertLess(build.index('python3 scripts/ios/stage-compose-resources.py'), build.index('./gradlew'))

    def test_staging_repairs_missing_changed_extra_files_and_is_idempotent(self):
        with tempfile.TemporaryDirectory() as tmp:
            source, target = Path(tmp) / 'source', Path(tmp) / 'target'
            (source / 'font').mkdir(parents=True)
            (source / 'files').mkdir()
            (source / 'font/inter.ttf').write_bytes(b'canonical-font')
            (source / 'files/license.txt').write_bytes(b'license')
            self.assertEqual(['files/license.txt', 'font/inter.ttf'], resources.stage(source, target, check=True))
            self.assertFalse(target.exists(), 'check must not mutate')
            resources.stage(source, target)
            self.assertEqual([], resources.stage(source, target, check=True))
            (target / 'font/inter.ttf').write_bytes(b'stale')
            (target / 'retired').mkdir()
            (target / 'retired/extra.ttf').write_bytes(b'unused')
            (target / 'files/license.txt').unlink()
            self.assertEqual(['files/license.txt', 'font/inter.ttf', 'retired/extra.ttf'], resources.stage(source, target, check=True))
            resources.stage(source, target)
            self.assertFalse((target / 'retired').exists())
            self.assertEqual([], resources.stage(source, target))
            self.assertEqual(b'canonical-font', (target / 'font/inter.ttf').read_bytes())

    def test_missing_canonical_fonts_fail_before_deleting_staged_files(self):
        with tempfile.TemporaryDirectory() as tmp:
            source, target = Path(tmp) / 'source', Path(tmp) / 'target'
            source.mkdir(); target.mkdir()
            (target / 'keep.ttf').write_bytes(b'keep')
            with self.assertRaises(ValueError):
                resources.stage(source, target)
            self.assertEqual(b'keep', (target / 'keep.ttf').read_bytes())
