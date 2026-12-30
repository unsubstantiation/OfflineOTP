"""Guard the supported Compose/native target graph; not a Maven/Native build test."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]


class IosTargetMatrixTest(unittest.TestCase):
    def test_all_portable_modules_keep_both_published_arm64_variants(self):
        for module in ('shared-domain', 'ui-contract', 'ui-foundation'):
            with self.subTest(module=module):
                build = (ROOT / module / 'build.gradle').read_text()
                targets = re.findall(r'^\s*(ios\w+)\(\)', build, re.MULTILINE)
                self.assertCountEqual(['iosArm64', 'iosSimulatorArm64'], targets)
                self.assertNotIn('iosX64(', build)
                # Targets must not disappear on Linux/Windows to hide metadata resolution errors.
                declarations = build.split('    // Match the published Compose iOS variants:', 1)[1]
                self.assertRegex(declarations, r'\n    iosArm64\(\)\n    iosSimulatorArm64\(\)')

    def test_native_framework_still_exports_and_packages_all_declared_ios_targets(self):
        build = (ROOT / 'ui-foundation/build.gradle').read_text()
        self.assertIn('targets.withType(org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget).configureEach', build)
        self.assertIn('presentationFramework.add(delegate)', build)
        self.assertIn("export rootProject.dependencies.project(':ui-contract')", build)
        self.assertIn("export rootProject.dependencies.project(':shared-domain')", build)
        script = (ROOT / 'scripts/ios/build-compose-framework.sh').read_text()
        self.assertIn('./gradlew :ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework', script)
        self.assertIn('./gradlew :ui-foundation:linkReleaseFrameworkIosSimulatorArm64', script)
        self.assertIn('xcodebuild -create-xcframework', script)
        self.assertNotIn(' -x ', script)
        self.assertNotIn('|| true', script)
        self.assertIn('Missing Compose framework:', script)

    def test_compose_libraries_remain_in_common_main(self):
        build = (ROOT / 'ui-foundation/build.gradle').read_text()
        dependencies = build.split('commonMain.dependencies {', 1)[1].split('\n        }', 1)[0]
        for coordinate in ('runtime:runtime:1.12.2', 'ui:ui:1.12.2',
                           'foundation:foundation:1.12.2'):
            self.assertIn('org.jetbrains.compose.' + coordinate, dependencies)
        # Material 3 was removed; the shared UI uses its own Forest* widgets on foundation/ui.
        self.assertNotIn('material3', dependencies)
