"""Build wiring guards; real Gradle/AGP configuration is still required in CI."""
import re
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

    def test_no_property_pins_an_agp_8_default(self):
        # AGP 9.0 did not only add built-in Kotlin and the new DSL; it flipped a list of option
        # defaults. Writing the old value down carries an AGP 8 statement into an AGP 9 build.
        # `android.useAndroidX` is the one this build used to set: since 9.0.0 it is true by
        # default, and all that is left of the property is the *opt-out* (false), which AGP 10
        # removes. The rest below are the same kind of line — a flipped default restated, or an
        # opt-out flag whose removal is scheduled.
        root = (ROOT / "build.gradle").read_text(encoding="utf-8")
        agp = re.search(r"com\.android\.tools\.build:gradle:(\d+)\.(\d+)\.(\d+)", root)
        self.assertIsNotNone(agp, "the AGP version is not pinned in the root build file")
        self.assertGreaterEqual(int(agp.group(1)), 9,
                                "the premise of this test is AGP 9's flipped defaults")
        settings = {}
        for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines():
            stripped = line.strip()
            if stripped and not stripped.startswith("#") and "=" in stripped:
                key, value = stripped.split("=", 1)
                settings[key.strip()] = value.strip()
        for key in ("android.useAndroidX", "android.nonTransitiveRClass",
                    "android.uniquePackageNames", "android.enableJetifier",
                    "android.builtInKotlin", "android.newDsl", "android.enableLegacyVariantApi",
                    "android.defaults.buildfeatures.aidl",
                    "android.defaults.buildfeatures.renderscript"):
            self.assertNotIn(key, settings, "gradle.properties pins " + key)

    def test_plugins_are_applied_once_and_libraries_publish_an_api(self):
        # `java-library` exists to publish an `api`/`compileOnlyApi` surface. A module whose
        # dependencies are all `implementation` gets an unused configuration from it, and on the
        # module that applies `application` it states the opposite of what the module is: a library
        # variant plus an `api` surface nobody consumes. The plugin list is a statement about shape,
        # so each module's list is checked against the dependencies it actually declares.
        library_modules = []
        for build in sorted(ROOT.glob("*/build.gradle")):
            text = build.read_text(encoding="utf-8")
            name = str(build.relative_to(ROOT))
            plugins = re.findall(r"(?m)^apply plugin: '([\w.\-]+)'", text)
            self.assertEqual(len(plugins), len(set(plugins)), name + " applies a plugin twice")
            if "application" in plugins:
                self.assertNotIn("java-library", plugins, name + " is an application and a library")
                self.assertNotRegex(text, r"(?m)^\s+api\s", name + " publishes an api")
                self.assertRegex(text, r"(?m)^application \{",
                                 name + " applies `application` without configuring it")
            if "java-library" in plugins:
                library_modules.append(build.parent.name)
                self.assertRegex(text, r"(?m)^\s+api\s+['\"]?(?:project\()?",
                                 name + " applies java-library without an api dependency")
        self.assertEqual(["jvm-adapters"], library_modules,
                         "the only module that publishes an api surface is :jvm-adapters")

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
