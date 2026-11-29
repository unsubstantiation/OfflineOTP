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
        # Keep the golden files in their authoritative locations, not duplicated in shared-domain.
        golden = ROOT / 'desktop/src/test/resources/golden'
        for name in ['portable-entry-documents.json', 'portable-entry-metadata.json',
                     'entry-extension-fields.json', 'secrets.dat', 'argon2id-secrets.dat',
                     'expected-vault.json']:
            self.assertTrue((golden / name).is_file(), name)
        self.assertTrue((ROOT / 'ios/Tests/OfflineOTPKitTests/Fixtures/token-vectors.json').is_file())
