"""Guard the Gradle working directory used by shared JVM corpus tests."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedDomainFixturePathsTest(unittest.TestCase):
    def test_gradle_tests_run_from_repository_root(self):
        source = (ROOT / 'shared-domain/build.gradle').read_text()
        self.assertRegex(source, r'tasks\.withType\(Test\)\.configureEach\s*\{\s*workingDir rootProject\.layout\.projectDirectory\.asFile\s*\}')

    def test_corpus_fixtures_exist_relative_to_repository_root(self):
        # The golden corpus is neutral since Chunk 1: one home for every host, not inside :desktop.
        golden = ROOT / 'corpus/golden'
        for name in ['portable-entry-documents.json', 'portable-entry-metadata.json',
                     'entry-extension-fields.json', 'secrets.dat', 'argon2id-secrets.dat',
                     'expected-vault.json']:
            self.assertTrue((golden / name).is_file(), name)
        self.assertTrue((ROOT / 'ios/Tests/OfflineOTPKitTests/Fixtures/token-vectors.json').is_file())

    def test_no_reference_to_the_old_corpus_location_remains(self):
        # CHANGELOG.md records history as it was; negative assertions (assertNotIn) are
        # legitimate; this file names the old path to search for it.
        stale = []
        for path in ROOT.rglob('*'):
            if not path.is_file():
                continue
            parts = path.parts
            if any(x in parts for x in ('.git', 'build', 'node_modules', '__pycache__', 'reports')):
                continue
            if path.suffix not in {'.kt', '.java', '.swift', '.xml', '.gradle', '.py', '.sh',
                                   '.md', '.yml', '.yaml', '.json', '.txt', '.properties', '.in'}:
                continue
            # Named documents record the migration and necessarily name the old location.
            if path.name == 'CHANGELOG.md' or path == Path(__file__).resolve():
                continue
            if path.as_posix().endswith('docs/shared-codebase-restoration.md'):
                continue
            for line in path.read_text(encoding='utf-8', errors='ignore').splitlines():
                if 'desktop/src/test/resources' in line and 'assertNotIn' not in line:
                    stale.append(f"{path.relative_to(ROOT)}: {line.strip()[:120]}")
                    break
        self.assertEqual([], sorted(stale))


def corpus_files():
    return sorted(path for path in (ROOT / 'corpus/golden').iterdir()
                  if path.is_file() and path.name != 'MANIFEST.sha256')


def manifest_entries():
    rows = {}
    for line in (ROOT / 'corpus/golden/MANIFEST.sha256').read_text(encoding='utf-8').splitlines():
        if not line.strip():
            continue
        digest, name = line.split('  ', 1)
        rows[name] = digest
    return rows


class CorpusManifestTest(unittest.TestCase):
    def test_manifest_lists_every_fixture_exactly_once(self):
        rows = manifest_entries()
        self.assertEqual({path.name for path in corpus_files()}, set(rows))
        self.assertEqual(len(rows), len(set(rows)))

    def test_every_fixture_matches_its_pinned_hash(self):
        import hashlib
        for name, expected in manifest_entries().items():
            actual = hashlib.sha256((ROOT / 'corpus/golden' / name).read_bytes()).hexdigest()
            self.assertEqual(expected, actual, f"corpus/golden/{name} drifted; "
                                               "regenerate the manifest in the same deliberate change")

    def test_every_fixture_has_a_test_witness_in_some_target(self):
        # One corpus, three clients: each fixture must be named by at least one test-bearing
        # surface, or it silently stops pinning anything. README is documentation, not a witness.
        bands = [ROOT / 'desktop/src/test', ROOT / 'shared-domain/src',
                 ROOT / 'app/src/androidTest', ROOT / 'app/src/test', ROOT / 'ios']
        unwitnessed = []
        for path in corpus_files():
            name = path.name
            if name == 'README.md':
                continue
            hits = 0
            for band in bands:
                if not band.exists():
                    continue
                for candidate in band.rglob('*'):
                    if candidate.is_file() and candidate.suffix in {'.kt', '.swift', '.yml', '.py'}:
                        try:
                            if name in candidate.read_text(encoding='utf-8', errors='ignore'):
                                hits += 1
                                break
                        except OSError:
                            pass
            if hits == 0:
                unwitnessed.append(name)
        self.assertEqual([], unwitnessed)
