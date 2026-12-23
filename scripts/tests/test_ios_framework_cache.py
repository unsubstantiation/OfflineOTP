"""Keep the cached Release device framework complete and scoped to production inputs."""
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
            excluded = ('ui-foundation/src/androidMain/Host.kt', 'scripts/kotlin-sandbox/Checks.kt',
                        'shared-domain/src/commonTest/DomainTest.kt',
                        'shared-domain/src/iosTest/NativeTest.kt',
                        'ui-contract/src/androidMain/Android.kt',
                        'app/build.gradle',
                        'README.md', 'buildSrc/build/generated.kt')
            for name in included + excluded:
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(name)
            inputs = {p.relative_to(root).as_posix() for p in key.input_files(root)}
            for name in included:
                self.assertIn(name, inputs)
            for name in excluded:
                self.assertNotIn(name, inputs)

    def test_digest_includes_the_device_mode_and_toolchain(self):
        source = (ROOT / 'scripts/ios/framework-cache-key.py').read_text()
        for required in ('platform.machine()', "['xcodebuild', '-version']",
                         "['xcrun', '--sdk', 'iphoneos', '--show-sdk-version']",
                         "['java', '-version']", "'device-release'"):
            self.assertIn(required, source)

    def test_cache_requires_a_complete_arm64_device_framework(self):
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
            self.assertFalse(check.usable(root))
            for name in ('OfflineOTPPresentation', 'Info.plist', 'Headers/OfflineOTPPresentation.h',
                         'Modules/module.modulemap'):
                path = framework / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('synthetic')
            self.assertTrue(check.usable(root))
            library['SupportedPlatformVariant'] = 'simulator'
            write()
            self.assertFalse(check.usable(root))
            library.pop('SupportedPlatformVariant')
            library['SupportedArchitectures'] = ['x86_64']
            write()
            self.assertFalse(check.usable(root))
            (root / 'Info.plist').write_bytes(b'not a plist')
            self.assertFalse(check.usable(root))

    def test_cache_accepts_a_device_slice_among_other_slices(self):
        check = load('check-ci-framework')
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory) / 'Presentation.xcframework'
            device = root / 'ios-arm64' / 'OfflineOTPPresentation.framework'
            simulator = root / 'ios-arm64-simulator' / 'OfflineOTPPresentation.framework'
            for framework in (device, simulator):
                for name in ('OfflineOTPPresentation', 'Info.plist',
                             'Headers/OfflineOTPPresentation.h',
                             'Modules/module.modulemap'):
                    path = framework / name
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text('synthetic')
            libraries = [
                dict(LibraryIdentifier='ios-arm64',
                     LibraryPath='OfflineOTPPresentation.framework',
                     SupportedArchitectures=['arm64'], SupportedPlatform='ios'),
                dict(LibraryIdentifier='ios-arm64-simulator',
                     LibraryPath='OfflineOTPPresentation.framework',
                     SupportedArchitectures=['arm64'], SupportedPlatform='ios',
                     SupportedPlatformVariant='simulator'),
            ]
            (root / 'Info.plist').write_bytes(
                plistlib.dumps({'AvailableLibraries': libraries}))
            self.assertTrue(check.usable(root))
            # A simulator-only XCFramework is not a usable device cache.
            (root / 'Info.plist').write_bytes(
                plistlib.dumps({'AvailableLibraries': libraries[1:]}))
            self.assertFalse(check.usable(root))

    def test_cache_requires_a_complete_arm64_simulator_framework(self):
        check = load('check-ci-framework')
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory) / 'Presentation.xcframework'
            framework = root / 'ios-arm64-simulator' / 'OfflineOTPPresentation.framework'
            framework.mkdir(parents=True)
            library = dict(LibraryIdentifier='ios-arm64-simulator',
                           LibraryPath='OfflineOTPPresentation.framework',
                           SupportedArchitectures=['arm64'], SupportedPlatform='ios',
                           SupportedPlatformVariant='simulator')
            (root / 'Info.plist').write_bytes(
                plistlib.dumps({'AvailableLibraries': [library]}))
            self.assertFalse(check.usable(root, 'simulator'))
            for name in ('OfflineOTPPresentation', 'Info.plist',
                         'Headers/OfflineOTPPresentation.h',
                         'Modules/module.modulemap'):
                path = framework / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('synthetic')
            self.assertTrue(check.usable(root, 'simulator'))
            # A simulator-only XCFramework is not a usable device cache.
            self.assertFalse(check.usable(root))

    def test_workflow_builds_the_device_release_framework_with_gradle(self):
        # The unsigned-IPA job links only the device slice: building the
        # simulator slice too was most of the iOS workflow's elapsed time.
        builder = (ROOT / 'scripts/ios/build-ci-framework.sh').read_text()
        self.assertIn(':ui-foundation:linkReleaseFrameworkIosArm64', builder)
        self.assertIn('build/bin/iosArm64/releaseFramework/OfflineOTPPresentation.framework', builder)
        self.assertIn('xcodebuild -create-xcframework', builder)
        self.assertNotIn(':ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework', builder)
        self.assertIn('--build-cache --info --profile', builder)
        self.assertIn("test \"$result\" = 'usable=true'", builder)
        workflow = (ROOT / '.github/workflows/ios.yml').read_text()
        self.assertIn('framework-cache-key.py >> "$GITHUB_OUTPUT"', workflow)
        self.assertIn('check-ci-framework.py >> "$GITHUB_OUTPUT"', workflow)
        self.assertIn('check-ci-framework.py simulator >> "$GITHUB_OUTPUT"', workflow)
        self.assertIn('build-ci-framework.sh 2>&1', workflow)
        self.assertIn('build-compose-framework.sh simulator 2>&1', workflow)
        self.assertIn('apple-framework-v3-device-release-', workflow)
        self.assertIn('apple-framework-v3-simulator-release-', workflow)
        self.assertNotIn('apple-framework-v2-', workflow)
        self.assertIn('cache-read-only: false', workflow)
        self.assertNotIn('save-always: true', workflow)
        self.assertIn("steps.framework-build.outcome == 'success'", workflow)
        self.assertNotIn('continue-on-error:', workflow)


if __name__ == '__main__':
    unittest.main()
