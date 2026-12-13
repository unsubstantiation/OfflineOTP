"""Cache scope and single-platform packaging regressions; no Apple SDK required."""
import importlib.util
from pathlib import Path
import plistlib
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


def load(name):
    spec = importlib.util.spec_from_file_location(name.replace('-', '_'), ROOT / 'scripts/ios' / (name + '.py'))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class AppleFrameworkCacheTest(unittest.TestCase):
    def test_input_scope_tracks_production_not_android_or_test_changes(self):
        key = load('framework-cache-key')
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            included = ('build.gradle', 'settings.gradle', 'gradle.properties',
                        'gradle/wrapper/gradle-wrapper.properties', 'gradle/libs.versions.toml',
                        'ui-foundation/build.gradle',
                        'ui-foundation/src/commonMain/composeResources/font/Inter.ttf',
                        'ui-foundation/src/iosMain/Host.kt',
                        'ui-contract/src/commonMain/Contract.kt',
                        'shared-domain/src/iosMain/Native.kt',
                        'shared-domain/src/commonMain/Domain.kt')
            excluded = ('ui/src/androidMain/Host.kt', 'scripts/kotlin-sandbox/Checks.kt',
                        'shared-domain/src/commonTest/DomainTest.kt',
                        'shared-domain/src/iosTest/NativeTest.kt',
                        'ui-contract/src/androidMain/Android.kt',
                        'docs/example.md', 'buildSrc/build/generated.kt')
            for name in included + excluded:
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(name)
            inputs = {p.relative_to(root).as_posix() for p in key.input_files(root)}
            for name in included:
                self.assertIn(name, inputs)
            for name in excluded:
                self.assertNotIn(name, inputs)

    def test_digest_includes_toolchain_and_mode_not_only_source(self):
        source = (ROOT / 'scripts/ios/framework-cache-key.py').read_text()
        for required in ('platform.machine()', "['xcodebuild', '-version']",
                         "'--show-sdk-version'", "['java', '-version']", 'args.mode'):
            self.assertIn(required, source)

    def test_complete_cache_requires_correct_platform_architecture_and_headers(self):
        check = load('check-ci-framework')
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory) / 'Presentation.xcframework'
            framework = root / 'ios-arm64' / 'OfflineOTPPresentation.framework'
            framework.mkdir(parents=True)
            library = dict(LibraryIdentifier='ios-arm64', LibraryPath='OfflineOTPPresentation.framework',
                           SupportedArchitectures=['arm64'], SupportedPlatform='ios')
            def write():
                (root / 'Info.plist').write_bytes(plistlib.dumps({'AvailableLibraries': [library]}))
            write()
            self.assertFalse(check.usable(root, 'device-release'))
            for name in ('OfflineOTPPresentation', 'Info.plist', 'Headers/OfflineOTPPresentation.h',
                         'Modules/module.modulemap'):
                path = framework / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('synthetic')
            self.assertTrue(check.usable(root, 'device-release'))
            self.assertFalse(check.usable(root, 'simulator-debug'))
            library['SupportedPlatformVariant'] = 'simulator'
            write()
            self.assertTrue(check.usable(root, 'simulator-debug'))
            self.assertFalse(check.usable(root, 'device-release'))
            library['SupportedArchitectures'] = ['x86_64']
            write()
            self.assertFalse(check.usable(root, 'simulator-debug'))
            (root / 'Info.plist').write_bytes(b'not a plist')
            self.assertFalse(check.usable(root, 'simulator-debug'))

    def test_only_one_platform_link_is_selected_and_timings_are_retained(self):
        builder = (ROOT / 'scripts/ios/build-ci-framework.sh').read_text()
        self.assertIn('device-release) task=linkReleaseFrameworkIosArm64', builder)
        self.assertIn('simulator-debug) task=linkDebugFrameworkIosSimulatorArm64', builder)
        self.assertNotIn('assembleOfflineOTPPresentationReleaseXCFramework', builder)
        self.assertIn('--build-cache --info --profile', builder)
        self.assertIn('test "$result" = \'usable=true\'', builder)
        for workflow in ('ios.yml', 'ios-simulator.yml'):
            source = (ROOT / '.github/workflows' / workflow).read_text()
            self.assertIn('build/reports/profile', source)
            self.assertIn('cache-read-only: false', source)
            self.assertNotIn('save-always: true', source)
            self.assertIn('name: Save the Kotlin/Native toolchain', source)
            self.assertIn("steps.framework-build.outcome == 'success'", source)
            self.assertIn('${{ steps.konan-restore.outputs.cache-primary-key }}', source)
            self.assertNotIn('continue-on-error:', source)
