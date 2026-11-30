"""CI routing guards; these do not prove hosted Maven/Gradle availability."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
INIT = ROOT / 'gradle/ci-maven-mirror.init.gradle'


class CiMavenMirrorTest(unittest.TestCase):
    def test_all_explicit_workflow_gradle_builds_load_the_same_init_script(self):
        commands = []
        for workflow in (ROOT / '.github/workflows').glob('*.yml'):
            text = workflow.read_text()
            self.assertNotIn('~/.gradle/init.d/maven-mirror.gradle', text)
            for line in text.splitlines():
                if re.search(r'(?:\./|\.\\)gradlew(?:\.bat)?\s', line):
                    commands.append((workflow.name, line))
                    self.assertIn('--init-script gradle/ci-maven-mirror.init.gradle', line, workflow.name)
        self.assertGreaterEqual(len(commands), 11)
        self.assertEqual({name for name, _ in commands}, {
            'android.yml', 'compose-desktop-validation.yml', 'debian.yml', 'ios.yml',
            'kotlin-native-ios-validation.yml', 'macos.yml', 'windows.yml'})

    def test_routing_is_early_https_only_and_limited_to_central(self):
        script = INIT.read_text()
        for marker in ['gradle.beforeSettings', 'gradle.projectsLoaded',
                       'settings.pluginManagement.repositories',
                       'settings.dependencyResolutionManagement.repositories',
                       'project.buildscript.repositories', 'project.repositories',
                       'repositories.all { repository ->', 'repository.setUrl(centralMirror)',
                       "source.scheme == 'https'", "source.host in ['repo.maven.apache.org', 'repo1.maven.org']",
                       "source.path in ['/maven2', '/maven2/']"]:
            self.assertIn(marker, script)
        self.assertIn('https://maven-central.storage-download.googleapis.com/maven2/', script)
        self.assertNotIn('allowInsecureProtocol', script)
        self.assertNotIn('verification=off', script)
        self.assertNotIn('trustAll', script)
        self.assertNotIn('https://jitpack.io', script)
        self.assertNotIn('https://dl.google.com', script)


if __name__ == '__main__':
    unittest.main()
