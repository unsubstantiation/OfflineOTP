"""Build wiring guards; real Gradle/AGP configuration is still required in CI."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class Agp9MigrationTest(unittest.TestCase):
    def test_kmp_libraries_use_android_kmp_dsl_and_keep_java_11(self):
        for module in ('shared-domain', 'ui-contract', 'ui-foundation'):
            with self.subTest(module=module):
                text = (ROOT / module / 'build.gradle').read_text()
                self.assertIn("apply plugin: 'com.android.kotlin.multiplatform.library'", text)
                self.assertNotIn("apply plugin: 'com.android.library'", text)
                self.assertNotIn('androidTarget {', text)
                self.assertNotIn('\nandroid {', text)
                android = text.split('    android {', 1)[1].split("    jvm('desktop')", 1)[0]
                for option in ('namespace =', 'compileSdk = 37', 'minSdk = 28',
                               'withJava()', 'JvmTarget.JVM_11'):
                    self.assertIn(option, android)
                self.assertIn('tasks.withType(JavaCompile).configureEach', text)

    def test_app_uses_builtin_kotlin_without_legacy_dsl_optouts(self):
        app = (ROOT / 'app/build.gradle').read_text()
        self.assertNotIn("apply plugin: 'org.jetbrains.kotlin.android'", app)
        # `buildFeatures { dataBinding = true }` used to be pinned here; the app has no layout XML
        # and no generated binding class, so the feature went (test_dependency_hygiene).
        for required in ("apply plugin: 'com.android.application'", 'compilerOptions {',
                         'JvmTarget.JVM_11', "fdroid {", "play {",
                         'abortOnError = true', 'warningsAsErrors = true'):
            self.assertIn(required, app)
        props = (ROOT / 'gradle.properties').read_text()
        for removed in ('android.builtInKotlin=', 'android.newDsl=',
                        'android.sync.suppressAgpWarnings=', 'kotlin.mpp.applyDefaultHierarchyTemplate=false'):
            self.assertNotIn(removed, props)

    def test_engine_adapters_use_explicit_hierarchy_extension_not_fallback_edges(self):
        for module in ('ui-foundation',):
            text = (ROOT / module / 'build.gradle').read_text()
            for required in ('applyDefaultHierarchyTemplate { hierarchy ->', 'hierarchy.common { common ->',
                             "common.group('jvmHost') { jvmHost ->", 'jvmHost.withCompilations { compilation ->',
                             'KotlinPlatformType.jvm', 'KotlinPlatformType.androidJvm', 'jvmHostMain {'):
                self.assertIn(required, text)
            self.assertNotRegex(text, r'(?m)^\s+(?:common|group|withCompilations)\s*[({]')
            self.assertNotIn('dependsOn commonMain', text)
            self.assertNotIn('.dependsOn jvmHostMain', text)
            self.assertIn("project(':jvm-adapters')", text)

    def test_native_exports_use_project_dependencies_not_project_objects(self):
        text = (ROOT / 'ui-foundation/build.gradle').read_text()
        self.assertNotIn('export rootProject.findProject', text)
        for module in ('ui-contract', 'shared-domain'):
            self.assertIn(f"export rootProject.dependencies.project(':{module}')", text)

    def test_compose_resources_configured_through_the_compose_extension(self):
        # A bare top-level `composeResources { }` block fails configuration with
        # "Could not find method composeResources()"; the Compose plugin registers
        # the extension as `compose.resources` (ResourcesExtension, org.jetbrains.compose.resources).
        text = (ROOT / 'ui-foundation/build.gradle').read_text()
        self.assertIn('compose.resources {', text)
        self.assertNotIn('\ncomposeResources {', text)
        self.assertIn("packageOfResClass = 'com.fairuniversal.offlineotp.ui.theme.generated'", text)
        # The Android KMP library target needs its resource pipeline switched on, or the android
        # variant is built without the compose-resources wiring (mirrors the commonResources fixture).
        self.assertIn('androidResources.enable = true', text)
